-- Persistencia de Telegram y reintentos (SPEC-006).
-- Mantener sincronizado con specs/contracts/database-schema.sql.

CREATE TABLE telegram_updates (
    update_id BIGINT PRIMARY KEY,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITH TIME ZONE,
    outcome VARCHAR(32)
);

CREATE TABLE message_retry_states (
    message_id UUID PRIMARY KEY,
    cycle_attempt_count INTEGER NOT NULL DEFAULT 0,
    last_attempt_at TIMESTAMP WITH TIME ZONE,
    next_attempt_at TIMESTAMP WITH TIME ZONE,
    last_error_code VARCHAR(64),
    cycle_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_retry_state_message
        FOREIGN KEY (message_id)
        REFERENCES messages (id)
        ON DELETE CASCADE,

    CONSTRAINT ck_retry_attempt_count
        CHECK (cycle_attempt_count >= 0 AND cycle_attempt_count <= 5)
);

CREATE INDEX idx_telegram_updates_received
    ON telegram_updates (received_at);

CREATE INDEX idx_message_retry_next_attempt
    ON message_retry_states (next_attempt_at)
    WHERE next_attempt_at IS NOT NULL;
