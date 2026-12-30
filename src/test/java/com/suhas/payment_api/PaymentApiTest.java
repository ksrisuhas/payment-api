package com.suhas.payment_api;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.suhas.payment_api.common.Problem;
import com.suhas.payment_api.ledger.Ledger;
import com.suhas.payment_api.transfer.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.testcontainers.mysql.MySQLContainer;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PaymentApiTest {
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry properties) {
    String url = System.getenv("PAYMENT_TEST_URL");
    if (url == null) {
      var mysql = new MySQLContainer("mysql:8.4");
      mysql.start();
      properties.add("spring.datasource.url", mysql::getJdbcUrl);
      properties.add("spring.datasource.username", mysql::getUsername);
      properties.add("spring.datasource.password", mysql::getPassword);
    } else {
      if (!url.matches("jdbc:mysql://127[.]0[.]0[.]1:[0-9]+/paytest"))
        throw new IllegalArgumentException("Use disposable paytest only");
      try (var connection =
              java.sql.DriverManager.getConnection(
                  url, System.getenv("DB_USERNAME"), System.getenv("DB_PASSWORD"));
          var query = connection.createStatement();
          var tables = query.executeQuery("SHOW TABLES")) {
        if (tables.next()) throw new IllegalStateException("Refusing a nonempty test database");
      } catch (java.sql.SQLException ex) {
        throw new IllegalStateException(ex);
      }
      properties.add("spring.datasource.url", () -> url);
    }
  }

  @Autowired MockMvc mvc;
  @Autowired TransferService service;
  @Autowired JdbcTemplate db;
  @Autowired Ledger ledger;
  String token;
  static final String API = "/api/v1",
      TRANS = API + "/transfers",
      AC = API + "/accounts",
      AUTH = API + "/auth";
  static final String DATA = "{\"fromAccountId\":101,\"toAccountId\":102,\"amount\":500}";

  @BeforeAll
  void login() throws Exception {
    String body =
        mvc.perform(
                post(AUTH + "/login")
                    .contentType("application/json")
                    .content("{\"email\":\"asha@example.test\",\"password\":\"Demo-wallet-2026\"}"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    token = "Bearer " + JsonMapper.builder().build().readTree(body).get("accessToken").asString();
    assertEquals(0, ledger.mismatches());
  }

  @BeforeEach
  void reset() {
    for (String table : List.of("idempotency_records", "ledger_entries", "transfers"))
      db.update("DELETE FROM " + table);
    db.update(
        "UPDATE accounts a JOIN opening_positions o ON a.id=o.account_id SET"
            + " a.balance=o.amount,a.status='ACTIVE'");
  }

  @AfterEach
  void reconcile() {
    assertEquals(0, ledger.mismatches());
  }

  ResultActions pay(String key, String data) throws Exception {
    return mvc.perform(
        post(TRANS)
            .header("Authorization", token)
            .header("Idempotency-Key", key)
            .contentType("application/json")
            .content(data));
  }

  ResultActions read(String path) throws Exception {
    return mvc.perform(get(API + path).header("Authorization", token));
  }

  TransferRequest request(long a, long b, String amount) {
    return new TransferRequest(a, b, new BigDecimal(amount));
  }

  void balance(long id, String expected) {
    assertEquals(
        new BigDecimal(expected),
        db.queryForObject("SELECT balance FROM accounts WHERE id=?", BigDecimal.class, id));
  }

  int rows(String table) {
    return db.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
  }

  @Test
  void replayAndConflict() throws Exception {
    var r =
        pay("retry", DATA)
            .andExpect(status().isCreated())
            .andExpect(header().string("Idempotency-Replayed", "false"))
            .andReturn()
            .getResponse();
    pay("retry", DATA.replace("500", "500.00"))
        .andExpect(status().isOk())
        .andExpect(header().string("Idempotency-Replayed", "true"))
        .andExpect(content().json(r.getContentAsString()));
    pay("retry", DATA.replace("500", "501"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("KEY_CONFLICT"));
    mvc.perform(get(r.getHeader("Location")).header("Authorization", token))
        .andExpect(status().isOk())
        .andExpect(content().json(r.getContentAsString()));
    assertEquals(1, rows("transfers"));
    assertEquals(2, rows("ledger_entries"));
    balance(101, "1500.00");
    balance(102, "1500.00");
  }

  @Test
  void decimalMath() {
    for (int i = 0; i < 3; i++) service.transfer(1, "c" + i, request(101, 102, "0.10"));
    balance(101, "1999.70");
    balance(102, "1000.30");
  }

  @Test
  void scopedKeys() {
    service.transfer(1, "one", request(101, 102, "100"));
    service.transfer(2, "one", request(102, 101, "100"));
    assertEquals(2, rows("transfers"));
  }

  @Test
  void entireBalance() {
    service.transfer(1, "full", request(101, 102, "2000"));
    balance(101, "0.00");
    balance(102, "3000.00");
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "-10", "0.001", "null", "999999999999999999.99", "\"abc\""})
  void badTransferAmount(String amount) throws Exception {
    pay("bad", DATA.replace("500", amount)).andExpect(status().isBadRequest());
    assertEquals(0, rows("transfers"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"{}", "[]", "{", "null", "{\"fromAccountId\":101}", "{\"extra\":1}"})
  void badBody(String json) throws Exception {
    pay("bad", json).andExpect(status().isBadRequest()).andExpect(jsonPath("$.requestId").exists());
  }

  @ParameterizedTest
  @ValueSource(strings = {"101", "102"})
  void missingOrZeroId(String id) throws Exception {
    for (String x : List.of("null", "0", "-1"))
      pay("bad", DATA.replace(id, x)).andExpect(status().isBadRequest());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "with space", "@@@"})
  void invalidKey(String key) throws Exception {
    pay(key, DATA).andExpect(status().isBadRequest());
  }

  @Test
  void missingKey() throws Exception {
    mvc.perform(
            post(TRANS)
                .header("Authorization", token)
                .contentType("application/json")
                .content(DATA))
        .andExpect(status().isBadRequest());
  }

  @Test
  void sameAccount() throws Exception {
    pay("same", DATA.replace("102", "101")).andExpect(status().is(422));
  }

  @Test
  void retryAfterFailure() throws Exception {
    pay("a", DATA.replace("500", "3000")).andExpect(status().is(422));
    assertEquals(0, rows("idempotency_records"));
    pay("a", DATA).andExpect(status().isCreated());
  }

  @ParameterizedTest
  @CsvSource({"101,FROZEN", "102,FROZEN", "101,CLOSED", "102,CLOSED"})
  void blocked(long account, String state) throws Exception {
    db.update("UPDATE accounts SET status=? WHERE id=?", state, account);
    pay("a", DATA).andExpect(status().is(422));
    balance(101, "2000.00");
  }

  @ParameterizedTest
  @CsvSource({"101,999999", "999999,101", "102,101"})
  void unavailable(long from, long to) {
    var e = assertThrows(Problem.class, () -> service.transfer(1, "a", request(from, to, "1")));
    assertEquals(404, e.status.value());
  }

  @Test
  void ledgerFailureRollsBackFlushedBalances() {
    db.execute("ALTER TABLE ledger_entries ADD CONSTRAINT test_failure CHECK (delta <> 123.45)");
    try {
      var failure =
          assertThrows(
              org.springframework.dao.DataAccessException.class,
              () -> service.transfer(1, "fail", request(101, 102, "123.45")));
      assertTrue(failure.getMostSpecificCause().getMessage().contains("test_failure"));
      balance(101, "2000.00");
      balance(102, "1000.00");
      assertEquals(0, rows("transfers"));
      assertEquals(0, rows("idempotency_records"));
      assertEquals(0, rows("ledger_entries"));
    } finally {
      db.execute("ALTER TABLE ledger_entries DROP CHECK test_failure");
    }
  }

  @Test
  void detectImbalance() {
    service.transfer(1, "one", request(101, 102, "40"));
    db.update("UPDATE ledger_entries SET delta=41 WHERE delta=40");
    try {
      assertTrue(ledger.mismatches() > 0);
    } finally {
      db.update("UPDATE ledger_entries SET delta=40 WHERE delta=41");
    }
  }

  List<String> race(int n, java.util.function.IntFunction<TransferService.Result> fn)
      throws Exception {
    var pool = Executors.newFixedThreadPool(n);
    var barrier = new CyclicBarrier(n);
    try {
      var futures =
          IntStream.range(0, n)
              .mapToObj(
                  i ->
                      pool.submit(
                          () -> {
                            barrier.await(5, TimeUnit.SECONDS);
                            try {
                              return fn.apply(i).receipt().transferId();
                            } catch (Problem e) {
                              return e.code;
                            }
                          }))
              .toList();
      List<String> out = new ArrayList<>();
      for (var f : futures) out.add(f.get(20, TimeUnit.SECONDS));
      return out;
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void simultaneousRetries() throws Exception {
    var ids = race(6, i -> service.transfer(1, "retry", request(101, 102, "20")));
    assertEquals(1, new HashSet<>(ids).size());
    assertEquals(1, rows("transfers"));
    balance(101, "1980.00");
  }

  @Test
  void simultaneousConflict() throws Exception {
    var results =
        race(2, i -> service.transfer(1, "retry", request(101, 102, i == 0 ? "20" : "30")));
    assertEquals(1, Collections.frequency(results, "KEY_CONFLICT"));
    assertEquals(1, rows("transfers"));
  }

  @Test
  void cannotOverspend() throws Exception {
    var results = race(2, i -> service.transfer(1, "spend" + i, request(101, 102, "1600")));
    assertEquals(1, Collections.frequency(results, "INSUFFICIENT_BALANCE"));
    balance(101, "400.00");
    balance(102, "2600.00");
    assertEquals(1, rows("transfers"));
  }

  @Test
  void oppositeDirection() throws Exception {
    race(
        6,
        i ->
            i % 2 == 0
                ? service.transfer(1, "out" + i, request(101, 102, "10"))
                : service.transfer(2, "in" + i, request(102, 101, "10")));
    balance(101, "2000.00");
    balance(102, "1000.00");
    assertEquals(6, rows("transfers"));
  }

  @Test
  void simultaneousSmallDebits() throws Exception {
    race(8, i -> service.transfer(1, "cent" + i, request(101, 102, "0.01")));
    balance(101, "1999.92");
    assertEquals(16, rows("ledger_entries"));
  }

  @Test
  void registerOwnAndRead() throws Exception {
    String data = "{\"email\":\"new@example.test\",\"password\":\"Example-only-2026\"}";
    mvc.perform(post(AUTH + "/register").contentType("application/json").content(data))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.password").doesNotExist());
    mvc.perform(post(AUTH + "/register").contentType("application/json").content(data))
        .andExpect(status().isConflict());
    read("/auth/me").andExpect(jsonPath("$.email").value("asha@example.test"));
    mvc.perform(
            post(AC)
                .header("Authorization", token)
                .contentType("application/json")
                .content("{\"name\":\"Wallet\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.balance").value(0));
    read("/accounts?size=1").andExpect(jsonPath("$[0].id").value(101));
    read("/accounts/101").andExpect(jsonPath("$.currency").value("INR"));
    read("/accounts/101/balance").andExpect(jsonPath("$.balance").value(2000));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{}",
        "{\"name\":\" \"}",
        "{\"name\":\"abc\",\"balance\":900}",
        "{\"name\":\"abc\",\"userId\":2}"
      })
  void rejectAccountChanges(String data) throws Exception {
    mvc.perform(
            post(AC).header("Authorization", token).contentType("application/json").content(data))
        .andExpect(status().isBadRequest());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/accounts",
        "/auth/me",
        "/transfers",
        "/accounts/101/transactions",
        "/accounts/101/balance"
      })
  void protectedRoute(String route) throws Exception {
    mvc.perform(get(API + route)).andExpect(status().isUnauthorized());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/accounts/102",
        "/accounts/102/transactions",
        "/accounts/102/balance",
        "/transfers/unknown"
      })
  void foreignOrMissing(String route) throws Exception {
    read(route).andExpect(status().isNotFound());
  }

  @Test
  void invalidToken() throws Exception {
    mvc.perform(get(AC).header("Authorization", "Bearer not-a-token"))
        .andExpect(status().isUnauthorized());
  }

  @ParameterizedTest
  @ValueSource(strings = {"asha@example.test", "nobody@example.test"})
  void badLogin(String email) throws Exception {
    mvc.perform(
            post(AUTH + "/login")
                .contentType("application/json")
                .content("{\"email\":\"" + email + "\",\"password\":\"not-the-right-password\"}"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void badRegistration() throws Exception {
    mvc.perform(
            post(AUTH + "/register")
                .contentType("application/json")
                .content("{\"email\":\"bad\",\"password\":\"short\"}"))
        .andExpect(status().isBadRequest());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "size=101",
        "page=-1",
        "size=0",
        "direction=XYZ",
        "minAmount=-1",
        "minAmount=100&maxAmount=5",
        "since=2026-01-10T00:00:00Z&until=2026-01-01T00:00:00Z"
      })
  void badFilter(String query) throws Exception {
    read("/transfers?" + query).andExpect(status().isBadRequest());
  }

  @Test
  void filter() throws Exception {
    var one = service.transfer(1, "out", request(101, 102, "10")).receipt();
    service.transfer(2, "in", request(102, 101, "5"));
    read("/transfers?direction=INCOMING")
        .andExpect(jsonPath("$[0].amount").value(5))
        .andExpect(jsonPath("$.length()").value(1));
    read("/transfers?direction=OUTGOING&minAmount=9&maxAmount=10&sort=ASC&size=1&page=0&since=2000-01-01T00:00:00Z&until=2100-01-01T00:00:00Z")
        .andExpect(jsonPath("$[0].transferId").value(one.transferId()));
    read("/accounts/101/transactions?reference=" + one.transferId())
        .andExpect(jsonPath("$.length()").value(1));
    read("/transfers").andExpect(jsonPath("$.length()").value(2));
  }

  @Test
  void healthAndSpec() throws Exception {
    mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    mvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paths['/api/v1/transfers']").exists());
  }

  @Test
  void rejectFractionalIdentifiers() throws Exception {
    pay("fraction", DATA.replace("101", "101.5")).andExpect(status().isBadRequest());
  }

  @Test
  void invalidRegistrationBytes() throws Exception {
    mvc.perform(
            post(AUTH + "/register")
                .contentType("application/json")
                .content("{\"email\":\"j@example.test\",\"password\":\"" + "₹".repeat(25) + "\"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void foreignReceiptHidden() throws Exception {
    db.update("INSERT INTO accounts (id,user_id,name) VALUES(777,2,'second')");
    try {
      var r = service.transfer(2, "foreign", request(102, 777, "1")).receipt();
      read("/transfers/" + r.transferId()).andExpect(status().isNotFound());
      read("/transfers").andExpect(jsonPath("$.length()").value(0));
    } finally {
      reset();
      db.update("DELETE FROM accounts WHERE id=777");
    }
  }

  @Test
  void failureAfterDebit() {
    db.update("UPDATE accounts SET status='FROZEN' WHERE id=102");
    assertThrows(Problem.class, () -> service.transfer(1, "invalid", request(101, 102, "10")));
    balance(101, "2000.00");
    balance(102, "1000.00");
    assertEquals(0, rows("transfers"));
    assertEquals(0, rows("idempotency_records"));
  }

  @Test
  void demoPage() throws Exception {
    mvc.perform(get("/demo.html")).andExpect(status().isOk());
  }

  @Autowired org.springframework.transaction.PlatformTransactionManager tx;

  @ParameterizedTest
  @ValueSource(strings = {"125.25", "-1.00", "0.001"})
  void migration(String amount) throws Exception {
    String sql =
        java.nio.file.Files.readString(java.nio.file.Path.of("scripts/import-openings.sql"));
    db.execute(
        "CREATE TABLE verified_openings(legacy_id BIGINT PRIMARY KEY,owner_id BIGINT NOT NULL,label"
            + " VARCHAR(80) NOT NULL,opening DECIMAL(30,10) NOT NULL)");
    try {
      db.update("INSERT INTO verified_openings VALUES (8001,1,'Legacy',?)", new BigDecimal(amount));
      var template = new org.springframework.transaction.support.TransactionTemplate(tx);
      Runnable run =
          () ->
              template.executeWithoutResult(
                  status -> {
                    for (String statement : sql.split(";"))
                      if (!statement.isBlank()) db.execute(statement);
                    balance(8001, "125.25");
                    assertEquals(0, ledger.mismatches());
                    status.setRollbackOnly();
                  });
      if (amount.equals("125.25")) run.run();
      else assertThrows(org.springframework.dao.DataAccessException.class, run::run);
      assertEquals(
          0, db.queryForObject("SELECT COUNT(*) FROM accounts WHERE id=8001", Integer.class));
    } finally {
      db.execute("DROP TABLE verified_openings");
    }
  }
}
