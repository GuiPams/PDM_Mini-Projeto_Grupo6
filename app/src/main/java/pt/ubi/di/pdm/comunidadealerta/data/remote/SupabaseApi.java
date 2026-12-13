package pt.ubi.di.pdm.comunidadealerta.data.remote;

import okhttp3.RequestBody;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.AuthRequestDto;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.AuthResponseDto;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.CommentDto;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.OccurrenceDto;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.ProfileDto;
import pt.ubi.di.pdm.comunidadealerta.data.remote.dto.VoteDto;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Headers;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface SupabaseApi {

        @GET("rest/v1/occurrences")
        Call<List<OccurrenceDto>> getOccurrences(
                        @Query("select") String select);

    @POST("rest/v1/occurrences")
    @Headers({"Prefer: resolution=merge-duplicates,return=minimal", "Content-Type: application/json"})
    Call<Void> insertOccurrence(
            @Body OccurrenceDto occurrence
    );

        @POST("rest/v1/comments")
        @Headers({ "Prefer: resolution=merge-duplicates,return=minimal", "Content-Type: application/json" })
        Call<Void> insertComment(
                        @Body CommentDto comment);

        @POST("rest/v1/votes")
        @Headers({ "Prefer: resolution=merge-duplicates,return=minimal", "Content-Type: application/json" })
        Call<Void> insertVote(
                        @Body VoteDto vote);

    @DELETE("rest/v1/votes")
    @Headers({"Prefer: return=minimal"})
    Call<Void> deleteVote(
            @Query("id") String idQuery
    );

        // Supabase Auth Endpoints
        @POST("auth/v1/signup")
        @Headers({ "Content-Type: application/json" })
        Call<AuthResponseDto> signUp(
                        @Body AuthRequestDto body);

        @POST("auth/v1/token?grant_type=password")
        @Headers({ "Content-Type: application/json" })
        Call<AuthResponseDto> signInWithPassword(
                        @Body AuthRequestDto body);

        // Profiles Endpoints
        @GET("rest/v1/profiles")
        Call<List<ProfileDto>> getProfileByEmail(
                        @Query("email") String emailQuery);

        @POST("rest/v1/profiles")
        @Headers({ "Prefer: resolution=merge-duplicates,return=minimal", "Content-Type: application/json" })
        Call<Void> insertProfile(
                        @Body ProfileDto profile);

        // Comments GET
        @GET("rest/v1/comments")
        Call<List<CommentDto>> getCommentsByOccurrence(
                        @Query("occurrence_id") String occurrenceIdQuery);

        // Votes GET
        @GET("rest/v1/votes")
        Call<List<VoteDto>> getVotesByUser(
                        @Query("user_id") String userIdQuery);

        // Storage Endpoint
        @POST("storage/v1/object/photos/{filename}")
        @Headers({ "x-upsert: true" })
        Call<Void> uploadPhoto(
                        @Path("filename") String filename,
                        @Header("Content-Type") String contentType,
                        @Body RequestBody photo);

        // --- MÉTODOS PARA EDITAR E APAGAR ---

    @PATCH("rest/v1/occurrences")
    @Headers({"Prefer: return=representation", "Content-Type: application/json"})
    Call<List<OccurrenceDto>> updateOccurrence(
            @Query("id") String id,
            @Body OccurrenceDto occurrence
    );

    @PATCH("rest/v1/occurrences")
    @Headers({"Prefer: return=representation", "Content-Type: application/json"})
    Call<List<OccurrenceDto>> patchOccurrence(
            @Query("id") String id,
            @Body Map<String, Object> fields
    );

    @DELETE("rest/v1/occurrences")
    @Headers({"Prefer: return=representation"})
    Call<List<OccurrenceDto>> deleteOccurrence(
            @Query("id") String id
    );
}
