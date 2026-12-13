package pt.ubi.di.pdm.comunidadealerta.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.google.gson.annotations.SerializedName;

@Entity(tableName = "comments")
public class CommentEntity {

    @PrimaryKey
    @NonNull
    @SerializedName("id")
    private String id;

    @SerializedName("occurrence_id")
    private String occurrenceId;

    @SerializedName("author_name")
    private String authorName;

    @SerializedName("author_role")
    private String authorRole;

    @SerializedName("text")
    private String text;

    @SerializedName("timestamp")
    private long timestamp;

    @SerializedName("is_synced")
    private boolean isSynced;

    public CommentEntity() {
    }

    public CommentEntity(@NonNull String id, String occurrenceId, String authorName, String authorRole, String text, long timestamp, boolean isSynced) {
        this.id = id;
        this.occurrenceId = occurrenceId;
        this.authorName = authorName;
        this.authorRole = authorRole;
        this.text = text;
        this.timestamp = timestamp;
        this.isSynced = isSynced;
    }

    @NonNull
    public String getId() {
        return id;
    }

    public void setId(@NonNull String id) {
        this.id = id;
    }

    public String getOccurrenceId() {
        return occurrenceId;
    }

    public void setOccurrenceId(String occurrenceId) {
        this.occurrenceId = occurrenceId;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String authorName) {
        this.authorName = authorName;
    }

    public String getAuthorRole() {
        return authorRole;
    }

    public void setAuthorRole(String authorRole) {
        this.authorRole = authorRole;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public boolean isSynced() {
        return isSynced;
    }

    public void setSynced(boolean synced) {
        isSynced = synced;
    }
}
