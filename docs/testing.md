# Reproduce the checks

Run `./mvnw clean verify` with Docker and Java 17, or `.\mvnw.cmd clean verify` on Windows. The default suite provisions MySQL 8.4 using Testcontainers. No live credentials or payment services are required. Avoid setting PAYMENT_TEST_URL. It is a local test override limited to an empty loopback schema named paytest. The tests deliberately delete synthetic records and exercise schema constraints.

- [Domain tests](../src/test/java/com/suhas/payment_api/DomainTest.java) exercise precision, amount validation, invalid key completion and same-account rejection.
- [Login limit](../src/test/java/com/suhas/payment_api/auth/LoginLimitTest.java) checks isolation by client and the next time window.
- [API and database tests](../src/test/java/com/suhas/payment_api/PaymentApiTest.java) cover access control, replay, filtering, concurrent debits, rollback, migration and reconciliation. A failed ledger constraint must leave neither changed balances nor a receipt nor a committed key.
- [Smoke test](../scripts/smoke.py) exercises the packaged demo via HTTP. Start Compose first. The Postman collection uses a separate key and spends ₹500.

Check `target/surefire-reports` for case counts and `target/site/jacoco/index.html` for coverage. The minimum is 85% of executable Java lines across the application bundle. Browser JavaScript, SQL and scripts are outside that figure.

[GitHub Actions](../.github/workflows/ci.yml) checks Java formatting, runs the suite, generates a CycloneDX inventory, scans high and critical dependency advisories, checks for an incomplete scan, runs Gitleaks against the checkout and starts Docker Compose for the smoke test. The verify job uploads reports as the test-reports artifact. Secret scanning covers the checked-out files. It cannot revoke credentials or certify earlier Git history.
