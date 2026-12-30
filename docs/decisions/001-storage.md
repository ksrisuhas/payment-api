# Decision 001 · Keep transfer state in MySQL

**Decision.** Use one database transaction for balances, receipt, signed entries and retry state. Keep a current balance for fast reads and reconstruct it independently during reconciliation.

**Trade-offs.** A popular account serializes writers. A retry record consumes storage for as long as we promise replay. JPA writes must be flushed deliberately before the SQL ledger insert to test that a late failure rolls everything back. The service exposes no balance-edit or ledger-edit endpoint. A database administrator could still alter records.

**Interview prompts**

1. Why does a transaction alone fall short? Two transfers can read the same available balance before either writes. Explain the second lock acquisition in [TransferService](../../src/main/java/com/suhas/payment_api/transfer/TransferService.java).
2. Why keep the key in MySQL? A committed balance update and an independently cached key could disagree after a crash.
3. Which test establishes rollback? The test adds a temporary ledger constraint, checks the specific error and verifies both balances and every related row after failure.
4. How would this change for an external gateway? A local transaction cannot commit an external charge. Define a separate settlement lifecycle, persist outgoing work and reconcile provider results before claiming completion. No gateway exists here.
