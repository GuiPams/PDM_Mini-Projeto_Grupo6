package pt.ubi.di.pdm.comunidadealerta.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class ProfileDto {

    @SerializedName("id")
    public String id;

    @SerializedName("name")
    public String name;

    @SerializedName("email")
    public String email;

    public ProfileDto() {
    }

    public ProfileDto(String id, String name, String email) {
        this.id = id;
        this.name = name;
        this.email = email;
    }
}
