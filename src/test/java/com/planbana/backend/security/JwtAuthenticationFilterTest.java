package com.planbana.backend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.planbana.backend.user.User;
import com.planbana.backend.user.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtAuthenticationFilterTest {

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void authenticatesEmailSubjectForUserWithoutPhone() throws Exception {
    JwtService jwt = org.mockito.Mockito.mock(JwtService.class);
    UserRepository users = org.mockito.Mockito.mock(UserRepository.class);
    User user = new User();
    user.setEmail("person@example.com");
    user.setRoles(Set.of("USER"));

    when(jwt.validateToken("access-token")).thenReturn(true);
    when(jwt.getUsername("access-token")).thenReturn("person@example.com");
    when(jwt.getTokenVersion("access-token")).thenReturn(0);
    when(jwt.getRoles("access-token")).thenReturn(List.of("USER"));
    when(users.findByPhone("person@example.com")).thenReturn(Optional.empty());
    when(users.findByEmail("person@example.com")).thenReturn(Optional.of(user));

    JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwt, users);
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Authorization", "Bearer access-token");
    MockHttpServletResponse response = new MockHttpServletResponse();
    filter.doFilter(request, response, new MockFilterChain());

    assertTrue(SecurityContextHolder.getContext().getAuthentication().isAuthenticated());
    assertEquals("person@example.com",
        SecurityContextHolder.getContext().getAuthentication().getName());
  }
}
