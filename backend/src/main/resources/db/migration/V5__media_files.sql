-- Medios: documentos, fotos y voz (SPEC-011).
-- Mantener sincronizado con specs/contracts/database-schema.sql.

CREATE TABLE media_files (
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

CREATE UNIQUE INDEX uq_media_client_unique
    ON media_files (client_id, file_unique_id)
    WHERE file_unique_id IS NOT NULL;

CREATE INDEX idx_media_client_created
    ON media_files (client_id, created_at DESC);

CREATE INDEX idx_media_sha256 ON media_files (sha256);
