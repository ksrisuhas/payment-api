-- Run in a single transaction on a NEW database after staging verified owners.
-- See docs/database.md. Any error requires a rollback by the caller.
INSERT INTO accounts (id, user_id, name, balance)
SELECT legacy_id, owner_id, label,
       CASE WHEN opening >= 0 AND opening = TRUNCATE(opening,2)
                 AND opening <= 99999999999999999.99 AND legacy_id > 0
                 AND CHAR_LENGTH(TRIM(label)) BETWEEN 1 AND 80
            THEN opening ELSE NULL END
FROM verified_openings;

INSERT INTO opening_positions (account_id,amount)
SELECT a.id,a.balance FROM accounts a JOIN verified_openings v ON a.id=v.legacy_id;
