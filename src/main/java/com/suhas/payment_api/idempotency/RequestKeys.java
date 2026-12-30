package com.suhas.payment_api.idempotency;

import com.suhas.payment_api.common.Problem;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RequestKeys {
  private final JdbcTemplate db;

  public RequestKeys(JdbcTemplate db) {
    this.db = db;
  }

  // InnoDB serializes simultaneous attempts on this user/key until the outer transaction completes.
  public Optional<String> claim(long user, String key, String fingerprint) {
    db.update(
        "INSERT INTO idempotency_records(user_id,request_key,fingerprint) VALUES(?,?,?) ON"
            + " DUPLICATE KEY UPDATE request_key=request_key",
        user,
        key,
        fingerprint);
    return db.queryForObject(
        "SELECT fingerprint,transfer_id FROM idempotency_records WHERE user_id=? AND request_key=?"
            + " FOR UPDATE",
        (rs, n) -> {
          if (!fingerprint.equals(rs.getString(1)))
            throw new Problem(
                HttpStatus.CONFLICT, "KEY_CONFLICT", "Key already used for a different transfer");
          return Optional.ofNullable(rs.getString(2));
        },
        user,
        key);
  }

  public void complete(long user, String key, String id) {
    int count =
        db.update(
            "UPDATE idempotency_records SET transfer_id=? WHERE user_id=? AND request_key=? AND"
                + " transfer_id IS NULL",
            id,
            user,
            key);
    if (count != 1) throw new IllegalStateException("Invalid transfer claim");
  }
}
