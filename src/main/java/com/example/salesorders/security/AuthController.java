package com.example.salesorders.security;

import jakarta.validation.Valid;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Issues JWTs for local development only. In production this controller is disabled ({@code
 * app.auth.dev-token-enabled=false}) and tokens come from the real identity provider. Anyone
 * calling this endpoint gets the requested scopes without a password.
 */
@RestController
@RequestMapping("/api/auth")
@ConditionalOnProperty(name = "app.auth.dev-token-enabled", havingValue = "true")
public class AuthController {

  private static final Logger log = LoggerFactory.getLogger(AuthController.class);

  private static final List<String> DEFAULT_SCOPES =
      List.of("items.read", "items.write", "orders.read", "orders.write", "orders.cancel");

  private final JwtEncoder jwtEncoder;
  private final Clock clock;
  private final long expirationSeconds;

  public AuthController(
      JwtEncoder jwtEncoder,
      Clock clock,
      @Value("${app.jwt.expiration-seconds:3600}") long expirationSeconds) {
    this.jwtEncoder = jwtEncoder;
    this.clock = clock;
    this.expirationSeconds = expirationSeconds;
  }

  @PostMapping("/token")
  public TokenResponse issueToken(@Valid @RequestBody TokenRequest request) {
    List<String> effectiveScopes =
        (request.scopes() == null || request.scopes().isEmpty())
            ? DEFAULT_SCOPES
            : request.scopes();

    Instant now = Instant.now(clock);
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer("sales-orders-api")
            .issuedAt(now)
            .expiresAt(now.plusSeconds(expirationSeconds))
            .subject(request.username().trim())
            .claim("scope", String.join(" ", effectiveScopes))
            .build();

    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    String tokenValue =
        jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    // Never log the raw token. Subject and scopes are enough to audit who requested it.
    log.atInfo()
        .addKeyValue("subject", claims.getSubject())
        .addKeyValue("scopes", String.join(" ", effectiveScopes))
        .addKeyValue("expiresInSeconds", expirationSeconds)
        .log("Dev token issued");
    return new TokenResponse("Bearer", tokenValue, expirationSeconds);
  }
}
