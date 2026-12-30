# API guide

[Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html) · [Screenshot](screenshots/swagger.png) · [OpenAPI JSON](http://127.0.0.1:8080/v3/api-docs)

In Postman import the [collection](../postman/Payment-API.postman_collection.json) and [environment](../postman/Local.postman_environment.json), select Payment API local and run all twelve requests in order. The login script saves the bearer token and generates a new key. Each run spends ₹500 of the sample balance. Reset Compose before repeating if needed. Do not export populated tokens.

## Shell walkthrough

With the demo running, use a POSIX shell with curl and Python 3.

```sh
api=http://127.0.0.1:8080/api/v1
token=$(curl -fsS "$api/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"asha@example.test","password":"Demo-wallet-2026"}' |
  python3 -c 'import json,sys;print(json.load(sys.stdin)["accessToken"])')
curl -i "$api/transfers" -H "Authorization: Bearer $token" \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: guide-001' \
  -d '{"fromAccountId":101,"toAccountId":102,"amount":500.00}'
curl -fsS "$api/accounts/101/transactions?direction=OUTGOING&minAmount=50&size=10" \
  -H "Authorization: Bearer $token"
```

Repeat the transfer command for an identical receipt. Change the amount under that key to trigger a conflict. Use demo user `ravi@example.test` with the same sample password to inspect the receiving side. In Swagger, paste just the access token into Authorize.

## Contract

- Register or log in with email and password. Passwords must have 10–72 characters and fit within 72 UTF-8 bytes. Tokens last 15 minutes. Login and registration share a per-process limit of 20 attempts per client IP per fixed minute.
- New account JSON accepts only `{"name":"Travel"}`. Its starting balance is zero. This simulator has no public funding endpoint. Account lists accept page and size.
- Transfers require positive integer account IDs, a positive INR amount with up to two fractional digits, and a case-sensitive Idempotency-Key of 1–100 letters, digits or `._:-`. See [retry semantics](idempotency.md).
- Transfer history supports `page` (zero-based), `size` (1–100, default 20), `sort` (ASC or DESC), `direction` (INCOMING or OUTGOING), `reference` (exact transfer ID), inclusive `minAmount` and `maxAmount`, `since` (inclusive) and `until` (exclusive). Dates are ISO instants such as `2026-01-01T00:00:00Z`. Ties sort by ID. The global view includes transfers involving any owned account.

| HTTP | Meaning |
| --- | --- |
| 200 / 201 | Read or replay / new record |
| 400 | Malformed JSON, validation failure or invalid filter range |
| 401 / 403 | Authentication failed / operation denied |
| 404 | Missing or private resource |
| 409 | Duplicate registration or changed payload for a committed key |
| 422 | Same account, unavailable account, insufficient funds or balance limit |
| 429 | Authentication rate limit |
| 500 / 503 | Unexpected failure / temporary database failure |

Use the X-Request-Id header for troubleshooting. Never paste the bearer token into an issue. See [receipt](examples/receipt.json) and [rejection](examples/insufficient.json).

## Upgrading clients

Move `/accounts` and `/accounts/{id}` under `/api/v1` and authenticate first. Replace `POST /accounts/transfer` with `POST /api/v1/transfers` and rename fromAccount and toAccount to fromAccountId and toAccountId. Parse a JSON receipt instead of a text success string. Replace `GET /accounts/transactions` with the scoped `GET /api/v1/transfers`.
