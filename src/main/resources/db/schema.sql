-- Users: login, hashed password, role and optional contact channels.
CREATE TABLE IF NOT EXISTS users (
    id               BIGSERIAL PRIMARY KEY,
    username         VARCHAR(100) NOT NULL UNIQUE,
    password_hash    VARCHAR(255) NOT NULL,
    role             VARCHAR(20)  NOT NULL CHECK (role IN ('ADMIN', 'USER')),
    phone            VARCHAR(32),
    email            VARCHAR(255),
    telegram_chat_id VARCHAR(64),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- OTP configuration: the CHECK (id = 1) guarantees this table never holds more than one row.
CREATE TABLE IF NOT EXISTS otp_config (
    id          SMALLINT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    code_length INT NOT NULL CHECK (code_length BETWEEN 4 AND 10),
    ttl_seconds INT NOT NULL CHECK (ttl_seconds > 0)
);

-- Seed the single configuration row with sensible defaults if it does not exist yet.
INSERT INTO otp_config (id, code_length, ttl_seconds)
VALUES (1, 6, 300)
ON CONFLICT (id) DO NOTHING;

-- OTP codes bound to a user and (optionally) an operation identifier.
CREATE TABLE IF NOT EXISTS otp_codes (
    id           BIGSERIAL PRIMARY KEY,
    user_id      BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    operation_id VARCHAR(255),
    code         VARCHAR(10)  NOT NULL,
    status       VARCHAR(20)  NOT NULL CHECK (status IN ('ACTIVE', 'EXPIRED', 'USED')),
    channel      VARCHAR(20)  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at   TIMESTAMPTZ  NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_otp_codes_user ON otp_codes (user_id);
CREATE INDEX IF NOT EXISTS idx_otp_codes_status ON otp_codes (status);
CREATE INDEX IF NOT EXISTS idx_otp_codes_operation ON otp_codes (operation_id);
