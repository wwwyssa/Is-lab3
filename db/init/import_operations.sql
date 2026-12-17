BEGIN;
CREATE TABLE IF NOT EXISTS import_operation (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE RESTRICT,
    status VARCHAR(16) NOT NULL,
    created_count INTEGER,
    CONSTRAINT ck_import_operation_result CHECK (
        (status = 'SUCCESS' AND created_count IS NOT NULL AND created_count > 0)
        OR (status = 'FAILED' AND created_count IS NULL)
    )
);
CREATE INDEX IF NOT EXISTS idx_import_operation_user_id ON import_operation (user_id, id DESC);

-- Upgrade existing databases as well as fresh installations.
ALTER TABLE import_operation ADD COLUMN IF NOT EXISTS failed_count INTEGER NOT NULL DEFAULT 0;
ALTER TABLE import_operation DROP CONSTRAINT IF EXISTS ck_import_operation_result;
ALTER TABLE import_operation ADD CONSTRAINT ck_import_operation_result CHECK (
    failed_count >= 0 AND (
        (status = 'SUCCESS' AND created_count IS NOT NULL AND created_count > 0 AND failed_count = 0)
        OR (status = 'PARTIAL' AND created_count IS NOT NULL AND created_count > 0 AND failed_count > 0)
        OR (status = 'FAILED' AND (created_count IS NULL OR created_count = 0))
    )
);
COMMIT;
