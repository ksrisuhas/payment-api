package com.suhas.payment_api.security;

import com.suhas.payment_api.common.Errors;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@SecurityScheme(
    name = "bearer",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT")
public class SecurityConfig {
  @Bean
  BCryptPasswordEncoder passwords() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  SecretKey signingKey(@Value("${payment.jwt-secret}") String secret, Environment env) {
    if (secret.isBlank() && env.matchesProfiles("demo", "test")) {
      byte[] key = new byte[32];
      new java.security.SecureRandom().nextBytes(key);
      return new SecretKeySpec(key, "HmacSHA256");
    }
    byte[] key = Base64.getDecoder().decode(secret);
    if (key.length < 32)
      throw new IllegalStateException(
          "JWT_SECRET must contain at least 32 random bytes encoded as Base64");
    return new SecretKeySpec(key, "HmacSHA256");
  }

  @Bean
  JwtEncoder encoder(SecretKey key) {
    return NimbusJwtEncoder.withSecretKey(key).build();
  }

  @Bean
  JwtDecoder decoder(SecretKey key) {
    var decoder = NimbusJwtDecoder.withSecretKey(key).build();
    decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("payment-api"));
    return decoder;
  }

  @Bean
  SecurityFilterChain chain(HttpSecurity http) throws Exception {
    AuthenticationEntryPoint entry =
        (req, res, ex) -> {
          res.setHeader("WWW-Authenticate", "Bearer");
          Errors.write(req, res, 401, "UNAUTHORIZED");
        };
    return http.csrf(c -> c.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            a ->
                a.requestMatchers(
                        "/api/v1/auth/login",
                        "/api/v1/auth/register",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        "/demo.html",
                        "/v3/api-docs/**",
                        "/actuator/health",
                        "/error")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint(entry)
                    .accessDeniedHandler((q, r, x) -> Errors.write(q, r, 403, "FORBIDDEN")))
        .oauth2ResourceServer(o -> o.jwt(j -> {}).authenticationEntryPoint(entry))
        .build();
  }
}
