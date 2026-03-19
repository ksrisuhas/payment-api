package com.suhas.payment_api.controller;

import com.suhas.payment_api.model.Account;
import com.suhas.payment_api.model.Transaction;
import com.suhas.payment_api.repository.TransactionRepository;
import com.suhas.payment_api.service.AccountService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/accounts")
public class AccountController {

    private final AccountService service;
    private final TransactionRepository transactionRepository;

    // ✅ Updated constructor
    public AccountController(AccountService service, TransactionRepository transactionRepository) {
        this.service = service;
        this.transactionRepository = transactionRepository;
    }

    // get all accounts
    @GetMapping
    public List<Account> getAccounts() {
        return service.getAllAccounts();
    }

    // create account
    @PostMapping
    public Account createAccount(@RequestBody Account account) {
        return service.createAccount(account);
    }

    // get account by id
    @GetMapping("/{id}")
    public Account getAccount(@PathVariable Long id) {
        return service.getAccount(id);
    }

    // transfer money
    @PostMapping("/transfer")
    public String transfer(@RequestBody com.suhas.payment_api.dto.TransferRequest request) {

        service.transfer(
                request.getFromAccount(),
                request.getToAccount(),
                request.getAmount()
        );

        return "Transfer Successful";
    }

    // ✅ NEW: get all transactions
    @GetMapping("/transactions")
    public List<Transaction> getTransactions() {
        return transactionRepository.findAll();
    }
}