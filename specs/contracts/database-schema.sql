-- =============================================================================
-- ESQUEMA GLOBAL RELACIONAL DE BASE DE DATOS
-- Proyecto: Panel Telegram de Asesoría
-- PostgreSQL
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Convención: nombres de tablas en plural minúscula (snake_case).
-- Identificadores UUID; chat_id es el identificador externo único de Telegram.

CREATE TABLE IF NOT EXISTS business_connections (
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

CREATE TABLE IF NOT EXISTS clients (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    telegram_chat_id BIGINT NOT NULL,
    name VARCHAR(200) NOT NULL,
    channel VARCHAR(16) NOT NULL DEFAULT 'BOT',
    business_connection_id UUID,
    origin VARCHAR(64),
    contact_phone VARCHAR(32),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_clients_channel CHECK (channel IN ('BOT', 'BUSINESS')),
    CONSTRAINT ck_clients_origin
        CHECK (origin IS NULL OR origin ~ '^[A-Za-z0-9_-]{1,64}$'),
    CONSTRAINT ck_clients_business_connection CHECK (
        (channel = 'BOT' AND business_connection_id IS NULL)
        OR (channel = 'BUSINESS' AND business_connection_id IS NOT NULL)
    ),
    CONSTRAINT fk_clients_business_connection
        FOREIGN KEY (business_connection_id)
        REFERENCES business_connections (id)
        ON DELETE SET NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_clients_bot_chat
    ON clients (telegram_chat_id)
    WHERE channel = 'BOT';

CREATE UNIQUE INDEX IF NOT EXISTS uq_clients_business_chat
    ON clients (business_connection_id, telegram_chat_id)
    WHERE channel = 'BUSINESS';

CREATE TYPE message_sender AS ENUM ('CLIENT', 'ADVISOR');

CREATE TYPE message_delivery_status AS ENUM (
    'PENDING',
    'SENT',
    'DELIVERED',
    'FAILED',
    'READ'
);

CREATE TABLE IF NOT EXISTS messages (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    client_id UUID NOT NULL,
    sender message_sender NOT NULL,
    content TEXT NOT NULL,
    delivery_status message_delivery_status NOT NULL DEFAULT 'PENDING',

    -- Lectura desde el lado que recibe el mensaje.
    read_by_advisor BOOLEAN NOT NULL DEFAULT FALSE,
    read_by_client BOOLEAN NOT NULL DEFAULT FALSE,

    sent_at TIMESTAMP WITH TIME ZONE,
    delivered_at TIMESTAMP WITH TIME ZONE,
    read_at TIMESTAMP WITH TIME ZONE,
    telegram_message_id BIGINT,
    deleted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_messages_client
        FOREIGN KEY (client_id)
        REFERENCES clients (id)
        ON DELETE CASCADE,

    CONSTRAINT ck_messages_content_not_empty
        CHECK (BTRIM(content) <> ''),

    CONSTRAINT ck_messages_client_read_state
        CHECK (
            sender <> 'CLIENT'
            OR read_by_advisor IS NOT NULL
        ),

    CONSTRAINT ck_messages_client_read_at
        CHECK (
            read_at IS NULL
            OR delivery_status = 'READ'
        )
);

CREATE INDEX IF NOT EXISTS idx_messages_client_created
    ON messages (client_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_messages_delivery_status
    ON messages (delivery_status);

CREATE INDEX IF NOT EXISTS idx_messages_unread_by_advisor
    ON messages (client_id, created_at DESC)
    WHERE sender = 'CLIENT' AND read_by_advisor = FALSE;

CREATE INDEX IF NOT EXISTS idx_messages_unread_by_client
    ON messages (client_id, created_at DESC)
    WHERE sender = 'ADVISOR' AND read_by_client = FALSE;

CREATE INDEX IF NOT EXISTS idx_messages_telegram_id
    ON messages (client_id, telegram_message_id);

-- Medios: documentos, fotos y voz (SPEC-011).
CREATE TABLE IF NOT EXISTS media_files (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    message_id UUID NOT NULL,
    client_id UUID NOT NULL,
    telegram_file_id VARCHAR(255),
    file_unique_id VARCHAR(255),
    file_name VARCHAR(255) NOT NULL,
    mime_type VARCHAR(128) NOT NULL,
    size_bytes BIGINT NOT NULL,
    storage_path VARCHAR(512) NOT NULL,
    sha256 CHAR(64),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_media_files_message UNIQUE (message_id),
    CONSTRAINT uq_media_files_storage_path UNIQUE (storage_path),
    CONSTRAINT fk_media_message
        FOREIGN KEY (message_id) REFERENCES messages (id) ON DELETE CASCADE,
    CONSTRAINT fk_media_client
        FOREIGN KEY (client_id) REFERENCES clients (id) ON DELETE CASCADE,
    CONSTRAINT ck_media_size CHECK (size_bytes > 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_media_client_unique
    ON media_files (client_id, file_unique_id)
    WHERE file_unique_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_media_client_created
    ON media_files (client_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_media_sha256 ON media_files (sha256);

-- Persistencia de Telegram y reintentos (SPEC-006).
CREATE TABLE IF NOT EXISTS telegram_updates (
    update_id BIGINT PRIMARY KEY,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITH TIME ZONE,
    outcome VARCHAR(32)
);

CREATE TABLE IF NOT EXISTS message_retry_states (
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

CREATE INDEX IF NOT EXISTS idx_telegram_updates_received
    ON telegram_updates (received_at);

CREATE INDEX IF NOT EXISTS idx_message_retry_next_attempt
    ON message_retry_states (next_attempt_at)
    WHERE next_attempt_at IS NOT NULL;
