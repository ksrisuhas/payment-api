package com.suhas.payment_api.ledger;

import java.math.BigDecimal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class Ledger {
  private final JdbcTemplate db;

  public Ledger(JdbcTemplate db) {
    this.db = db;
  }

  public void post(String id, long from, long to, BigDecimal amount) {
    db.update(
        "INSERT INTO ledger_entries(transfer_id,account_id,delta) VALUES (?,?,?),(?,?,?)",
        id,
        from,
        amount.negate(),
        id,
        to,
        amount);
  }

  public int mismatches() {
    return db.queryForObject(
            """
SELECT COUNT(*) FROM accounts a LEFT JOIN opening_positions o ON o.account_id=a.id
WHERE a.balance <> COALESCE(o.amount,0)+COALESCE((SELECT SUM(delta) FROM ledger_entries WHERE account_id=a.id),0)
""",
            Integer.class)
        + db.queryForObject(
            """
SELECT COUNT(*) FROM transfers t WHERE
(SELECT COUNT(*) FROM ledger_entries l WHERE l.transfer_id=t.id)<>2 OR
NOT EXISTS(SELECT 1 FROM ledger_entries l WHERE l.transfer_id=t.id AND l.account_id=t.source_id AND l.delta=-t.amount) OR
NOT EXISTS(SELECT 1 FROM ledger_entries l WHERE l.transfer_id=t.id AND l.account_id=t.destination_id AND l.delta=t.amount)
""",
            Integer.class);
  }
}
