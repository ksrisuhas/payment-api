# Retrying a payment

The primary key is the authenticated user ID plus the case-sensitive request key. The stored fingerprint consists of the two integer IDs and a two-decimal amount. Requests for ₹500 and ₹500.00 compare equal.

1. A no-op upsert and locking read serialize competing claims inside the transfer transaction.
2. The first committed payment binds its receipt to the key. A matching retry returns that receipt with HTTP 200 and Idempotency-Replayed set to true.
3. A different payload under the same committed key returns 409. A different user has a separate key space.
4. A pre-commit failure rolls back the claim. A waiting attempt can then proceed. An unknown outcome should be retried with identical fields and the same key.

The simulator retains committed keys for the lifetime of the database. A new key is a new payment. The guarantee ends if the database is reset.
