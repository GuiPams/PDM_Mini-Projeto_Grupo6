package pt.ubi.di.pdm.comunidadealerta.ui;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;

import pt.ubi.di.pdm.comunidadealerta.R;
import pt.ubi.di.pdm.comunidadealerta.data.local.CommentEntity;
import pt.ubi.di.pdm.comunidadealerta.data.local.OccurrenceEntity;
import pt.ubi.di.pdm.comunidadealerta.data.repository.OccurrenceRepository;
import pt.ubi.di.pdm.comunidadealerta.ui.adapter.CommentAdapter;
import pt.ubi.di.pdm.comunidadealerta.util.AuthUtils;
import pt.ubi.di.pdm.comunidadealerta.util.UiUtils;

import java.io.File;
import java.util.List;
import java.util.Locale;

public class OccurrenceDetailActivity extends AppCompatActivity {

    private OccurrenceRepository repository;
    private String occurrenceId;
    private OccurrenceEntity currentItem;

    private ImageView ivPhoto;
    private TextView tvCategory;
    private TextView tvStatus;
    private TextView tvTitle;
    private TextView tvSubtitle;
    private TextView tvAddress;
    private TextView tvDescription;
    private Button btnOpenMap;
    private MaterialButton btnVotePersist;
    private MaterialButton btnVoteResolved;

