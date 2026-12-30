package com.suhas.payment_api.common;

import org.springframework.http.HttpStatus;

public class Problem extends RuntimeException {
  public final HttpStatus status;
  public final String code;

  public Problem(HttpStatus status, String code, String message) {
    super(message);
    this.status = status;
    this.code = code;
  }

  public static Problem missing() {
    return new Problem(HttpStatus.NOT_FOUND, "NOT_FOUND", "Resource unavailable");
  }

  public static Problem invalid(String code, String message) {
    return new Problem(HttpStatus.UNPROCESSABLE_CONTENT, code, message);
  }
}
