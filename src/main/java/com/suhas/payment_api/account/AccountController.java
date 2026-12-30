package com.suhas.payment_api.account;

import com.suhas.payment_api.transfer.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/accounts")
@SecurityRequirement(name = "bearer")
public class AccountController {
  private final AccountService service;
  private final History history;

  public AccountController(AccountService service, History history) {
    this.service = service;
    this.history = history;
  }

  public record Create(@NotBlank @Size(max = 80) String name) {}

  public record Balance(long accountId, BigDecimal balance, String currency) {}

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Account.View create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Create input) {
    return service.create(Long.parseLong(jwt.getSubject()), input.name());
  }

  @GetMapping
  public List<Account.View> list(
      @AuthenticationPrincipal Jwt jwt,
      @RequestParam(defaultValue = "0") @Min(0) @Max(100000) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return service.list(Long.parseLong(jwt.getSubject()), page, size);
  }

  @GetMapping("/{id}")
  public Account.View get(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
    return service.get(Long.parseLong(jwt.getSubject()), id);
  }

  @GetMapping("/{id}/balance")
  public Balance balance(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
    var account = get(jwt, id);
    return new Balance(id, account.balance(), account.currency());
  }

  @GetMapping("/{id}/transactions")
  public List<Receipt> transactions(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable long id,
      @Valid @ParameterObject @ModelAttribute History.Filter filter) {
    return history.list(Long.parseLong(jwt.getSubject()), id, filter);
  }
}
