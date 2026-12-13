package com.planbana.backend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.planbana.backend.user.User;
import com.planbana.backend.user.UserRepository;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;

class UserDetailsServiceImplTest {

  private UserRepository users;
  private UserDetailsServiceImpl service;

  @BeforeEach
  void setUp() {
    users = org.mockito.Mockito.mock(UserRepository.class);
    service = new UserDetailsServiceImpl(users);
  }

  @Test
  void loadsEmailLoginAndUsesPhoneAsCanonicalUsernameWhenAvailable() {
    User user = user("15551234567", "person@example.com");
    when(users.findByPhone("PERSON@example.com")).thenReturn(Optional.empty());
    when(users.findByEmail("person@example.com")).thenReturn(Optional.of(user));

    UserDetails details = service.loadUserByUsername("PERSON@example.com");

    assertEquals("15551234567", details.getUsername());
    assertEquals("encoded-password", details.getPassword());
    verify(users).findByEmail("person@example.com");
  }

  @Test
  void loadsPhoneLogin() {
    User user = user("15551234567", null);
    when(users.findByPhone("15551234567")).thenReturn(Optional.of(user));

    UserDetails details = service.loadUserByUsername("15551234567");

    assertEquals("15551234567", details.getUsername());
    assertEquals("encoded-password", details.getPassword());
  }

  private User user(String phone, String email) {
    User user = new User();
    user.setPhone(phone);
    user.setEmail(email);
    user.setPasswordHash("encoded-password");
    user.setRoles(Set.of("USER"));
    return user;
  }
}
