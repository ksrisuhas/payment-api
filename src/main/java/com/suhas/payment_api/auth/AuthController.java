package com.suhas.payment_api.auth;

import com.suhas.payment_api.common.Problem;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
  private final JdbcTemplate db;
  private final BCryptPasswordEncoder hashes;
  private final JwtEncoder tokens;
  private final LoginLimit limit;
  private final String dummy;

  public AuthController(
      JdbcTemplate db, BCryptPasswordEncoder hashes, JwtEncoder tokens, LoginLimit limit) {
    this.db = db;
    this.hashes = hashes;
    this.tokens = tokens;
    this.limit = limit;
    this.dummy = hashes.encode(java.util.UUID.randomUUID().toString());
  }

  public record Credentials(
      @NotBlank @Email @Size(max = 180) String email,
      @NotBlank @Size(min = 10, max = 72) String password) {
    String normalized() {
      return email.toLowerCase(Locale.ROOT);
    }

    void validateSize() {
      if (password.getBytes(StandardCharsets.UTF_8).length > 72)
        throw new Problem(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD", "Password exceeds 72 bytes");
    }
  }

  public record User(long id, String email) {}

  public record Token(String accessToken, String tokenType, long expiresIn) {}

  @PostMapping("/register")
  @ResponseStatus(HttpStatus.CREATED)
  public User register(@Valid @RequestBody Credentials input, HttpServletRequest req) {
    limit.check(req.getRemoteAddr(), System.currentTimeMillis());
    input.validateSize();
    db.update(
        "INSERT INTO users(email,password_hash) VALUES(?,?)",
        input.normalized(),
        hashes.encode(input.password()));
    return db.queryForObject(
        "SELECT id,email FROM users WHERE email=?",
        (r, i) -> new User(r.getLong(1), r.getString(2)),
        input.normalized());
  }

  @PostMapping("/login")
  public Token login(@Valid @RequestBody Credentials input, HttpServletRequest req) {
    limit.check(req.getRemoteAddr(), System.currentTimeMillis());
    input.validateSize();
    record Login(long id, String hash) {}
    var user =
        db
            .query(
                "SELECT id,password_hash FROM users WHERE email=?",
                (rs, i) -> new Login(rs.getLong(1), rs.getString(2)),
                input.normalized())
            .stream()
            .findFirst()
            .orElse(new Login(0, dummy));
    if (!hashes.matches(input.password(), user.hash()) || user.id() == 0)
      throw new Problem(HttpStatus.UNAUTHORIZED, "LOGIN_FAILED", "Invalid credentials");
    Instant now = Instant.now();
    var claims =
        JwtClaimsSet.builder()
            .issuer("payment-api")
            .subject(Long.toString(user.id()))
            .issuedAt(now)
            .expiresAt(now.plusSeconds(900))
            .build();
    return new Token(
        tokens.encode(JwtEncoderParameters.from(claims)).getTokenValue(), "Bearer", 900);
  }

  @GetMapping("/me")
  @SecurityRequirement(name = "bearer")
  public User me(@AuthenticationPrincipal Jwt jwt) {
    return db.queryForObject(
        "SELECT id,email FROM users WHERE id=?",
        (r, i) -> new User(r.getLong(1), r.getString(2)),
        Long.valueOf(jwt.getSubject()));
  }
}
