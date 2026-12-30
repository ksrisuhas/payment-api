package com.suhas.payment_api.auth;

import com.suhas.payment_api.common.Problem;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class LoginLimit {
  private final Map<String, Integer> attempts = new HashMap<>();
  private long window;

  synchronized void check(String ip, long now) {
    if (now / 60000 != window) {
      attempts.clear();
      window = now / 60000;
    }
    if ((attempts.size() >= 10000 && !attempts.containsKey(ip))
        || attempts.merge(ip, 1, Integer::sum) > 20)
      throw new Problem(
          HttpStatus.TOO_MANY_REQUESTS, "TRY_LATER", "Retry after the current minute");
  }
}
