# Concurrent transfers

At READ COMMITTED, acquire a pessimistic write lock on the lower account ID and then the higher ID. Determine which account sends funds only after both are locked. Recheck ownership, status, available funds and destination capacity against those rows. Keep all locks to transaction completion.

For two concurrent ₹1,600 withdrawals from ₹2,000, one commits and the second sees ₹400. The [MySQL tests](../src/test/java/com/suhas/payment_api/PaymentApiTest.java) also cover opposing directions, eight one-paise debits, six concurrent copies of a retry and two competing payloads.

Consistent ordering reduces deadlock risk. It cannot eliminate all contention. The API maps transient database conflicts to 503. Retry using the original key with bounded backoff. The tests use coordinated worker threads and check the database after completion. They do not measure sustained throughput.
