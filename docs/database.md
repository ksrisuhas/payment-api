# Ledger and migration

```mermaid
erDiagram
    USERS ||--o{ ACCOUNTS : owns
    USERS ||--o{ IDEMPOTENCY_RECORDS : submits
    ACCOUNTS ||--o| OPENING_POSITIONS : starts
    ACCOUNTS ||--o{ TRANSFERS : sends
    ACCOUNTS ||--o{ TRANSFERS : receives
    TRANSFERS ||--|{ LEDGER_ENTRIES : posts
    ACCOUNTS ||--o{ LEDGER_ENTRIES : records
    TRANSFERS o|--o| IDEMPOTENCY_RECORDS : resolves
```

[Flyway V1](../src/main/resources/db/migration/V1__payments.sql) defines the five operational tables, indexes, amount constraints and foreign keys. [V2](../src/main/resources/db/migration/V2__opening_positions.sql) records opening positions. Accounts with no opening record start at zero.

Each transfer has a negative sender entry and an equal positive recipient entry. For a ₹500 transfer, ₹2,000 and ₹1,000 become ₹1,500 and ₹1,500. [Ledger.mismatches](../src/main/java/com/suhas/payment_api/ledger/Ledger.java) checks entry count, sign, amount and account IDs, then compares each balance with its opening plus net activity. This check runs in tests. No automatic repair runs on startup.

## Legacy data requires an explicit cutover

The old schema lacks authenticated owners and used floating-point amounts. No legacy records are changed at startup.

1. Stop writes, back up the old database and verify the backup separately. Preserve the old transaction history read-only. Current balances already include its effects.
2. Apply Flyway to a **new empty schema** without the demo profile. Provision users and verify owner IDs independently. Do not infer ownership from account names.
3. With MySQL strict mode enabled, stage a reviewed extract in the new database. Reject out-of-range values before loading. Compare the source values with the staged decimals and resolve precision discrepancies manually.
4. Create the following table outside the import transaction. Populate it only with confirmed mappings and balances.

```sql
CREATE TABLE verified_openings (
  legacy_id BIGINT PRIMARY KEY,
  owner_id BIGINT NOT NULL,
  label VARCHAR(80) NOT NULL,
  opening DECIMAL(30,10) NOT NULL
);
```

5. With application writes paused, start a transaction in a single SQL session. Execute [import-openings.sql](../scripts/import-openings.sql) in that same session. Roll back on any error. The script relies on strict mode, a non-null balance and foreign keys. It accepts valid opening amounts and rejects negative and sub-paise amounts.
6. Compare every ID, owner and balance, the row count and the sum of balances against the approved snapshot. Run the reconciliation checks before committing. Roll back on any difference. Retain the source and a rollback plan until the new schema is verified.

Tests use synthetic rows and roll the transaction back. They do not migrate a user's database. Legacy history stays in the archive so the service never counts its transfers twice.
