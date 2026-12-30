package com.suhas.payment_api.transfer;

import io.micrometer.core.instrument.MeterRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.slf4j.LoggerFactory;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/transfers")
@SecurityRequirement(name = "bearer")
public class TransferController {
  private final TransferService service;
  private final History history;
  private final MeterRegistry metrics;

  public TransferController(TransferService service, History history, MeterRegistry metrics) {
    this.service = service;
    this.history = history;
    this.metrics = metrics;
  }

  @PostMapping
  @Operation(
      summary = "Transfer INR once per user and key",
      description =
          "First commit returns 201. Repeat the same fields and key for a 200 replay. Changed"
              + " fields with the same key return 409.")
  public ResponseEntity<Receipt> create(
      @AuthenticationPrincipal Jwt jwt,
      @RequestHeader("Idempotency-Key") String key,
      @Valid @RequestBody TransferRequest request) {
    TransferService.Result result;
    try {
      result = service.transfer(Long.parseLong(jwt.getSubject()), key, request);
    } catch (RuntimeException ex) {
      metrics.counter("payment.transfer", "outcome", "failed").increment();
      throw ex;
    }
    metrics
        .counter("payment.transfer", "outcome", result.replay() ? "replayed" : "created")
        .increment();
    LoggerFactory.getLogger(getClass())
        .info("Transfer reference={} replay={}", result.receipt().transferId(), result.replay());
    return ResponseEntity.status(result.replay() ? 200 : 201)
        .header("Idempotency-Replayed", Boolean.toString(result.replay()))
        .header("Location", "/api/v1/transfers/" + result.receipt().transferId())
        .body(result.receipt());
  }

  @GetMapping("/{id}")
  public Receipt get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
    return history.get(Long.parseLong(jwt.getSubject()), id);
  }

  @GetMapping
  public List<Receipt> list(
      @AuthenticationPrincipal Jwt jwt,
      @Valid @ParameterObject @ModelAttribute History.Filter filter) {
    return history.list(Long.parseLong(jwt.getSubject()), null, filter);
  }
}
