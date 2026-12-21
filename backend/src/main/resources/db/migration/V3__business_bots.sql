-- Business Bots (SPEC-009).
-- Mantener sincronizado con specs/contracts/database-schema.sql.

CREATE TABLE business_connections (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    business_connection_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    username VARCHAR(255),
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    can_reply BOOLEAN NOT NULL DEFAULT FALSE,
    can_read_messages BOOLEAN NOT NULL DEFAULT FALSE,
    connected_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_business_connections_telegram_id
        UNIQUE (business_connection_id)
);

ALTER TABLE clients
    ADD COLUMN channel VARCHAR(16) NOT NULL DEFAULT 'BOT',
    ADD COLUMN business_connection_id UUID;

ALTER TABLE clients
    ADD CONSTRAINT fk_clients_business_connection
        FOREIGN KEY (business_connection_id)
        REFERENCES business_connections (id)
        ON DELETE SET NULL,
    ADD CONSTRAINT ck_clients_channel
        CHECK (channel IN ('BOT', 'BUSINESS')),
    ADD CONSTRAINT ck_clients_business_connection
        CHECK (
            (channel = 'BOT' AND business_connection_id IS NULL)
            OR (channel = 'BUSINESS' AND business_connection_id IS NOT NULL)
        );

ALTER TABLE clients
    DROP CONSTRAINT uq_clients_telegram_chat_id;

CREATE UNIQUE INDEX uq_clients_bot_chat
    ON clients (telegram_chat_id)
    WHERE channel = 'BOT';

CREATE UNIQUE INDEX uq_clients_business_chat
    ON clients (business_connection_id, telegram_chat_id)
    WHERE channel = 'BUSINESS';

ALTER TABLE messages
    ADD COLUMN telegram_message_id BIGINT,
    ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX idx_messages_telegram_id
    ON messages (client_id, telegram_message_id);
