package com.suhas.payment_api.service;

import com.suhas.payment_api.model.Account;
import com.suhas.payment_api.model.Transaction;
import com.suhas.payment_api.repository.AccountRepository;
import com.suhas.payment_api.repository.TransactionRepository;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AccountService {

    private final AccountRepository repository;
    private final TransactionRepository transactionRepository;

    // Updated constructor (IMPORTANT)
    public AccountService(AccountRepository repository, TransactionRepository transactionRepository) {
        this.repository = repository;
        this.transactionRepository = transactionRepository;
    }

    // get all accounts
    public List<Account> getAllAccounts() {
        return repository.findAll();
    }

    // create account
    public Account createAccount(Account account) {
        return repository.save(account);
    }

    // get account by id
    public Account getAccount(Long id) {
        return repository.findById(id).orElseThrow();
    }

    // transfer money + save transaction
    public void transfer(Long fromId, Long toId, double amount) {

        Account from = repository.findById(fromId).orElseThrow();
        Account to = repository.findById(toId).orElseThrow();

        if (from.getBalance() < amount) {
            throw new RuntimeException("Insufficient balance");
        }

        from.setBalance(from.getBalance() - amount);
        to.setBalance(to.getBalance() + amount);

        repository.save(from);
        repository.save(to);
        
        Transaction transaction = new Transaction(fromId, toId, amount);
        transactionRepository.save(transaction);
    }
}