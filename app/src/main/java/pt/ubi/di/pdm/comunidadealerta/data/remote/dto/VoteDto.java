package pt.ubi.di.pdm.comunidadealerta.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class VoteDto {

    @SerializedName("id")
    public String id;

    @SerializedName("user_id")
    public String userId;

    @SerializedName("occurrence_id")
    public String occurrenceId;

    @SerializedName("vote_type")
    public int voteType;
}
