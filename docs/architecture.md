# How a transfer commits

A single Spring Boot application owns the data. Spring Data JPA handles account entities and row locks. JdbcTemplate handles explicit inserts and filtered reads. Both use the same datasource and Spring transaction manager.

```mermaid
flowchart LR
  Client[Demo, Postman or REST client] --> Security[Bearer authentication]
  Security --> API[Controllers and validation]
  API --> Accounts[Account service]
  API --> Transfers[Transfer service]
  API --> History[Scoped history]
  Transfers --> Keys[Request keys]
  Transfers --> Ledger[Ledger entries]
  Transfers --> AccountsDB[Account row locks]
  Accounts --> DB[(MySQL)]
  AccountsDB --> DB
  Keys --> DB
  Ledger --> DB
  History --> DB
```

```mermaid
sequenceDiagram
  participant C as Client
  participant S as Transfer service
  participant D as MySQL
  C->>S: POST with key, account IDs and amount
  S->>D: Begin and claim user/key
  alt Existing key
    D-->>S: Original parameters and receipt ID
    S-->>C: 200 original receipt or 409 conflict
  else New key
    S->>D: Lock accounts in ID order
    S->>S: Check sender, status and amount
    S->>D: Flush balances, insert receipt and two entries
    S->>D: Attach receipt to key and commit
    S-->>C: 201 Created
  end
```

A runtime failure before commit rolls back all changes. A network failure after commit requires a retry with the same key. No external service participates in this transaction.

[Concurrency](concurrency.md) · [Request keys](idempotency.md) · [Schema](database.md) · [Design decisions](decisions/001-storage.md)
