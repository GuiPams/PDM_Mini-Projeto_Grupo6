package pt.ubi.di.pdm.comunidadealerta.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class OccurrenceDto {

    @SerializedName("id")
    public String id;

    @SerializedName("title")
    public String title;

    @SerializedName("category")
    public String category;

    @SerializedName("description")
    public String description;

    @SerializedName("latitude")
    public double latitude;

    @SerializedName("longitude")
    public double longitude;

    @SerializedName("address")
    public String address;

    @SerializedName("photo_url")
    public String photoUrl;

    @SerializedName("status")
    public String status;

    @SerializedName("upvotes")
    public int upvotes;

    @SerializedName("downvotes")
    public int downvotes;

    @SerializedName("timestamp")
    public long timestamp;

    @SerializedName("author_name")
    public String authorName;

    @SerializedName("author_email")
    public String authorEmail;
}
