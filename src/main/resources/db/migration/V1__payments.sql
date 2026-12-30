CREATE TABLE users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(180) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);
CREATE TABLE accounts (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  name VARCHAR(80) NOT NULL,
  balance DECIMAL(19,2) NOT NULL DEFAULT 0 CHECK (balance >= 0),
  status VARCHAR(12) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','FROZEN','CLOSED')),
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  FOREIGN KEY (user_id) REFERENCES users(id)
);
CREATE TABLE transfers (
  id CHAR(36) PRIMARY KEY,
  source_id BIGINT NOT NULL,
  destination_id BIGINT NOT NULL,
  amount DECIMAL(19,2) NOT NULL CHECK (amount > 0),
  created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CHECK (source_id <> destination_id),
  FOREIGN KEY (source_id) REFERENCES accounts(id),
  FOREIGN KEY (destination_id) REFERENCES accounts(id),
  INDEX outgoing (source_id,created_at,id),
  INDEX incoming (destination_id,created_at,id)
);
CREATE TABLE ledger_entries (
  transfer_id CHAR(36) NOT NULL,
  account_id BIGINT NOT NULL,
  delta DECIMAL(19,2) NOT NULL CHECK (delta <> 0),
  PRIMARY KEY (transfer_id,account_id),
  FOREIGN KEY (transfer_id) REFERENCES transfers(id),
  FOREIGN KEY (account_id) REFERENCES accounts(id)
);
CREATE TABLE idempotency_records (
  user_id BIGINT NOT NULL,
  request_key VARBINARY(100) NOT NULL,
  fingerprint VARCHAR(120) NOT NULL,
  transfer_id CHAR(36) UNIQUE,
  PRIMARY KEY (user_id, request_key),
  FOREIGN KEY (user_id) REFERENCES users(id),
  FOREIGN KEY (transfer_id) REFERENCES transfers(id)
);
