package com.suhas.payment_api.auth;

import static org.junit.jupiter.api.Assertions.*;

import com.suhas.payment_api.common.Problem;
import org.junit.jupiter.api.Test;

class LoginLimitTest {
  @Test
  void fixedWindowIsPerClient() {
    var limit = new LoginLimit();
    for (int i = 0; i < 20; i++) limit.check("a", 1000);
    assertEquals(429, assertThrows(Problem.class, () -> limit.check("a", 59999)).status.value());
    limit.check("b", 59999);
    limit.check("a", 60000);
  }
}
