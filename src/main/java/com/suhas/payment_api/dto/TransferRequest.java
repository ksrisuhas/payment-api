package com.suhas.payment_api.dto;

public class TransferRequest {

    private Long fromAccount;
    private Long toAccount;
    private double amount;

    public Long getFromAccount() { return fromAccount; }
    public Long getToAccount() { return toAccount; }
    public double getAmount() { return amount; }

    public void setFromAccount(Long fromAccount) { this.fromAccount = fromAccount; }
    public void setToAccount(Long toAccount) { this.toAccount = toAccount; }
    public void setAmount(double amount) { this.amount = amount; }
}