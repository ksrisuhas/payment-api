package com.suhas.payment_api.transfer;

import com.suhas.payment_api.account.AccountService;
import com.suhas.payment_api.common.Problem;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class History {
  private final JdbcTemplate db;
  private final AccountService accounts;

  public History(JdbcTemplate db, AccountService accounts) {
    this.db = db;
    this.accounts = accounts;
  }

  public enum Direction {
    INCOMING,
    OUTGOING
  }

  public enum Sort {
    ASC,
    DESC
  }

  public record Filter(
      Direction direction,
      Instant since,
      Instant until,
      @PositiveOrZero BigDecimal minAmount,
      @PositiveOrZero BigDecimal maxAmount,
      @Size(max = 36) String reference,
      Sort sort,
      @Min(0) @Max(100000) Integer page,
      @Min(1) @Max(100) Integer size) {}

  private static final RowMapper<Receipt> MAP =
      (r, i) ->
          new Receipt(
              r.getString("id"),
              r.getLong("source_id"),
              r.getLong("destination_id"),
              r.getBigDecimal("amount"),
              "INR",
              "COMPLETED",
              r.getTimestamp("created_at").toInstant());

  public Receipt get(long user, String id) {
    return db
        .query(
            """
SELECT t.* FROM transfers t JOIN accounts s ON s.id=t.source_id JOIN accounts d ON d.id=t.destination_id
WHERE t.id=? AND (s.user_id=? OR d.user_id=?)
""",
            MAP,
            id,
            user,
            user)
        .stream()
        .findFirst()
        .orElseThrow(Problem::missing);
  }

  public List<Receipt> list(long user, Long account, Filter f) {
    if (account != null) accounts.get(user, account);
    if ((f.since() != null && f.until() != null && !f.since().isBefore(f.until()))
        || (f.minAmount() != null
            && f.maxAmount() != null
            && f.minAmount().compareTo(f.maxAmount()) > 0))
      throw new Problem(HttpStatus.BAD_REQUEST, "INVALID_RANGE", "Check date and amount limits");
    String sql =
        "SELECT t.* FROM transfers t JOIN accounts s ON s.id=t.source_id JOIN accounts d ON"
            + " d.id=t.destination_id WHERE ";
    String col = account == null ? ".user_id=?" : ".id=?";
    long scope = account == null ? user : account;
    List<Object> args = new ArrayList<>();
    if (f.direction() == null) {
      sql += "(s" + col + " OR d" + col + ")";
      args.add(scope);
    } else sql += (f.direction() == Direction.OUTGOING ? "s" : "d") + col;
    args.add(scope);
    if (f.since() != null) {
      sql += " AND t.created_at>=?";
      args.add(Timestamp.from(f.since()));
    }
    if (f.until() != null) {
      sql += " AND t.created_at<?";
      args.add(Timestamp.from(f.until()));
    }
    if (f.minAmount() != null) {
      sql += " AND t.amount>=?";
      args.add(f.minAmount());
    }
    if (f.maxAmount() != null) {
      sql += " AND t.amount<=?";
      args.add(f.maxAmount());
    }
    if (f.reference() != null) {
      sql += " AND t.id=?";
      args.add(f.reference());
    }
    String order = f.sort() == Sort.ASC ? " ASC" : " DESC";
    int size = Objects.requireNonNullElse(f.size(), 20);
    args.add(size);
    args.add(size * Objects.requireNonNullElse(f.page(), 0));
    return db.query(
        sql + " ORDER BY t.created_at" + order + ", t.id" + order + " LIMIT ? OFFSET ?",
        MAP,
        args.toArray());
  }
}
