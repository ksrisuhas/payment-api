package com.suhas.payment_api.transfer;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record TransferRequest(
    @NotNull @Positive Long fromAccountId,
    @NotNull @Positive Long toAccountId,
    @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount) {
  public String fingerprint() {
    return fromAccountId + ":" + toAccountId + ":" + amount.setScale(2).toPlainString();
  }
}
