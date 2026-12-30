package com.suhas.payment_api.account;

import com.suhas.payment_api.common.Problem;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "accounts")
public class Account {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private long userId;
  private String name;

  @Column(precision = 19, scale = 2)
  private BigDecimal balance = BigDecimal.ZERO.setScale(2);

  private String status = "ACTIVE";

  protected Account() {}

  public Account(long userId, String name) {
    this.userId = userId;
    this.name = name.strip();
  }

  public BigDecimal currentBalance() {
    return balance;
  }

  public long id() {
    return id;
  }

  public boolean belongsTo(long user) {
    return userId == user;
  }

  public void move(BigDecimal delta) {
    if (!"ACTIVE".equals(status))
      throw Problem.invalid("ACCOUNT_INACTIVE", "Account is unavailable for transfers");
    BigDecimal after = balance.add(delta);
    if (after.signum() < 0)
      throw Problem.invalid("INSUFFICIENT_BALANCE", "Insufficient available balance");
    if (after.precision() > 19)
      throw Problem.invalid("BALANCE_LIMIT", "Balance exceeds storage limit");
    balance = after;
  }

  public record View(long id, String name, BigDecimal balance, String currency, String status) {}

  public View view() {
    return new View(id, name, balance, "INR", status);
  }
}
