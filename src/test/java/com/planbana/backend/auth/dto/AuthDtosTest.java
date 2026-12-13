package com.planbana.backend.auth.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class AuthDtosTest {

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void loginAcceptsLegacyEmailProperty() throws Exception {
    AuthDtos.LoginRequest request = objectMapper.readValue(
        "{\"email\":\"person@example.com\",\"password\":\"secret\"}",
        AuthDtos.LoginRequest.class);

    assertEquals("person@example.com", request.identifier);
  }

  @Test
  void loginAcceptsPhoneAsIdentifier() throws Exception {
    AuthDtos.LoginRequest request = objectMapper.readValue(
        "{\"identifier\":\"15551234567\",\"password\":\"secret\"}",
        AuthDtos.LoginRequest.class);

    assertEquals("15551234567", request.identifier);
  }
}
