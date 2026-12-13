package com.planbana.backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class AuthDtos {
  public static class RegisterRequest {
    @Email public String email;
    @NotBlank public String password;
    public String displayName;
  }
  public static class LoginRequest {
    @JsonAlias("email")
    @NotBlank public String identifier;
    @NotBlank public String password;
  }
  public static class FirebaseLoginRequest {
    @NotBlank public String firebaseIdToken;
    @NotBlank public String password;
  }
  public static class CheckPhoneRequest {
    @NotBlank public String firebaseIdToken;
  }
  public static class LoginStatusRequest {
    @NotBlank public String phone;
  }
  public static class RefreshRequest {
    @NotBlank public String refreshToken;
  }
  public static class RequestPasswordReset {
    @Email public String email;
  }
  public static class ResetPassword {
    @NotBlank public String token;
    @NotBlank public String newPassword;
  }
}
