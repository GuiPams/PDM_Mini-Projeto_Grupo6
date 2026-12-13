package pt.ubi.di.pdm.comunidadealerta.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.util.Map;

public class AuthRequestDto {

    @SerializedName("email")
    public String email;

    @SerializedName("password")
    public String password;

    @SerializedName("data")
    public Map<String, Object> data;

    public AuthRequestDto(String email, String password) {
        this.email = email;
        this.password = password;
    }

    public AuthRequestDto(String email, String password, Map<String, Object> data) {
        this.email = email;
        this.password = password;
        this.data = data;
    }
}
