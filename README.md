# Payment API

**What happens if the bank records your transfer but the response never reaches you?** This Java service lets you retry a simulated INR transfer, recover its original receipt and verify that your balance changed once.

[![Payment checks](https://github.com/ksrisuhas/payment-api/actions/workflows/ci.yml/badge.svg)](https://github.com/ksrisuhas/payment-api/actions/workflows/ci.yml) · [One-minute walkthrough](docs/walkthrough.mp4) · [Sample receipt](docs/examples/receipt.json) · [Postman](postman/Payment-API.postman_collection.json) · [Design and trade-offs](docs/architecture.md)

![Replaying a 500 rupee transfer returns the previous transfer ID and leaves Asha with 1,500 rupees](docs/screenshots/retry.png)

## Try the retry

From a checkout of this revision, run Docker Compose with port 8080 free.

```sh
docker compose up --build -d
```

Wait for [health](http://127.0.0.1:8080/actuator/health) to report `UP`, then open the [local demo](http://127.0.0.1:8080/demo.html). All balances are fictional. The page signs in as Asha and calls the same REST endpoints as [Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html).

| Action on a fresh demo | Response | Asha's balance |
| --- | --- | --- |
| [Start](docs/screenshots/start.png) | Two seeded transfers cancel each other out | ₹2,000 |
| [Send ₹500](docs/screenshots/send.png) | `201` and a new receipt | ₹1,500 |
| [Retry same key](docs/screenshots/retry.png) | `200` with the same transfer ID | ₹1,500 |
| [Try ₹9,999](docs/screenshots/fail.png) | `422` and [an error with a request ID](docs/examples/insufficient.json) | ₹1,500 |

Reloading creates a new key. `docker compose down` removes the disposable database. Keep the demo on loopback. It contains public sample accounts.

## Engineering choices

- **Money.** Java 17, Spring Boot 4, BigDecimal and MySQL DECIMAL(19,2). Reject sub-paise values and disallow client-supplied opening balances.
- **Atomic writes.** [TransferService](src/main/java/com/suhas/payment_api/transfer/TransferService.java) locks both accounts in ID order. One transaction updates balances, saves the receipt, writes two equal and opposite entries and records the retry result.
- **Concurrent retries.** [RequestKeys](src/main/java/com/suhas/payment_api/idempotency/RequestKeys.java) serializes requests on a unique user/key pair. Reusing a completed key with a different amount returns `409`.
- **Access.** Spring Security checks bearer JWTs. Account lists, history and receipts are scoped to the authenticated user. Passwords use BCrypt.
- **Verification.** [Integration tests](src/test/java/com/suhas/payment_api/PaymentApiTest.java) race competing transfers and force a ledger write to fail after both balances have been flushed. Each test checks reconciliation.

## Run the checks

```sh
./mvnw clean verify
python3 scripts/smoke.py
```

The first command needs JDK 17 and Docker for Testcontainers. The second requires the running Compose demo and transfers ₹5. The build enforces an **85% line coverage minimum**. [Testing and reports](docs/testing.md) explains how to reproduce the results and inspect the CI artifacts.

## Explore the API

| Area | Routes under `/api/v1` |
| --- | --- |
| Identity | `POST /auth/register`, `POST /auth/login`, `GET /auth/me` |
| Accounts | `GET /accounts`, `POST /accounts`, `GET /accounts/{id}`, `GET /accounts/{id}/balance` |
| Payments | `POST /transfers`, `GET /transfers/{id}`, `GET /transfers` |
| Activity | `GET /accounts/{id}/transactions` |

[Setup including Windows](docs/installation.md) · [Requests, filters and errors](docs/api-guide.md) · [Schema and migration](docs/database.md) · [Concurrency](docs/concurrency.md) · [Retries](docs/idempotency.md)

This is a single-currency learning project with one database. It has no banking connection, real settlement, customer verification or external payment gateway. The original unversioned API has been replaced. Use a fresh database and follow the migration guide if keeping legacy records.

Maintained by [Kotha Sri Suhas](https://github.com/ksrisuhas).
