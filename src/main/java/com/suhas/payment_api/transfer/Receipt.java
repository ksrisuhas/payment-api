package com.suhas.payment_api.transfer;

import java.math.BigDecimal;
import java.time.Instant;

public record Receipt(
    String transferId,
    long fromAccountId,
    long toAccountId,
    BigDecimal amount,
    String currency,
    String status,
    Instant timestamp) {}
