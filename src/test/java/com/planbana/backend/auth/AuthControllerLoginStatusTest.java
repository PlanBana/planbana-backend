package com.planbana.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.planbana.backend.auth.dto.AuthDtos;
import com.planbana.backend.security.JwtService;
import com.planbana.backend.user.User;
import com.planbana.backend.user.UserRepository;
import java.util.Optional;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthControllerLoginStatusTest {

  private UserRepository users;
  private AuthController controller;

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
  }

  @Test
  void reportsActiveForNormalizedPhone() {
    User user = new User();
    user.setPhone("15551234567");
    when(users.findByPhone("15551234567")).thenReturn(Optional.of(user));
    AuthDtos.LoginStatusRequest request = new AuthDtos.LoginStatusRequest();
    request.phone = "+1 555-123-4567";

    ResponseEntity<?> response = controller.loginStatus(request);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(Map.of("status", "ACTIVE"), response.getBody());
  }

  @Test
  void reportsBlockedForDisabledUser() {
    User user = new User();
    user.setPhone("15551234567");
    user.setDisabled(true);
    when(users.findByPhone("15551234567")).thenReturn(Optional.of(user));
    AuthDtos.LoginStatusRequest request = new AuthDtos.LoginStatusRequest();
    request.phone = "15551234567";

    ResponseEntity<?> response = controller.loginStatus(request);

    assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    assertEquals(Map.of(
        "status", "BLOCKED",
        "message", "Your account has been blocked. Please contact the administrator."),
        response.getBody());
  }
}
