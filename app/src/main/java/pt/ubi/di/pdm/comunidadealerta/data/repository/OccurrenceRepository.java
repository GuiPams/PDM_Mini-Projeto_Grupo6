package pt.ubi.di.pdm.comunidadealerta.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import pt.ubi.di.pdm.comunidadealerta.data.local.AppDatabase;
import pt.ubi.di.pdm.comunidadealerta.data.local.CommentDao;
import pt.ubi.di.pdm.comunidadealerta.data.local.CommentEntity;
import pt.ubi.di.pdm.comunidadealerta.data.local.OccurrenceDao;
import pt.ubi.di.pdm.comunidadealerta.data.local.OccurrenceEntity;
import pt.ubi.di.pdm.comunidadealerta.data.local.UserDao;
import pt.ubi.di.pdm.comunidadealerta.data.local.UserEntity;
import pt.ubi.di.pdm.comunidadealerta.data.local.VoteDao;
import pt.ubi.di.pdm.comunidadealerta.data.local.VoteEntity;
import pt.ubi.di.pdm.comunidadealerta.data.remote.SupabaseClient;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.AuthRequestDto;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.AuthResponseDto;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.CommentDto;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.OccurrenceDto;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.ProfileDto;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.VoteDto;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class OccurrenceRepository {

    private static final String TAG = "OccurrenceRepository";
    private static final String PREFS_NAME = "comunidade_alerta_prefs";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_EMAIL = "user_email";
    private static final String KEY_IS_LOGGED_IN = "is_logged_in";
    private static final String KEY_ACCESS_TOKEN = "access_token";

    public interface ActionCallback {
        void onSuccess();

        void onError(String message);
    }

    private static OccurrenceRepository INSTANCE;
    private final OccurrenceDao occurrenceDao;
    private final CommentDao commentDao;
    private final VoteDao voteDao;
    private final UserDao userDao;
    private final SharedPreferences prefs;
    private final Set<String> pendingDeletes = Collections.synchronizedSet(new HashSet<>());
    private final Map<String, Integer> revisionCounters = new ConcurrentHashMap<>();
    private final Map<String, Integer> inFlightRevisions = new ConcurrentHashMap<>();

    private OccurrenceRepository(Context context) {
        AppDatabase db = AppDatabase.getInstance(context);
        this.occurrenceDao = db.occurrenceDao();
        this.commentDao = db.commentDao();
        this.voteDao = db.voteDao();
        this.userDao = db.userDao();
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        seedInitialDataIfEmpty();
    }

    public static synchronized OccurrenceRepository getInstance(Context context) {
        if (INSTANCE == null) {
            INSTANCE = new OccurrenceRepository(context);
        }
        return INSTANCE;
    }

    private void seedInitialDataIfEmpty() {
        // Zero dados falsos ou de exemplo!
    }

    private int beginInFlight(String occurrenceId) {
        int rev = revisionCounters.merge(occurrenceId, 1, Integer::sum);
        inFlightRevisions.put(occurrenceId, rev);
        return rev;
    }

    private boolean isLatestRevision(String occurrenceId, int rev) {
        return Integer.valueOf(rev).equals(inFlightRevisions.get(occurrenceId));
    }

    private void endInFlight(String occurrenceId, int rev) {
        inFlightRevisions.remove(occurrenceId, rev);
    }

    public void fetchRemoteOccurrences(Runnable onComplete) {
        SupabaseClient.getApi().getOccurrences("*").enqueue(new Callback<List<OccurrenceDto>>() {
            @Override
            public void onResponse(Call<List<OccurrenceDto>> call, Response<List<OccurrenceDto>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    Set<String> remoteIds = new HashSet<>();
                    for (OccurrenceDto remoteDto : response.body()) {
                        if (remoteDto == null || remoteDto.id == null)
                            continue;
                        remoteIds.add(remoteDto.id);

                        // Não reinserir ocorrências a ser apagadas nem sobrescrever alterações locais
                        // pendentes
                        if (pendingDeletes.contains(remoteDto.id) || inFlightRevisions.containsKey(remoteDto.id)) {
                            continue;
                        }
                        OccurrenceEntity local = occurrenceDao.getOccurrenceById(remoteDto.id);
                        if (local != null && !local.isSynced()) {
                            continue;
                        }

                        OccurrenceEntity remote = toOccurrenceEntity(remoteDto);
                        occurrenceDao.insert(remote);
                    }

                    // Remover localmente ocorrências que já tinham sido sincronizadas mas foram
                    // apagadas na nuvem
                    List<OccurrenceEntity> allLocal = occurrenceDao.getAllOccurrences();
                    for (OccurrenceEntity local : allLocal) {
                        if (local.isSynced()
                                && !inFlightRevisions.containsKey(local.getId())
                                && !remoteIds.contains(local.getId())) {
                            occurrenceDao.delete(local);
                            voteDao.deleteVotesForOccurrence(local.getId());
                            commentDao.deleteCommentsForOccurrence(local.getId());
                        }
                    }
                } else {
                    Log.e(TAG, "Falha ao obter ocorrências do Supabase: HTTP " + response.code());
                }

                // Sincronizar também comentários offline pendentes e votos do utilizador
                // autenticado
                syncPendingComments();
                fetchRemoteVotes(onComplete);
            }

            @Override
            public void onFailure(Call<List<OccurrenceDto>> call, Throwable t) {
                Log.e(TAG, "Erro de rede ao obter ocorrências", t);
                if (onComplete != null)
                    onComplete.run();
            }
        });
    }

    public void fetchRemoteVotes(Runnable onComplete) {
        if (!isLoggedIn()) {
            if (onComplete != null)
                onComplete.run();
            return;
        }

        String userId = getUserEmail();
        if (userId == null || userId.isEmpty()) {
            if (onComplete != null)
                onComplete.run();
            return;
        }

        SupabaseClient.getApi().getVotesByUser("eq." + userId).enqueue(new Callback<List<VoteDto>>() {
            @Override
            public void onResponse(Call<List<VoteDto>> call, Response<List<VoteDto>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    // Preservar votos locais de ocorrências que ainda estão pendentes ou em voo
                    Set<String> protectedIds = new HashSet<>(inFlightRevisions.keySet());
                    List<OccurrenceEntity> unsynced = occurrenceDao.getUnsyncedOccurrences();
                    if (unsynced != null) {
                        for (OccurrenceEntity o : unsynced) {
                            protectedIds.add(o.getId());
                        }
                    }

                    List<VoteEntity> protectedVotes = new ArrayList<>();
                    List<VoteEntity> localVotes = voteDao.getUserVotes(userId);
                    if (localVotes != null) {
                        for (VoteEntity v : localVotes) {
                            if (protectedIds.contains(v.getOccurrenceId())) {
                                protectedVotes.add(v);
                            }
                        }
                    }

                    voteDao.deleteVotesForUser(userId);

                    List<VoteEntity> toInsert = new ArrayList<>();
                    for (VoteDto dto : response.body()) {
                        if (dto == null || dto.id == null || dto.occurrenceId == null)
                            continue;
                        if (dto.voteType != 1 && dto.voteType != -1)
                            continue;
                        if (protectedIds.contains(dto.occurrenceId) || pendingDeletes.contains(dto.occurrenceId))
                            continue;
                        toInsert.add(new VoteEntity(dto.id, dto.userId, dto.occurrenceId, dto.voteType));
                    }
                    toInsert.addAll(protectedVotes);
                    if (!toInsert.isEmpty()) {
                        voteDao.insertAll(toInsert);
                    }
                } else {
                    Log.e(TAG, "Falha ao obter votos do utilizador: HTTP " + response.code());
                }
                if (onComplete != null)
                    onComplete.run();
            }

            @Override
            public void onFailure(Call<List<VoteDto>> call, Throwable t) {
                Log.e(TAG, "Erro de rede ao obter votos do utilizador", t);
                if (onComplete != null)
                    onComplete.run();
            }
        });
    }

    public void syncInitialVoteForOccurrence(String occurrenceId) {
        if (!isLoggedIn() || occurrenceId == null)
            return;
        String userId = getUserEmail();
        VoteEntity localVote = voteDao.getVote(userId, occurrenceId);
        if (localVote == null)
            return;

        SupabaseClient.getApi().insertVote(toVoteDto(localVote)).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (!response.isSuccessful()) {
                    Log.e(TAG, "Falha ao sincronizar voto inicial na tabela votes: HTTP " + response.code());
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Log.e(TAG, "Erro de rede ao sincronizar voto inicial", t);
            }
        });
    }

    private void syncUserVoteForOccurrence(String occurrenceId) {
        if (!isLoggedIn() || occurrenceId == null)
            return;
        String userId = getUserEmail();
        VoteEntity localVote = voteDao.getVote(userId, occurrenceId);
        if (localVote != null) {
            SupabaseClient.getApi().insertVote(toVoteDto(localVote)).enqueue(new Callback<Void>() {
                @Override
                public void onResponse(Call<Void> call, Response<Void> response) {
                    if (!response.isSuccessful()) {
                        Log.e(TAG, "Falha ao sincronizar voto pendente: HTTP " + response.code());
                    }
                }

                @Override
                public void onFailure(Call<Void> call, Throwable t) {
                    Log.e(TAG, "Erro de rede ao sincronizar voto pendente", t);
                }
            });
        } else {
            String voteId = userId + "_" + occurrenceId;
            SupabaseClient.getApi().deleteVote("eq." + voteId).enqueue(new Callback<Void>() {
                @Override
                public void onResponse(Call<Void> call, Response<Void> response) {
                    if (!response.isSuccessful()) {
                        Log.e(TAG, "Falha ao remover voto cancelado durante sync: HTTP " + response.code());
                    }
                }

                @Override
                public void onFailure(Call<Void> call, Throwable t) {
                    Log.e(TAG, "Erro de rede ao remover voto cancelado durante sync", t);
                }
            });
        }
    }

    private OccurrenceDto toOccurrenceDto(OccurrenceEntity entity) {
        OccurrenceDto dto = new OccurrenceDto();
        dto.id = entity.getId();
        dto.title = entity.getTitle();
        dto.category = entity.getCategory();
        dto.description = entity.getDescription();
        dto.latitude = entity.getLatitude();
        dto.longitude = entity.getLongitude();
        dto.address = entity.getAddress();
        dto.photoUrl = entity.getPhotoPath();
        dto.status = entity.getStatus();
        dto.upvotes = entity.getUpvotes();
        dto.downvotes = entity.getDownvotes();
        dto.timestamp = entity.getTimestamp();
        dto.authorName = entity.getAuthorName();
        dto.authorEmail = entity.getAuthorId();
        return dto;
    }

    private OccurrenceEntity toOccurrenceEntity(OccurrenceDto dto) {
        return new OccurrenceEntity(
                dto.id,
                dto.title,
                dto.category,
                dto.description,
                dto.latitude,
                dto.longitude,
                dto.address,
                dto.photoUrl,
                dto.status != null ? dto.status : "Ativo",
                dto.upvotes,
                dto.downvotes,
                dto.timestamp,
                dto.authorName,
                dto.authorEmail,
                true);
    }

    private VoteDto toVoteDto(VoteEntity entity) {
        VoteDto dto = new VoteDto();
        dto.id = entity.getId();
        dto.userId = entity.getUserId();
        dto.occurrenceId = entity.getOccurrenceId();
        dto.voteType = entity.getVoteType();
        return dto;
    }

    private CommentDto toCommentDto(CommentEntity entity) {
        CommentDto dto = new CommentDto();
        dto.id = entity.getId();
        dto.occurrenceId = entity.getOccurrenceId();
        dto.authorName = entity.getAuthorName();
        dto.authorRole = entity.getAuthorRole();
        dto.text = entity.getText();
        dto.timestamp = entity.getTimestamp();
        return dto;
    }

    public List<OccurrenceEntity> getAllOccurrences(String categoryFilter, String searchQuery, String sortBy) {
        List<OccurrenceEntity> list = occurrenceDao.getAllOccurrences();
        List<OccurrenceEntity> filtered = new ArrayList<>();

        for (OccurrenceEntity item : list) {
            boolean matchesCategory = categoryFilter == null || categoryFilter.equals("Todos")
                    || categoryFilter.equalsIgnoreCase(item.getCategory());
            boolean matchesSearch = searchQuery == null || searchQuery.trim().isEmpty() ||
                    (item.getTitle() != null && item.getTitle().toLowerCase().contains(searchQuery.toLowerCase())) ||
                    (item.getAddress() != null && item.getAddress().toLowerCase().contains(searchQuery.toLowerCase()));

            if (matchesCategory && matchesSearch) {
                filtered.add(item);
            }
        }

        if ("Mais Votados".equalsIgnoreCase(sortBy)) {
            filtered.sort((a, b) -> Integer.compare(b.getUpvotes(), a.getUpvotes()));
        } else {
            // Mais Recentes (default)
            filtered.sort((a, b) -> Long.compare(b.getTimestamp(), a.getTimestamp()));
        }

        return filtered;
    }

    public OccurrenceEntity getOccurrenceById(String id) {
        return occurrenceDao.getOccurrenceById(id);
    }

    public List<OccurrenceEntity> getUnsyncedOccurrences() {
        return occurrenceDao.getUnsyncedOccurrences();
    }

    public List<OccurrenceEntity> getMyOccurrences() {
        String currentUserId = getUserEmail();
        if (currentUserId == null || currentUserId.isEmpty()) {
            return new ArrayList<>();
        }
        return occurrenceDao.getOccurrencesByAuthor(currentUserId);
    }

    public void addOccurrence(OccurrenceEntity occurrence) {
        occurrenceDao.insert(occurrence);
        if (isLoggedIn()) {
            String userId = getUserEmail();
            voteDao.insert(new VoteEntity(userId + "_" + occurrence.getId(), userId, occurrence.getId(), 1));
        }
    }

    public void updateOccurrence(OccurrenceEntity occurrence) {
        occurrenceDao.update(occurrence);
    }

    public int getUserVoteType(String occurrenceId) {
        if (!isLoggedIn())
            return 0;
        String userId = getUserEmail();
        VoteEntity vote = voteDao.getVote(userId, occurrenceId);
        return vote != null ? vote.getVoteType() : 0;
    }

    public void vote(String occurrenceId, boolean isUpvote) {
        vote(occurrenceId, isUpvote, null);
    }

    public void vote(String occurrenceId, boolean isUpvote, ActionCallback callback) {
        if (!isLoggedIn())
            return;
        String userId = getUserEmail();
        OccurrenceEntity item = occurrenceDao.getOccurrenceById(occurrenceId);
        if (item == null)
            return;

        VoteEntity existingVote = voteDao.getVote(userId, occurrenceId);
        int currentType = existingVote != null ? existingVote.getVoteType() : 0;
        int targetType = isUpvote ? 1 : -1;
        String voteId = userId + "_" + occurrenceId;

        int newVoteType;
        VoteEntity voteToSend = null;
        if (currentType == targetType) {
            // Cancelar voto existente se clicar no mesmo botão
            if (targetType == 1) {
                item.setUpvotes(Math.max(0, item.getUpvotes() - 1));
            } else {
                item.setDownvotes(Math.max(0, item.getDownvotes() - 1));
            }
            voteDao.deleteVote(userId, occurrenceId);
            newVoteType = 0;
        } else if (currentType == 0) {
            // Novo voto
            if (targetType == 1) {
                item.setUpvotes(item.getUpvotes() + 1);
            } else {
                item.setDownvotes(item.getDownvotes() + 1);
            }
            voteToSend = new VoteEntity(voteId, userId, occurrenceId, targetType);
            voteDao.insert(voteToSend);
            newVoteType = targetType;
        } else {
            // Mudar voto de Upvote para Downvote ou vice-versa
            if (targetType == 1) {
                item.setDownvotes(Math.max(0, item.getDownvotes() - 1));
                item.setUpvotes(item.getUpvotes() + 1);
            } else {
                item.setUpvotes(Math.max(0, item.getUpvotes() - 1));
                item.setDownvotes(item.getDownvotes() + 1);
            }
            voteToSend = new VoteEntity(voteId, userId, occurrenceId, targetType);
            voteDao.insert(voteToSend);
            newVoteType = targetType;
        }

        if (item.getDownvotes() >= 2 && item.getDownvotes() > item.getUpvotes()) {
            item.setStatus("Resolvido");
        } else {
            item.setStatus("Ativo");
        }

        // 1. Atualizar a base de dados local
        item.setSynced(false);
        occurrenceDao.update(item);

        int rev = beginInFlight(occurrenceId);

        // 2. Atualizar apenas os campos de votos e estado na nuvem (PATCH parcial)
        String idQuery = "eq." + item.getId();
        Map<String, Object> voteFields = new HashMap<>();
        voteFields.put("upvotes", item.getUpvotes());
        voteFields.put("downvotes", item.getDownvotes());
        voteFields.put("status", item.getStatus());

        SupabaseClient.getApi().patchOccurrence(idQuery, voteFields).enqueue(new Callback<List<OccurrenceDto>>() {
            @Override
            public void onResponse(Call<List<OccurrenceDto>> call, Response<List<OccurrenceDto>> response) {
                boolean updated = response.isSuccessful() && response.body() != null && !response.body().isEmpty();
                if (updated) {
                    if (isLatestRevision(occurrenceId, rev)) {
                        OccurrenceEntity latest = occurrenceDao.getOccurrenceById(occurrenceId);
                        if (latest != null) {
                            latest.setSynced(true);
                            occurrenceDao.update(latest);
                        }
                        endInFlight(occurrenceId, rev);
                    }
                    if (callback != null)
                        callback.onSuccess();
                } else {
                    Log.e(TAG, "PATCH de voto não atualizou a nuvem (HTTP " + response.code()
                            + ", linhas=" + (response.body() != null ? response.body().size() : "null")
                            + "). Verifica políticas RLS de UPDATE em 'occurrences'.");
                    endInFlight(occurrenceId, rev);
                    if (callback != null)
                        callback.onError("Falha ao sincronizar voto (HTTP " + response.code() + ")");
                }
            }

            @Override
            public void onFailure(Call<List<OccurrenceDto>> call, Throwable t) {
                Log.e(TAG, "Erro de rede ao atualizar votos na nuvem", t);
                endInFlight(occurrenceId, rev);
                if (callback != null)
                    callback.onError("Sem ligação — voto guardado localmente");
            }
        });

        // 3. Registar ou apagar o voto do utilizador na nuvem (Tabela Votes)
        if (newVoteType == 0) {
            SupabaseClient.getApi().deleteVote("eq." + voteId).enqueue(new Callback<Void>() {
                @Override
                public void onResponse(Call<Void> call, Response<Void> response) {
                    if (!response.isSuccessful()) {
                        Log.e(TAG, "Falha ao apagar voto na tabela votes: HTTP " + response.code());
                    }
                }

                @Override
                public void onFailure(Call<Void> call, Throwable t) {
                    Log.e(TAG, "Erro de rede ao apagar voto na tabela votes", t);
                }
            });
        } else if (voteToSend != null) {
            SupabaseClient.getApi().insertVote(toVoteDto(voteToSend)).enqueue(new Callback<Void>() {
                @Override
                public void onResponse(Call<Void> call, Response<Void> response) {
                    if (!response.isSuccessful()) {
                        Log.e(TAG, "Falha ao gravar voto na tabela votes: HTTP " + response.code());
                    }
                }

                @Override
                public void onFailure(Call<Void> call, Throwable t) {
                    Log.e(TAG, "Erro de rede ao gravar voto na tabela votes", t);
                }
            });
        }
    }

    public List<CommentEntity> getComments(String occurrenceId) {
        return commentDao.getCommentsForOccurrence(occurrenceId);
    }

    public void syncPendingComments() {
        List<CommentEntity> unsynced = commentDao.getUnsyncedComments();
        if (unsynced == null || unsynced.isEmpty())
            return;

        for (CommentEntity c : unsynced) {
            SupabaseClient.getApi().insertComment(toCommentDto(c)).enqueue(new Callback<Void>() {
                @Override
                public void onResponse(Call<Void> call, Response<Void> response) {
                    if (response.isSuccessful()) {
                        c.setSynced(true);
                        commentDao.insert(c);
                    } else {
                        Log.e(TAG, "Falha ao sincronizar comentário offline: HTTP " + response.code());
                    }
                }

                @Override
                public void onFailure(Call<Void> call, Throwable t) {
                    Log.e(TAG, "Erro de rede ao sincronizar comentário offline", t);
                }
            });
        }
    }

    public void fetchRemoteComments(String occurrenceId, Runnable onComplete) {
        if (occurrenceId == null || occurrenceId.isEmpty()) {
            if (onComplete != null)
                onComplete.run();
            return;
        }
        syncPendingComments();
        SupabaseClient.getApi().getCommentsByOccurrence("eq." + occurrenceId).enqueue(new Callback<List<CommentDto>>() {
            @Override
            public void onResponse(Call<List<CommentDto>> call, Response<List<CommentDto>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<CommentEntity> toInsert = new ArrayList<>();
                    for (CommentDto dto : response.body()) {
                        if (dto == null || dto.id == null)
                            continue;
                        toInsert.add(new CommentEntity(
                                dto.id,
                                dto.occurrenceId,
                                dto.authorName,
                                dto.authorRole,
                                dto.text,
                                dto.timestamp,
                                true));
                    }
                    if (!toInsert.isEmpty()) {
                        commentDao.insertAll(toInsert);
                    }
                } else {
                    Log.e(TAG, "Falha ao obter comentários da nuvem: HTTP " + response.code());
                }
                if (onComplete != null)
                    onComplete.run();
            }

            @Override
            public void onFailure(Call<List<CommentDto>> call, Throwable t) {
                Log.e(TAG, "Erro de rede ao obter comentários", t);
                if (onComplete != null)
                    onComplete.run();
            }
        });
    }

    public void addComment(String occurrenceId, String authorName, String text) {
        String safeAuthor = (authorName != null && !authorName.trim().isEmpty()) ? authorName.trim() : "Utilizador";
        String role = "";
        OccurrenceEntity item = occurrenceDao.getOccurrenceById(occurrenceId);
        String currentEmail = getUserEmail();
        if (item != null && currentEmail != null && currentEmail.equalsIgnoreCase(item.getAuthorId())) {
            role = "Autor";
        }
        CommentEntity comment = new CommentEntity(
                UUID.randomUUID().toString(),
                occurrenceId,
                safeAuthor,
                role,
                text,
                System.currentTimeMillis(),
                false);
        commentDao.insert(comment);

        SupabaseClient.getApi().insertComment(toCommentDto(comment)).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    comment.setSynced(true);
                    commentDao.insert(comment);
                } else {
                    Log.e(TAG, "Falha ao enviar comentário: HTTP " + response.code());
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Log.e(TAG, "Erro de rede ao enviar comentário (guardado offline)", t);
            }
        });
    }

    public interface SyncCallback {
        void onSuccess(int count);

        void onError(String message);
    }

    public void syncPendingOccurrences(SyncCallback callback) {
        syncPendingComments();
        List<OccurrenceEntity> unsynced = occurrenceDao.getUnsyncedOccurrences();
        if (unsynced == null || unsynced.isEmpty()) {
            if (callback != null)
                callback.onSuccess(0);
            return;
        }

        int[] completedCount = { 0 };
        int[] syncedCount = { 0 };
        int total = unsynced.size();

        for (OccurrenceEntity item : unsynced) {
            if (item.getPhotoPath() != null && item.getPhotoPath().startsWith("/")
                    && !item.getPhotoPath().startsWith("http")) {
                File photoFile = new File(item.getPhotoPath());
                if (photoFile.exists()) {
                    String filename = "photo_" + item.getId() + ".jpg";
                    RequestBody requestBody = RequestBody.create(MediaType.parse("image/jpeg"), photoFile);

                    SupabaseClient.getApi().uploadPhoto(filename, "image/jpeg", requestBody)
                            .enqueue(new Callback<Void>() {
                                @Override
                                public void onResponse(Call<Void> call, Response<Void> response) {
                                    if (response.isSuccessful()) {
                                        String publicUrl = SupabaseClient.SUPABASE_URL
                                                + "storage/v1/object/public/photos/" + filename;
                                        item.setPhotoPath(publicUrl);
                                        occurrenceDao.update(item);
                                        insertOccurrenceToCloud(item, completedCount, syncedCount, total, callback);
                                    } else {
                                        Log.e(TAG, "Falha no upload de foto durante sync: HTTP " + response.code());
                                        completedCount[0]++;
                                        finishSyncBatchIfDone(completedCount[0], syncedCount[0], total, callback);
                                    }
                                }

                                @Override
                                public void onFailure(Call<Void> call, Throwable t) {
                                    Log.e(TAG, "Erro de rede no upload de foto durante sync", t);
                                    completedCount[0]++;
                                    finishSyncBatchIfDone(completedCount[0], syncedCount[0], total, callback);
                                }
                            });
                } else {
                    insertOccurrenceToCloud(item, completedCount, syncedCount, total, callback);
                }
            } else {
                insertOccurrenceToCloud(item, completedCount, syncedCount, total, callback);
            }
        }
    }

    private void insertOccurrenceToCloud(OccurrenceEntity item, int[] completedCount, int[] syncedCount, int total,
            SyncCallback callback) {
        SupabaseClient.getApi().insertOccurrence(toOccurrenceDto(item)).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    item.setSynced(true);
                    occurrenceDao.update(item);
                    syncedCount[0]++;
                    syncUserVoteForOccurrence(item.getId());
                } else {
                    Log.e(TAG, "Falha ao sincronizar ocorrência " + item.getId() + ": HTTP " + response.code());
                }
                completedCount[0]++;
                finishSyncBatchIfDone(completedCount[0], syncedCount[0], total, callback);
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Log.e(TAG, "Erro de rede ao sincronizar ocorrência " + item.getId(), t);
                completedCount[0]++;
                finishSyncBatchIfDone(completedCount[0], syncedCount[0], total, callback);
            }
        });
    }

    private void finishSyncBatchIfDone(int completed, int synced, int total, SyncCallback callback) {
        if (completed < total || callback == null)
            return;
        if (synced > 0) {
            callback.onSuccess(synced);
        } else {
            callback.onError("Não foi possível sincronizar com o servidor");
        }
    }

    public void updateOccurrenceInCloud(OccurrenceEntity occurrence) {
        updateOccurrenceInCloud(occurrence, null);
    }

    public void updateOccurrenceInCloud(OccurrenceEntity occurrence, ActionCallback callback) {
        occurrence.setSynced(false);
        occurrenceDao.update(occurrence);

        String occurrenceId = occurrence.getId();
        int rev = beginInFlight(occurrenceId);

        String idQuery = "eq." + occurrenceId;
        Map<String, Object> editFields = new HashMap<>();
        editFields.put("title", occurrence.getTitle());
        editFields.put("description", occurrence.getDescription());
        editFields.put("category", occurrence.getCategory());
        editFields.put("latitude", occurrence.getLatitude());
        editFields.put("longitude", occurrence.getLongitude());
        editFields.put("address", occurrence.getAddress());
        if (occurrence.getPhotoPath() != null && occurrence.getPhotoPath().startsWith("http")) {
            editFields.put("photo_url", occurrence.getPhotoPath());
        }

        SupabaseClient.getApi().patchOccurrence(idQuery, editFields).enqueue(new Callback<List<OccurrenceDto>>() {
            @Override
            public void onResponse(Call<List<OccurrenceDto>> call, Response<List<OccurrenceDto>> response) {
                boolean updated = response.isSuccessful() && response.body() != null && !response.body().isEmpty();
                if (updated) {
                    if (isLatestRevision(occurrenceId, rev)) {
                        OccurrenceEntity latest = occurrenceDao.getOccurrenceById(occurrenceId);
                        if (latest != null) {
                            latest.setSynced(true);
                            occurrenceDao.update(latest);
                        }
                        endInFlight(occurrenceId, rev);
                    }
                    if (callback != null)
                        callback.onSuccess();
                } else {
                    Log.e(TAG, "PATCH de edição não atualizou a nuvem (HTTP " + response.code()
                            + ", linhas=" + (response.body() != null ? response.body().size() : "null")
                            + "). Verifica políticas RLS de UPDATE em 'occurrences'.");
                    endInFlight(occurrenceId, rev);
                    if (callback != null)
                        callback.onError("Guardado localmente — não foi possível atualizar na nuvem");
                }
            }

            @Override
            public void onFailure(Call<List<OccurrenceDto>> call, Throwable t) {
                Log.e(TAG, "Erro de rede ao editar ocorrência na nuvem", t);
                endInFlight(occurrenceId, rev);
                if (callback != null)
                    callback.onError("Sem ligação — alterações guardadas localmente");
            }
        });
    }

    public void deleteOccurrence(String id) {
        deleteOccurrence(id, null);
    }

    public void deleteOccurrence(String id, ActionCallback callback) {
        if (id == null)
            return;
        pendingDeletes.add(id);

        OccurrenceEntity item = occurrenceDao.getOccurrenceById(id);
        if (item != null) {
            occurrenceDao.delete(item);
        }
        voteDao.deleteVotesForOccurrence(id);
        commentDao.deleteCommentsForOccurrence(id);

        String idQuery = "eq." + id;
        SupabaseClient.getApi().deleteOccurrence(idQuery).enqueue(new Callback<List<OccurrenceDto>>() {
            @Override
            public void onResponse(Call<List<OccurrenceDto>> call, Response<List<OccurrenceDto>> response) {
                pendingDeletes.remove(id);
                if (response.isSuccessful()) {
                    if (response.body() != null && response.body().isEmpty()) {
                        Log.w(TAG, "DELETE retornou 0 linhas para " + id
                                + " — verifica políticas RLS de DELETE em 'occurrences'.");
                    }
                    if (callback != null)
                        callback.onSuccess();
                } else {
                    Log.e(TAG, "Falha ao apagar ocorrência na nuvem: HTTP " + response.code());
                    if (callback != null)
                        callback.onError("Erro ao apagar na nuvem (HTTP " + response.code() + ")");
                }
            }

            @Override
            public void onFailure(Call<List<OccurrenceDto>> call, Throwable t) {
                Log.e(TAG, "Erro de rede ao apagar ocorrência na nuvem", t);
                pendingDeletes.remove(id);
                if (callback != null)
                    callback.onError("Sem ligação ao servidor ao apagar ocorrência");
            }
        });
    }

    // Auth & Session Management (Supabase Auth)
    private String readErrorBodySafely(Response<?> response) {
        try {
            if (response.errorBody() != null) {
                return response.errorBody().string();
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    public void registerUser(String name, String email, String password, ActionCallback callback) {
        String cleanName = name.trim();
        String cleanEmail = email.toLowerCase().trim();

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("name", cleanName);
        AuthRequestDto request = new AuthRequestDto(cleanEmail, password, metadata);

        SupabaseClient.getApi().signUp(request).enqueue(new Callback<AuthResponseDto>() {
            @Override
            public void onResponse(Call<AuthResponseDto> call, Response<AuthResponseDto> response) {
                if (response.isSuccessful() && response.body() != null) {
                    AuthResponseDto body = response.body();

                    // Guardar apenas perfil público (sem password!) na tabela profiles
                    ProfileDto profileDto = new ProfileDto(cleanEmail, cleanName, cleanEmail);
                    SupabaseClient.getApi().insertProfile(profileDto).enqueue(new Callback<Void>() {
                        @Override
                        public void onResponse(Call<Void> call2, Response<Void> response2) {
                            if (!response2.isSuccessful()) {
                                Log.e(TAG, "Falha ao gravar perfil público: HTTP " + response2.code());
                            }
                        }

                        @Override
                        public void onFailure(Call<Void> call2, Throwable t2) {
                            Log.e(TAG, "Erro de rede ao gravar perfil público", t2);
                        }
                    });

                    if (body.accessToken == null || body.accessToken.isEmpty()) {
                        // Acontece se 'Confirm email' estiver ativo no painel do Supabase
                        if (callback != null) {
                            callback.onError(
                                    "Conta criada! Confirma o teu email antes de fazer login (ou desativa 'Confirm email' no Supabase).");
                        }
                        return;
                    }

                    loginUser(cleanName, cleanEmail, body.accessToken);
                    if (callback != null)
                        callback.onSuccess();
                } else {
                    String errBody = readErrorBodySafely(response).toLowerCase();
                    Log.e(TAG, "Falha no registo Supabase Auth: HTTP " + response.code() + " " + errBody);
                    String msg;
                    if (response.code() == 422 || errBody.contains("already registered")
                            || errBody.contains("user_already_exists")) {
                        msg = "Este email já está registado. Tenta fazer login!";
                    } else if (response.code() == 429) {
                        msg = "Muitas tentativas seguidas. Aguarda um momento e tenta novamente.";
                    } else {
                        msg = "Não foi possível criar conta (HTTP " + response.code() + ").";
                    }
                    if (callback != null)
                        callback.onError(msg);
                }
            }

            @Override
            public void onFailure(Call<AuthResponseDto> call, Throwable t) {
                Log.e(TAG, "Erro de rede no registo", t);
                if (callback != null)
                    callback.onError("Sem ligação à internet. Verifica a tua ligação.");
            }
        });
    }

    public void authenticateUser(String email, String password, ActionCallback callback) {
        String cleanEmail = email.toLowerCase().trim();
        AuthRequestDto request = new AuthRequestDto(cleanEmail, password);

        SupabaseClient.getApi().signInWithPassword(request).enqueue(new Callback<AuthResponseDto>() {
            @Override
            public void onResponse(Call<AuthResponseDto> call, Response<AuthResponseDto> response) {
                if (response.isSuccessful() && response.body() != null) {
                    AuthResponseDto body = response.body();
                    String resolvedName = null;
                    if (body.user != null && body.user.userMetadata != null) {
                        Object metaName = body.user.userMetadata.get("name");
                        if (metaName != null && !metaName.toString().trim().isEmpty()) {
                            resolvedName = metaName.toString().trim();
                        }
                    }
                    if (resolvedName == null) {
                        int atIdx = cleanEmail.indexOf('@');
                        resolvedName = atIdx > 0 ? cleanEmail.substring(0, atIdx) : cleanEmail;
                    }

                    loginUser(resolvedName, cleanEmail, body.accessToken);
                    fetchRemoteVotes(null);
                    if (callback != null)
                        callback.onSuccess();
                } else {
                    String errBody = readErrorBodySafely(response).toLowerCase();
                    Log.e(TAG, "Falha no login Supabase Auth: HTTP " + response.code() + " " + errBody);
                    String msg;
                    if (errBody.contains("email not confirmed") || errBody.contains("email_not_confirmed")) {
                        msg = "Por favor confirma o teu email primeiro (ou desativa 'Confirm email' no Supabase).";
                    } else if (response.code() == 400 || errBody.contains("invalid")) {
                        msg = "Email ou palavra-passe incorretos.";
                    } else if (response.code() == 429) {
                        msg = "Muitas tentativas seguidas. Aguarda um momento.";
                    } else {
                        msg = "Erro ao iniciar sessão (HTTP " + response.code() + ").";
                    }
                    if (callback != null)
                        callback.onError(msg);
                }
            }

            @Override
            public void onFailure(Call<AuthResponseDto> call, Throwable t) {
                Log.e(TAG, "Erro de rede no login", t);
                if (callback != null)
                    callback.onError("Sem ligação à internet. Verifica a tua ligação.");
            }
        });
    }

    public boolean isLoggedIn() {
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false);
    }

    public void loginUser(String name, String email) {
        loginUser(name, email, null);
    }

    public void loginUser(String name, String email, String accessToken) {
        SharedPreferences.Editor editor = prefs.edit()
                .putBoolean(KEY_IS_LOGGED_IN, true)
                .putString(KEY_USER_NAME, name)
                .putString(KEY_USER_EMAIL, email);
        if (accessToken != null) {
            editor.putString(KEY_ACCESS_TOKEN, accessToken);
        }
        editor.apply();
    }

    public void logoutUser() {
        prefs.edit().clear().apply();
    }

    public String getUserName() {
        return prefs.getString(KEY_USER_NAME, null);
    }

    public String getUserEmail() {
        return prefs.getString(KEY_USER_EMAIL, null);
    }

    public String getAccessToken() {
        return prefs.getString(KEY_ACCESS_TOKEN, null);
    }
}
