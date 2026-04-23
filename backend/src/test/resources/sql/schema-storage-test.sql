CREATE TABLE IF NOT EXISTS object_meta (
    id BIGSERIAL PRIMARY KEY,
    bucket_name VARCHAR(32) NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    physical_path VARCHAR(512) NOT NULL,
    file_hash VARCHAR(64) NOT NULL,
    mime_type VARCHAR(64),
    size BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_object_meta_bucket_key UNIQUE (bucket_name, object_key)
);

CREATE INDEX IF NOT EXISTS idx_object_meta_created_at ON object_meta(created_at);
CREATE INDEX IF NOT EXISTS idx_object_meta_bucket_key ON object_meta(bucket_name, object_key);

CREATE TABLE IF NOT EXISTS multipart_upload (
    id BIGSERIAL PRIMARY KEY,
    upload_id VARCHAR(64) NOT NULL UNIQUE,
    bucket_name VARCHAR(32) NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    content_type VARCHAR(100),
    file_hash VARCHAR(64),
    total_parts INTEGER NOT NULL DEFAULT 0,
    uploaded_parts INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_multipart_upload_upload_id ON multipart_upload(upload_id);
