-- PostgreSQL-only DDL. H2 does not support equivalent partial unique index semantics.
-- Enforces: one active pipeline (CREATED/QUEUED/RUNNING) per video.
CREATE UNIQUE INDEX IF NOT EXISTS uk_media_pipelines_video_active
    ON media_pipelines(video_id)
    WHERE status IN ('CREATED', 'QUEUED', 'RUNNING');
