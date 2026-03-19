package com.suhas.payment_api.repository;

import com.suhas.payment_api.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, Long> {

}