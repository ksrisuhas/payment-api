package com.suhas.payment_api.common;

import jakarta.servlet.http.*;
import jakarta.validation.ConstraintViolationException;
import java.io.IOException;
import org.slf4j.LoggerFactory;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.*;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.json.JsonMapper;

@RestControllerAdvice
public class Errors extends ResponseEntityExceptionHandler {
  record Body(int status, String code, String message, String path, Object requestId) {}

  static Body body(HttpServletRequest req, int status, String code, String message) {
    return new Body(status, code, message, req.getRequestURI(), req.getAttribute("requestId"));
  }

  public static void write(HttpServletRequest req, HttpServletResponse res, int status, String code)
      throws IOException {
    res.setStatus(status);
    res.setContentType("application/json");
    res.getWriter()
        .write(
            JsonMapper.builder()
                .build()
                .writeValueAsString(body(req, status, code, "Access denied")));
  }

  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception ex, Object value, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    var req = ((ServletWebRequest) request).getRequest();
    return new ResponseEntity<>(
        body(req, status.value(), "REQUEST_ERROR", "Check request format, fields and route"),
        headers,
        status);
  }

  @ExceptionHandler(Problem.class)
  ResponseEntity<Body> domain(Problem e, HttpServletRequest req) {
    return ResponseEntity.status(e.status)
        .body(body(req, e.status.value(), e.code, e.getMessage()));
  }

  @ExceptionHandler(ConstraintViolationException.class)
  ResponseEntity<Body> invalid(HttpServletRequest req) {
    return ResponseEntity.badRequest()
        .body(body(req, 400, "VALIDATION_FAILED", "Invalid request values"));
  }

  @ExceptionHandler(DuplicateKeyException.class)
  ResponseEntity<Body> duplicate(HttpServletRequest req) {
    return ResponseEntity.status(409).body(body(req, 409, "CONFLICT", "Resource already exists"));
  }

  @ExceptionHandler({
    TransientDataAccessException.class,
    DataAccessResourceFailureException.class,
    org.springframework.transaction.CannotCreateTransactionException.class
  })
  ResponseEntity<Body> busy(HttpServletRequest req) {
    return ResponseEntity.status(503)
        .body(body(req, 503, "UNAVAILABLE", "Retry later using the same key"));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<Body> other(Exception e, HttpServletRequest req) {
    LoggerFactory.getLogger(Errors.class)
        .error(
            "Unexpected failure type={} requestId={}",
            e.getClass().getSimpleName(),
            req.getAttribute("requestId"));
    return ResponseEntity.internalServerError()
        .body(body(req, 500, "INTERNAL_ERROR", "Unexpected failure"));
  }
}
