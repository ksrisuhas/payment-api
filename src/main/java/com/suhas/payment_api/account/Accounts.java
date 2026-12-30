package com.suhas.payment_api.account;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;

public interface Accounts extends JpaRepository<Account, Long> {
  Optional<Account> findByIdAndUserId(long id, long userId);

  List<Account> findByUserIdOrderById(long userId, Pageable page);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from Account a where a.id = :id")
  Optional<Account> locked(long id);
}
