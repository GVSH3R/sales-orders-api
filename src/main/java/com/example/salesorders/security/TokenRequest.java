package com.example.salesorders.security;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public record TokenRequest(
    @NotBlank(message = "Username is required") String username, List<String> scopes) {
  public TokenRequest {
    scopes = scopes == null ? null : List.copyOf(scopes);
  }
}
