package com.planbana.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import com.google.firebase.auth.UserRecord;
import com.planbana.backend.auth.dto.AuthDtos;
import com.planbana.backend.security.JwtService;
import com.planbana.backend.user.User;
import com.planbana.backend.user.UserRepository;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthControllerCheckPhoneTest {

  private UserRepository users;
  private AuthController controller;
  private FirebaseAuth firebase;

  @BeforeEach
  void setUp() {
    users = mock(UserRepository.class);
    controller = new AuthController(
        users,
        mock(PasswordEncoder.class),
        mock(AuthenticationManager.class),
        mock(JwtService.class),
        mock(VerificationTokenRepository.class),
        mock(PasswordResetTokenRepository.class),
        mock(MailService.class));
    firebase = mock(FirebaseAuth.class);
  }

  @Test
  void returnsLoginRequiredForRegisteredPhone() throws Exception {
    FirebaseToken token = mock(FirebaseToken.class);
    UserRecord firebaseUser = mock(UserRecord.class);
    when(firebase.verifyIdToken("valid-token")).thenReturn(token);
    when(token.getUid()).thenReturn("firebase-user");
    when(firebase.getUser("firebase-user")).thenReturn(firebaseUser);
    when(firebaseUser.getPhoneNumber()).thenReturn("+1 555-123-4567");
    when(users.findByPhone("15551234567")).thenReturn(Optional.of(new User()));

    try (MockedStatic<FirebaseAuth> firebaseAuth = mockStatic(FirebaseAuth.class)) {
      firebaseAuth.when(FirebaseAuth::getInstance).thenReturn(firebase);

      ResponseEntity<?> response = controller.checkPhone(request("valid-token"));

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertEquals(Map.of(
          "status", "LOGIN_REQUIRED",
          "phone", "15551234567"), response.getBody());
    }
  }

  @Test
  void returnsRegisterRequiredForNewPhone() throws Exception {
    FirebaseToken token = mock(FirebaseToken.class);
    UserRecord firebaseUser = mock(UserRecord.class);
    when(firebase.verifyIdToken("valid-token")).thenReturn(token);
    when(token.getUid()).thenReturn("firebase-user");
    when(firebase.getUser("firebase-user")).thenReturn(firebaseUser);
    when(firebaseUser.getPhoneNumber()).thenReturn("+1 555-123-4567");
    when(users.findByPhone("15551234567")).thenReturn(Optional.empty());

    try (MockedStatic<FirebaseAuth> firebaseAuth = mockStatic(FirebaseAuth.class)) {
      firebaseAuth.when(FirebaseAuth::getInstance).thenReturn(firebase);

      ResponseEntity<?> response = controller.checkPhone(request("valid-token"));

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertEquals(Map.of(
          "status", "REGISTER_REQUIRED",
          "phone", "15551234567",
          "firebaseUid", "firebase-user"), response.getBody());
    }
  }

  private AuthDtos.CheckPhoneRequest request(String firebaseIdToken) {
    AuthDtos.CheckPhoneRequest request = new AuthDtos.CheckPhoneRequest();
    request.firebaseIdToken = firebaseIdToken;
    return request;
  }
}
