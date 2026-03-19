package com.suhas.payment_api.model;

import jakarta.persistence.*;

@Entity
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private double balance;

    public Account() {}

    public Account(String name, double balance) {
        this.name = name;
        this.balance = balance;
    }

    public Long getId() { return id; }

    public String getName() { return name; }

    public double getBalance() { return balance; }

    public void setName(String name) { this.name = name; }

    public void setBalance(double balance) { this.balance = balance; }
}