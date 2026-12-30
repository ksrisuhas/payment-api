package com.suhas.payment_api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.suhas.payment_api.account.*;
import com.suhas.payment_api.common.Problem;
import com.suhas.payment_api.idempotency.RequestKeys;
import com.suhas.payment_api.transfer.*;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.jdbc.core.JdbcTemplate;

class DomainTest {
  @Test
  void selfTransferDoesNotClaimKey() {
    RequestKeys keys = mock(RequestKeys.class);
    var service = new TransferService(null, keys, null, null, null);
    assertEquals(
        "SAME_ACCOUNT",
        assertThrows(
                Problem.class,
                () -> service.transfer(1, "abc", new TransferRequest(1L, 1L, BigDecimal.ONE)))
            .code);
    verifyNoInteractions(keys);
  }

  @Test
  void completionRequiresOnePendingClaim() {
    var db = mock(JdbcTemplate.class);
    assertThrows(IllegalStateException.class, () -> new RequestKeys(db).complete(1, "k", "id"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"1", "1.0", "1.00"})
  void sameAmountSameFingerprint(String input) {
    assertEquals("1:2:1.00", new TransferRequest(1L, 2L, new BigDecimal(input)).fingerprint());
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "0.0001", "-10", "999999999999999999.99", "1.111", "0.001"})
  void invalidAmount(String value) {
    try (var factory = Validation.buildDefaultValidatorFactory()) {
      assertFalse(
          factory
              .getValidator()
              .validate(new TransferRequest(1L, 2L, new BigDecimal(value)))
              .isEmpty());
    }
  }

  @Test
  void invalidLimit() {
    var a = new Account(1, " test ");
    assertThrows(Problem.class, () -> a.move(new BigDecimal("100000000000000000.00")));
  }

  @Test
  void exactDecimals() {
    var a = new Account(1, "x");
    a.move(new BigDecimal("100.00"));
    for (int i = 0; i < 3; i++) a.move(new BigDecimal("-0.10"));
    assertTrue(a.belongsTo(1));
    assertEquals(new BigDecimal("99.70"), a.currentBalance());
  }
}
