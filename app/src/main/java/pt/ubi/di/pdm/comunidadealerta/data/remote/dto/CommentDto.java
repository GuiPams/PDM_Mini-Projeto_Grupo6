package pt.ubi.di.pdm.comunidadealerta.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class CommentDto {

    @SerializedName("id")
    public String id;

    @SerializedName("occurrence_id")
    public String occurrenceId;

    @SerializedName("author_name")
    public String authorName;

    @SerializedName("author_role")
    public String authorRole;

    @SerializedName("text")
    public String text;

    @SerializedName("timestamp")
    public long timestamp;
}
