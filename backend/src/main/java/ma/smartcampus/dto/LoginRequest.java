package ma.smartcampus.dto;


import jakarta.validation.constraints.NotBlank;

public class LoginRequest {
    @NotBlank(message = "Adresse e-mail obligatoire")
    private String email;
    @NotBlank(message = "Mot de passe obligatoire")
    private String password;

    // Getters et Setters
    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
