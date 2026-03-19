package com.suhas.payment_api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long fromAccount;
    private Long toAccount;
    private double amount;

    private LocalDateTime timestamp;

    public Transaction() {}

    public Transaction(Long fromAccount, Long toAccount, double amount) {
        this.fromAccount = fromAccount;
        this.toAccount = toAccount;
        this.amount = amount;
        this.timestamp = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getFromAccount() { return fromAccount; }
    public Long getToAccount() { return toAccount; }
    public double getAmount() { return amount; }
    public LocalDateTime getTimestamp() { return timestamp; }
}