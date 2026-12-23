-- UX conversacional (SPEC-010).
-- Mantener sincronizado con specs/contracts/database-schema.sql.

ALTER TABLE clients
    ADD COLUMN origin VARCHAR(64),
    ADD COLUMN contact_phone VARCHAR(32);

ALTER TABLE clients
    ADD CONSTRAINT ck_clients_origin
        CHECK (origin IS NULL OR origin ~ '^[A-Za-z0-9_-]{1,64}$');
