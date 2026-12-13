package pt.ubi.di.pdm.comunidadealerta.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.google.gson.annotations.SerializedName;

@Entity(tableName = "votes")
public class VoteEntity {

    @PrimaryKey
    @NonNull
    @SerializedName("id")
    private String id;

    @SerializedName("user_id")
    private String userId;

    @SerializedName("occurrence_id")
    private String occurrenceId;

    @SerializedName("vote_type")
    private int voteType;

    public VoteEntity() {
    }

    public VoteEntity(@NonNull String id, String userId, String occurrenceId, int voteType) {
        this.id = id;
        this.userId = userId;
        this.occurrenceId = occurrenceId;
        this.voteType = voteType;
    }

    @NonNull
    public String getId() {
        return id;
    }

    public void setId(@NonNull String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getOccurrenceId() {
        return occurrenceId;
    }

    public void setOccurrenceId(String occurrenceId) {
        this.occurrenceId = occurrenceId;
    }

    public int getVoteType() {
        return voteType;
    }

    public void setVoteType(int voteType) {
        this.voteType = voteType;
    }
}
