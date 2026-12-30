package com.suhas.payment_api.account;

import com.suhas.payment_api.common.Problem;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class AccountService {
  private final Accounts accounts;

  public AccountService(Accounts accounts) {
    this.accounts = accounts;
  }

  public Account.View create(long user, String name) {
    return accounts.save(new Account(user, name)).view();
  }

  public Account.View get(long user, long id) {
    return accounts.findByIdAndUserId(id, user).orElseThrow(Problem::missing).view();
  }

  public List<Account.View> list(long user, int page, int size) {
    return accounts.findByUserIdOrderById(user, PageRequest.of(page, size)).stream()
        .map(Account::view)
        .toList();
  }
}
