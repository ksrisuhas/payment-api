package com.suhas.payment_api.transfer;

import com.suhas.payment_api.account.*;
import com.suhas.payment_api.common.Problem;
import com.suhas.payment_api.idempotency.RequestKeys;
import com.suhas.payment_api.ledger.Ledger;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
public class TransferService {
  private final Accounts accounts;
  private final RequestKeys keys;
  private final Ledger ledger;
  private final JdbcTemplate db;
  private final History history;

  public TransferService(
      Accounts accounts, RequestKeys keys, Ledger ledger, JdbcTemplate db, History history) {
    this.accounts = accounts;
    this.keys = keys;
    this.ledger = ledger;
    this.db = db;
    this.history = history;
  }

  public record Result(Receipt receipt, boolean replay) {}

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Result transfer(
      long user,
      @NotNull @Pattern(regexp = "[A-Za-z0-9._:-]{1,100}") String key,
      @Valid @NotNull TransferRequest request) {
    long from = request.fromAccountId(), to = request.toAccountId();
    if (from == to) throw Problem.invalid("SAME_ACCOUNT", "Choose two different accounts");
    var previous = keys.claim(user, key, request.fingerprint());
    if (previous.isPresent()) return new Result(history.get(user, previous.get()), true);
    // Always lock the lower ID first, even when moving money in the reverse direction.
    var lower = accounts.locked(Math.min(from, to)).orElseThrow(Problem::missing);
    var upper = accounts.locked(Math.max(from, to)).orElseThrow(Problem::missing);
    var sender = from < to ? lower : upper;
    var receiver = from < to ? upper : lower;
    if (!sender.belongsTo(user)) throw Problem.missing();
    BigDecimal amount = request.amount().setScale(2);
    sender.move(amount.negate());
    receiver.move(amount);
    accounts.flush();
    String id = UUID.randomUUID().toString();
    db.update(
        "INSERT INTO transfers(id,source_id,destination_id,amount) VALUES(?,?,?,?)",
        id,
        from,
        to,
        amount);
    ledger.post(id, from, to, amount);
    keys.complete(user, key, id);
    return new Result(history.get(user, id), false);
  }
}
