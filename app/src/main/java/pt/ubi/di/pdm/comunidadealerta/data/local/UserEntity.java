package pt.ubi.di.pdm.comunidadealerta.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.google.gson.annotations.SerializedName;

@Entity(tableName = "users")
public class UserEntity {

    @PrimaryKey
    @NonNull
    @SerializedName("id")
    private String email;

    @SerializedName("name")
    private String name;

    @SerializedName("email")
    private String emailAddress;

    private String password;

    public UserEntity() {
    }

    public UserEntity(@NonNull String email, String name, String password) {
        this.email = email;
        this.name = name;
        this.password = password;
        this.emailAddress = email;
    }

    @NonNull
    public String getEmail() {
        return email;
    }

    public void setEmail(@NonNull String email) {
        this.email = email;
        this.emailAddress = email;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getEmailAddress() {
        return emailAddress;
    }

    public void setEmailAddress(String emailAddress) {
        this.emailAddress = emailAddress;
    }
}
