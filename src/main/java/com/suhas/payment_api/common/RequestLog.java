package com.suhas.payment_api.common;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.slf4j.*;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(-200)
public class RequestLog extends OncePerRequestFilter {
  private static final Logger log = LoggerFactory.getLogger(RequestLog.class);

  protected void doFilterInternal(
      HttpServletRequest req, HttpServletResponse res, FilterChain chain)
      throws IOException, ServletException {
    String id = java.util.UUID.randomUUID().toString();
    req.setAttribute("requestId", id);
    res.setHeader("X-Request-Id", id);
    try (var ignored = MDC.putCloseable("requestId", id)) {
      chain.doFilter(req, res);
    } finally {
      log.atInfo()
          .addKeyValue("requestId", id)
          .addKeyValue("method", req.getMethod())
          .addKeyValue("status", res.getStatus())
          .log("HTTP request");
    }
  }
}