    private RecyclerView rvComments;
    private CommentAdapter commentAdapter;
    private EditText etCommentInput;
    private ImageButton btnSendComment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detail);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            Insets topInsets = insets
                    .getInsets(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout());
            Insets bottomInsets = insets
                    .getInsets(WindowInsetsCompat.Type.navigationBars() | WindowInsetsCompat.Type.ime());
            int topSafetyPadding = Math.max(topInsets.top, (int) (36 * getResources().getDisplayMetrics().density));
            int bottomSafetyPadding = bottomInsets.bottom;
            v.setPadding(0, topSafetyPadding, 0, bottomSafetyPadding);
            return insets;
        });

        repository = OccurrenceRepository.getInstance(this);
        occurrenceId = getIntent().getStringExtra("OCCURRENCE_ID");

        ivPhoto = findViewById(R.id.iv_detail_photo);
        tvCategory = findViewById(R.id.tv_detail_category);
        tvStatus = findViewById(R.id.tv_detail_status);
        tvTitle = findViewById(R.id.tv_detail_title);
        tvSubtitle = findViewById(R.id.tv_detail_subtitle);
        tvAddress = findViewById(R.id.tv_detail_address);
        tvDescription = findViewById(R.id.tv_detail_description);
        btnOpenMap = findViewById(R.id.btn_open_map);
        btnVotePersist = findViewById(R.id.btn_vote_persist);
        btnVoteResolved = findViewById(R.id.btn_vote_resolved);

        rvComments = findViewById(R.id.rv_comments);
        etCommentInput = findViewById(R.id.et_comment_input);
        btnSendComment = findViewById(R.id.btn_send_comment);

        rvComments.setLayoutManager(new LinearLayoutManager(this));
        commentAdapter = new CommentAdapter();
        rvComments.setAdapter(commentAdapter);

        ivPhoto.setOnClickListener(v -> showFullImageDialog());

        btnOpenMap.setOnClickListener(v -> openLocationInMap());
        btnVotePersist.setOnClickListener(v -> {
            if (!repository.isLoggedIn()) {
                AuthUtils.showAuthPromptDialog(this,
                        "Para votar nesta ocorrência, precisas de iniciar sessão ou criar conta.");
                return;
            }
            repository.vote(occurrenceId, true);
            loadData();
        });
        btnVoteResolved.setOnClickListener(v -> {
            if (!repository.isLoggedIn()) {
                AuthUtils.showAuthPromptDialog(this,
                        "Para votar nesta ocorrência, precisas de iniciar sessão ou criar conta.");
                return;
            }
            repository.vote(occurrenceId, false);
            loadData();
        });

        btnSendComment.setOnClickListener(v -> {
            if (!repository.isLoggedIn()) {
                AuthUtils.showAuthPromptDialog(this,
                        "Para comentar nesta ocorrência, precisas de iniciar sessão ou criar conta.");
                return;
            }
            sendComment();
        });

        loadData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
        UiUtils.fetchUserLocation(this, (lat, lng) -> {
            if (!isFinishing() && !isDestroyed() && currentItem != null) {
                updateSubtitle(currentItem);
            }
        });
        if (occurrenceId != null && !occurrenceId.isEmpty()) {
            repository.fetchRemoteComments(occurrenceId, () -> {
                if (!isFinishing() && !isDestroyed()) {
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed()) {
                            List<CommentEntity> comments = repository.getComments(occurrenceId);
                            commentAdapter.setItems(comments);
                        }
                    });
                }
            });
        }
    }

    private void loadData() {
        if (occurrenceId == null) {
            finish();
            return;
        }

        currentItem = repository.getOccurrenceById(occurrenceId);
        if (currentItem == null) {
            finish();
            return;
        }

        UiUtils.styleCategoryTag(tvCategory, currentItem.getCategory());
        UiUtils.styleStatusTag(tvStatus, currentItem.getStatus());
        tvTitle.setText(currentItem.getTitle());
        updateSubtitle(currentItem);
        tvAddress.setText(currentItem.getAddress());
        tvDescription.setText(currentItem.getDescription() != null ? currentItem.getDescription() : "");

        View layoutAuthorActions = findViewById(R.id.layout_author_actions);
        Button btnEditOccurrence = findViewById(R.id.btn_edit_occurrence);
        Button btnDeleteOccurrence = findViewById(R.id.btn_delete_occurrence);

        String currentUserEmail = repository.getUserEmail();
        if (repository.isLoggedIn() && currentUserEmail != null && currentUserEmail.equalsIgnoreCase(currentItem.getAuthorId())) {
            layoutAuthorActions.setVisibility(View.VISIBLE);
            btnDeleteOccurrence.setOnClickListener(v -> confirmAndDeleteOccurrence());
            btnEditOccurrence.setOnClickListener(v -> openEditOccurrence());
        } else {
            layoutAuthorActions.setVisibility(View.GONE);
        }

        btnVotePersist.setText("Persiste · " + currentItem.getUpvotes());
        btnVoteResolved.setText("Resolvido · " + currentItem.getDownvotes());

        int voteType = repository.getUserVoteType(occurrenceId);
        int activePersistColor = Color.parseColor("#2196F3");
        int activeResolvedColor = Color.parseColor("#4CAF50");
        int inactiveTextColor = Color.parseColor("#757575");
        int inactiveStrokeColor = Color.parseColor("#BDBDBD");

        if (voteType == 1) {
            btnVotePersist.setBackgroundTintList(ColorStateList.valueOf(activePersistColor));
            btnVotePersist.setStrokeColor(ColorStateList.valueOf(activePersistColor));
            btnVotePersist.setTextColor(Color.WHITE);

            btnVoteResolved.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            btnVoteResolved.setStrokeColor(ColorStateList.valueOf(inactiveStrokeColor));
            btnVoteResolved.setTextColor(inactiveTextColor);
        } else if (voteType == -1) {
            btnVotePersist.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            btnVotePersist.setStrokeColor(ColorStateList.valueOf(inactiveStrokeColor));
            btnVotePersist.setTextColor(inactiveTextColor);

            btnVoteResolved.setBackgroundTintList(ColorStateList.valueOf(activeResolvedColor));
            btnVoteResolved.setStrokeColor(ColorStateList.valueOf(activeResolvedColor));
            btnVoteResolved.setTextColor(Color.WHITE);
        } else {
            btnVotePersist.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            btnVotePersist.setStrokeColor(ColorStateList.valueOf(inactiveStrokeColor));
            btnVotePersist.setTextColor(inactiveTextColor);

            btnVoteResolved.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            btnVoteResolved.setStrokeColor(ColorStateList.valueOf(inactiveStrokeColor));
            btnVoteResolved.setTextColor(inactiveTextColor);
        }

        if (currentItem.getPhotoPath() != null && !currentItem.getPhotoPath().isEmpty()) {
            String path = currentItem.getPhotoPath();
            if (path.startsWith("http")) {
                Glide.with(this)
                        .load(path)
                        .placeholder(R.drawable.ic_camera)
                        .error(R.drawable.ic_camera)
                        .into(ivPhoto);
            } else {
                File localFile = new File(path);
                if (localFile.exists()) {
                    Glide.with(this)
                            .load(localFile)
                            .placeholder(R.drawable.ic_camera)
                            .error(R.drawable.ic_camera)
                            .into(ivPhoto);
                }
            }
        }

        List<CommentEntity> comments = repository.getComments(occurrenceId);
        commentAdapter.setItems(comments);
    }

    private void updateSubtitle(OccurrenceEntity item) {
        String category = item.getCategory() != null ? item.getCategory() : "Outro";
        String dateText = UiUtils.formatDate(item.getTimestamp());
        String distance = UiUtils.formatDistanceFromUser(item.getLatitude(), item.getLongitude());

        StringBuilder sb = new StringBuilder(category);
        if (!dateText.isEmpty()) {
            sb.append(" · ").append(dateText);
        }
        if (distance != null) {
            sb.append(" · a ").append(distance);
        }
        tvSubtitle.setText(sb.toString());
    }

    private void showFullImageDialog() {
        if (currentItem == null || currentItem.getPhotoPath() == null || currentItem.getPhotoPath().isEmpty())
            return;

        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ImageView imageView = new ImageView(this);
        imageView.setBackgroundColor(0xFF000000);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);

        String path = currentItem.getPhotoPath();
        if (path.startsWith("http")) {
            Glide.with(this).load(path).into(imageView);
        } else {
            Glide.with(this).load(new File(path)).into(imageView);
        }

        imageView.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(imageView);
        dialog.show();
    }

    private void openLocationInMap() {
        if (currentItem != null) {
            try {
                String safeTitle = currentItem.getTitle() != null ? Uri.encode(currentItem.getTitle()) : "";
                String uri = String.format(Locale.ENGLISH, "geo:%f,%f?q=%f,%f(%s)",
                        currentItem.getLatitude(), currentItem.getLongitude(),
                        currentItem.getLatitude(), currentItem.getLongitude(),
                        safeTitle);
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
                startActivity(intent);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, "Nenhuma aplicação de mapas encontrada.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void confirmAndDeleteOccurrence() {
        new AlertDialog.Builder(this)
                .setTitle("Apagar ocorrência")
                .setMessage("Tens a certeza que queres apagar esta ocorrência? Esta ação não pode ser desfeita.")
                .setPositiveButton("Apagar", (dialog, which) -> {
                    android.content.Context appContext = getApplicationContext();
                    repository.deleteOccurrence(occurrenceId, new OccurrenceRepository.ActionCallback() {
                        @Override
                        public void onSuccess() {
                            Toast.makeText(appContext, "Ocorrência eliminada com sucesso", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(appContext, message, Toast.LENGTH_LONG).show();
                        }
                    });
                    finish();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void openEditOccurrence() {
        if (occurrenceId == null) return;
        Intent intent = new Intent(this, CreateReportActivity.class);
        intent.putExtra(CreateReportActivity.EXTRA_EDIT_OCCURRENCE_ID, occurrenceId);
        startActivity(intent);
    }

    private void sendComment() {
        String commentText = etCommentInput.getText().toString().trim();
        if (commentText.isEmpty()) {
            Toast.makeText(this, "Escreve um comentário antes de enviar", Toast.LENGTH_SHORT).show();
            return;
        }

        String author = repository.getUserName();
        if (author == null || author.trim().isEmpty()) {
            author = "Utilizador";
        }
        repository.addComment(occurrenceId, author, commentText);
        etCommentInput.setText("");
        loadData();
    }
}
