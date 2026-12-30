-- A snapshot for demo funding or migration. New accounts start at zero.
CREATE TABLE opening_positions (
  account_id BIGINT PRIMARY KEY,
  amount DECIMAL(19,2) NOT NULL CHECK (amount >= 0),
  FOREIGN KEY (account_id) REFERENCES accounts(id)
);
