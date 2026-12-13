package com.planbana.backend.auth;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import com.planbana.backend.auth.dto.AuthDtos;
import com.planbana.backend.security.JwtService;
import com.planbana.backend.user.User;
import com.planbana.backend.user.UserRepository;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final UserRepository users;
  private final PasswordEncoder encoder;
  private final AuthenticationManager authManager;
  private final JwtService jwt;
  private final VerificationTokenRepository verifyRepo;
  private final PasswordResetTokenRepository resetRepo;
  private final MailService mailService;

  public AuthController(UserRepository users, PasswordEncoder encoder, AuthenticationManager authManager,
                        JwtService jwt, VerificationTokenRepository verifyRepo, PasswordResetTokenRepository resetRepo,
                        MailService mailService) {
    this.users = users;
    this.encoder = encoder;
    this.authManager = authManager;
    this.jwt = jwt;
    this.verifyRepo = verifyRepo;
    this.resetRepo = resetRepo;
    this.mailService = mailService;
  }

  @PostMapping("/register")
  public ResponseEntity<?> register(@Valid @RequestBody AuthDtos.RegisterRequest req) {
    if (users.findByEmail(req.email).isPresent()) {
      return ResponseEntity.badRequest().body(Map.of("error", "Email already registered"));
    }
    User u = new User();
    u.setEmail(req.email.toLowerCase());
    u.setPasswordHash(encoder.encode(req.password));
    u.setDisplayName(req.displayName != null ? req.displayName : req.email.split("@")[0]);
    u.setRoles(Set.of("USER"));
    users.save(u);

    String token = UUID.randomUUID().toString();
    verifyRepo.save(new VerificationToken(u.getId(), token, Instant.now().plus(24, ChronoUnit.HOURS)));
    mailService.sendSimple(u.getEmail(), "Verify your email", "Click to verify: /verify-email?token=" + token);

    return ResponseEntity.ok(Map.of("message", "Registered. Please verify your email."));
  }

  @GetMapping("/verify-email")
  public ResponseEntity<?> verifyEmail(@RequestParam String token) {
    return verifyRepo.findByToken(token).map(v -> {
      if (v.getExpiresAt().isBefore(Instant.now())) {
        return ResponseEntity.badRequest().body(Map.of("error", "Token expired"));
      }
      User u = users.findById(v.getUserId()).orElseThrow();
      u.setEmailVerified(true);
      users.save(u);
      verifyRepo.delete(v);
      return ResponseEntity.ok(Map.of("message", "Email verified."));
    }).orElse(ResponseEntity.badRequest().body(Map.of("error", "Invalid token")));
  }

  @PostMapping("/login")
  public ResponseEntity<?> login(@Valid @RequestBody AuthDtos.LoginRequest req, HttpServletResponse res) {
    String identifier = req.identifier.trim();
    authManager.authenticate(new UsernamePasswordAuthenticationToken(identifier, req.password));
    User u = findUserByIdentifier(identifier);
    String subject = canonicalIdentifier(u);
    String access = jwt.generateAccess(subject, u.getRoles(), u.getTokenVersion());
    String refresh = jwt.generateRefresh(subject);
    Cookie cookie = new Cookie("access_token", access);
    cookie.setPath("/");
    cookie.setHttpOnly(true);
    cookie.setSecure(true);
    res.addCookie(cookie);
    return ResponseEntity.ok(Map.of("refreshToken", refresh));
  }

  @PostMapping("/login-firebase")
  public ResponseEntity<?> loginWithFirebase(
      @Valid @RequestBody AuthDtos.FirebaseLoginRequest req,
      HttpServletResponse res) {
    String phone;
    try {
      FirebaseToken token = FirebaseAuth.getInstance().verifyIdToken(req.firebaseIdToken);
      phone = normalizePhone(FirebaseAuth.getInstance()
          .getUser(token.getUid())
          .getPhoneNumber());
    } catch (FirebaseAuthException exception) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("error", "Firebase ID token is invalid or expired."));
    }

    if (phone == null || phone.isEmpty()) {
      return ResponseEntity.badRequest().body(Map.of("error", "Firebase account has no phone number."));
    }

    User user = users.findByPhone(phone).orElse(null);
    if (user == null) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND)
          .body(Map.of("error", "User not found. Please register first."));
    }
    if (Boolean.TRUE.equals(user.getDisabled())) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN)
          .body(Map.of("error", "Your account has been blocked. Please contact the administrator."));
    }
    if (user.getPasswordHash() == null || !encoder.matches(req.password, user.getPasswordHash())) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("error", "Invalid phone or password."));
    }

    if (!user.isPhoneVerified()) {
      user.setPhoneVerified(true);
      users.save(user);
    }

    String access = jwt.generateAccess(user.getPhone(), user.getRoles(), user.getTokenVersion());
    String refresh = jwt.generateRefresh(user.getPhone());
    Cookie cookie = new Cookie("access_token", access);
    cookie.setPath("/");
    cookie.setHttpOnly(true);
    cookie.setSecure(true);
    cookie.setAttribute("SameSite", "Lax");
    res.addCookie(cookie);

    return ResponseEntity.ok(Map.of(
        "message", "Login successful",
        "accessToken", access,
        "refreshToken", refresh));
  }

  @PostMapping("/check-phone")
  public ResponseEntity<?> checkPhone(@Valid @RequestBody AuthDtos.CheckPhoneRequest req) {
    String firebaseUid;
    String phone;
    try {
      FirebaseAuth firebase = FirebaseAuth.getInstance();
      FirebaseToken token = firebase.verifyIdToken(req.firebaseIdToken);
      firebaseUid = token.getUid();
      phone = normalizePhone(firebase.getUser(firebaseUid).getPhoneNumber());
    } catch (FirebaseAuthException exception) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("error", "Firebase ID token is invalid or expired."));
    }

    if (phone == null || phone.isEmpty()) {
      return ResponseEntity.badRequest()
          .body(Map.of("error", "Firebase account has no phone number."));
    }

    if (users.findByPhone(phone).isPresent()) {
      return ResponseEntity.ok(Map.of(
          "status", "LOGIN_REQUIRED",
          "phone", phone));
    }

    return ResponseEntity.ok(Map.of(
        "status", "REGISTER_REQUIRED",
        "phone", phone,
        "firebaseUid", firebaseUid));
  }

  @PostMapping("/login-status")
  public ResponseEntity<?> loginStatus(@Valid @RequestBody AuthDtos.LoginStatusRequest req) {
    String phone = normalizePhone(req.phone);
    if (phone == null || phone.isEmpty()) {
      return ResponseEntity.badRequest().body(Map.of("status", "INVALID"));
    }

    User user = users.findByPhone(phone).orElse(null);
    if (user == null) {
      return ResponseEntity.ok(Map.of("status", "NOT_FOUND"));
    }
    if (Boolean.TRUE.equals(user.getDisabled())) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
          "status", "BLOCKED",
          "message", "Your account has been blocked. Please contact the administrator."));
    }
    return ResponseEntity.ok(Map.of("status", "ACTIVE"));
  }

  @PostMapping("/refresh")
  public ResponseEntity<?> refresh(@RequestBody AuthDtos.RefreshRequest req, HttpServletResponse res) {
    if (!jwt.validateToken(req.refreshToken)) {
      return ResponseEntity.badRequest().body(Map.of("error", "Invalid refresh token"));
    }
    String username = jwt.getUsername(req.refreshToken);
    User u = findUserByIdentifier(username);
    String access = jwt.generateAccess(canonicalIdentifier(u), u.getRoles(), u.getTokenVersion());
    Cookie cookie = new Cookie("access_token", access);
    cookie.setPath("/");
    cookie.setHttpOnly(true);
    cookie.setSecure(true);
    res.addCookie(cookie);
    return ResponseEntity.ok(Map.of("message", "refreshed"));
  }

  @PostMapping("/logout")
  public ResponseEntity<?> logout(HttpServletResponse res) {
    Cookie cookie = new Cookie("access_token", "");
    cookie.setPath("/");
    cookie.setMaxAge(0);
    res.addCookie(cookie);
    return ResponseEntity.ok(Map.of("message", "logged out"));
  }

  private User findUserByIdentifier(String identifier) {
    String normalizedIdentifier = identifier.trim();
    return users.findByPhone(normalizedIdentifier)
        .or(() -> users.findByEmail(normalizedIdentifier.toLowerCase(Locale.ROOT)))
        .orElseThrow();
  }

  private String canonicalIdentifier(User user) {
    return user.getPhone() != null ? user.getPhone() : user.getEmail();
  }

  private String normalizePhone(String phone) {
    if (phone == null) {
      return null;
    }
    return phone.trim().replaceAll("\\s+", "").replaceAll("[^0-9]", "");
  }

  @PostMapping("/request-password-reset")
  public ResponseEntity<?> requestPasswordReset(@RequestBody @Valid AuthDtos.RequestPasswordReset req) {
    return users.findByEmail(req.email.toLowerCase()).map(u -> {
      String token = UUID.randomUUID().toString();
      resetRepo.save(new PasswordResetToken(u.getId(), token, Instant.now().plus(1, ChronoUnit.HOURS)));
      mailService.sendSimple(u.getEmail(), "Password reset", "Reset link: /reset-password?token=" + token);
      return ResponseEntity.ok(Map.of("message", "If your email exists, a reset link has been sent."));
    }).orElse(ResponseEntity.ok(Map.of("message", "If your email exists, a reset link has been sent.")));
  }

  @PostMapping("/reset-password")
  public ResponseEntity<?> resetPassword(@RequestBody @Valid AuthDtos.ResetPassword req) {
    return resetRepo.findByToken(req.token).map(t -> {
      if (t.getExpiresAt().isBefore(Instant.now())) {
        return ResponseEntity.badRequest().body(Map.of("error", "Token expired"));
      }
      var user = users.findById(t.getUserId()).orElseThrow();
      user.setPasswordHash(encoder.encode(req.newPassword));
      users.save(user);
      resetRepo.delete(t);
      return ResponseEntity.ok(Map.of("message", "Password updated"));
    }).orElse(ResponseEntity.badRequest().body(Map.of("error", "Invalid token")));
  }
}
