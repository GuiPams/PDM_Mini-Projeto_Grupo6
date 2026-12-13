package pt.ubi.di.pdm.comunidadealerta.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.util.Map;

public class AuthResponseDto {

    @SerializedName("access_token")
    public String accessToken;

    @SerializedName("refresh_token")
    public String refreshToken;

    @SerializedName("user")
    public AuthUserDto user;

    public static class AuthUserDto {

        @SerializedName("id")
        public String id;

        @SerializedName("email")
        public String email;

        @SerializedName("user_metadata")
        public Map<String, Object> userMetadata;
    }
}
