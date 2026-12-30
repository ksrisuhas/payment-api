package com.suhas.payment_api.config;

import com.suhas.payment_api.transfer.*;
import java.math.BigDecimal;
import org.springframework.boot.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
public class DemoData implements ApplicationRunner {
  private final JdbcTemplate db;
  private final BCryptPasswordEncoder hashes;
  private final TransferService service;

  public DemoData(JdbcTemplate db, BCryptPasswordEncoder hashes, TransferService service) {
    this.db = db;
    this.hashes = hashes;
    this.service = service;
  }

  @Override
  @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
  public void run(ApplicationArguments args) {
    if (db.queryForObject("SELECT COUNT(*) FROM users", Integer.class) != 0) return;
    for (int i = 1; i <= 2; i++) {
      String name = i == 1 ? "Asha" : "Ravi";
      db.update(
          "INSERT INTO users(id,email,password_hash) VALUES(?,?,?)",
          i,
          (i == 1 ? "asha" : "ravi") + "@example.test",
          hashes.encode("Demo-wallet-2026"));
      db.update(
          "INSERT INTO accounts(id,user_id,name,balance) VALUES(?,?,?,?)",
          100 + i,
          i,
          name + " · INR",
          i == 1 ? 2000 : 1000);
    }
    db.update("INSERT INTO opening_positions SELECT id,balance FROM accounts");
    service.transfer(1, "seed-out", new TransferRequest(101L, 102L, new BigDecimal("100.00")));
    service.transfer(2, "seed-in", new TransferRequest(102L, 101L, new BigDecimal("100.00")));
  }
}
