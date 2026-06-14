-- OSS path auth domain separation note:
-- /file/** uses credential write token.
-- /internal/file/** uses Media internal token.
-- verifier/issuer/audience/claims/action semantics are isolated and cannot be mixed.

CREATE TABLE IF NOT EXISTS communities (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    slug VARCHAR(100) NOT NULL UNIQUE,
    description TEXT,
    cover_url VARCHAR(512),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT chk_communities_status CHECK (status IN ('ACTIVE', 'ARCHIVED', 'DELETED')),
    CONSTRAINT chk_communities_cover_url CHECK (cover_url IS NULL OR cover_url LIKE '/file/%')
);

CREATE TABLE IF NOT EXISTS community_members (
    id BIGSERIAL PRIMARY KEY,
    community_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_community_members_community_user UNIQUE (community_id, user_id),
    CONSTRAINT fk_community_members_community_id FOREIGN KEY (community_id) REFERENCES communities(id),
    CONSTRAINT chk_community_members_role CHECK (role IN ('OWNER', 'ADMIN', 'MODERATOR')),
    CONSTRAINT chk_community_members_status CHECK (status IN ('ACTIVE', 'REMOVED'))
);

CREATE TABLE IF NOT EXISTS tutorials (
    id BIGSERIAL PRIMARY KEY,
    community_id BIGINT NOT NULL,
    author_user_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    summary TEXT,
    cover_url VARCHAR(512),
    cover_updated_at TIMESTAMP WITH TIME ZONE,
    source_url VARCHAR(512),
    source_updated_at TIMESTAMP WITH TIME ZONE,
    public_source_url VARCHAR(512),
    public_source_updated_at TIMESTAMP WITH TIME ZONE,
    primary_video_id BIGINT,
    primary_video_updated_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    review_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    reviewed_by BIGINT,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    rejected_reason TEXT,
    published_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_tutorials_community_id FOREIGN KEY (community_id) REFERENCES communities(id),
    CONSTRAINT chk_tutorials_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED', 'DELETED')),
    CONSTRAINT chk_tutorials_review_status CHECK (review_status IN ('DRAFT', 'PENDING_REVIEW', 'APPROVED', 'REJECTED', 'WITHDRAWN')),
    CONSTRAINT chk_tutorials_cover_url CHECK (cover_url IS NULL OR cover_url LIKE '/file/%'),
    CONSTRAINT chk_tutorials_source_url CHECK (source_url IS NULL OR source_url LIKE '/file/%'),
    CONSTRAINT chk_tutorials_public_source_url CHECK (public_source_url IS NULL OR public_source_url LIKE '/file/%')
);

CREATE INDEX IF NOT EXISTS idx_tutorials_community_status_published_at ON tutorials(community_id, status, published_at);
CREATE INDEX IF NOT EXISTS idx_tutorials_author_created_at ON tutorials(author_user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_tutorials_review_status_updated_at ON tutorials(review_status, updated_at);

CREATE TABLE IF NOT EXISTS tutorial_review_records (
    id BIGSERIAL PRIMARY KEY,
    tutorial_id BIGINT NOT NULL,
    community_id BIGINT NOT NULL,
    actor_user_id BIGINT NOT NULL,
    action VARCHAR(20) NOT NULL,
    reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tutorial_review_records_tutorial_id FOREIGN KEY (tutorial_id) REFERENCES tutorials(id),
    CONSTRAINT fk_tutorial_review_records_community_id FOREIGN KEY (community_id) REFERENCES communities(id),
    CONSTRAINT chk_tutorial_review_records_action CHECK (action IN ('SUBMIT', 'APPROVE', 'REJECT', 'WITHDRAW'))
);

CREATE INDEX IF NOT EXISTS idx_tutorial_review_records_tutorial_created_at ON tutorial_review_records(tutorial_id, created_at);
CREATE INDEX IF NOT EXISTS idx_tutorial_review_records_community_created_at ON tutorial_review_records(community_id, created_at);
CREATE INDEX IF NOT EXISTS idx_tutorial_review_records_actor_created_at ON tutorial_review_records(actor_user_id, created_at);

CREATE TABLE IF NOT EXISTS videos (
    id BIGSERIAL PRIMARY KEY,
    tutorial_id BIGINT NOT NULL,
    title VARCHAR(255),
    role VARCHAR(20) NOT NULL,
    sort_order INTEGER NOT NULL,
    source_url VARCHAR(512),
    source_uploaded_at TIMESTAMP WITH TIME ZONE,
    playback_url VARCHAR(512),
    poster_url VARCHAR(512),
    playback_type VARCHAR(20) NOT NULL DEFAULT 'HLS',
    duration_ms BIGINT,
    width INTEGER,
    height INTEGER,
    media_submitted_at TIMESTAMP WITH TIME ZONE,
    media_completed_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL DEFAULT 'CREATED',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_videos_tutorial_id FOREIGN KEY (tutorial_id) REFERENCES tutorials(id),
    CONSTRAINT uk_videos_tutorial_sort_order UNIQUE (tutorial_id, sort_order),
    CONSTRAINT chk_videos_role CHECK (role IN ('PRIMARY', 'CHAPTER', 'SUPPLEMENT')),
    CONSTRAINT chk_videos_playback_type CHECK (playback_type IN ('HLS', 'MP4')),
    CONSTRAINT chk_videos_status CHECK (status IN ('CREATED', 'UPLOADED', 'PROCESSING', 'READY', 'FAILED', 'REPLACED', 'DELETED')),
    CONSTRAINT chk_videos_source_url CHECK (source_url IS NULL OR source_url LIKE '/file/%'),
    CONSTRAINT chk_videos_playback_url CHECK (playback_url IS NULL OR playback_url LIKE '/file/%'),
    CONSTRAINT chk_videos_poster_url CHECK (poster_url IS NULL OR poster_url LIKE '/file/%'),
    CONSTRAINT chk_videos_duration_ms CHECK (duration_ms IS NULL OR duration_ms >= 0)
);

CREATE INDEX IF NOT EXISTS idx_videos_tutorial_role_sort_order ON videos(tutorial_id, role, sort_order);
CREATE INDEX IF NOT EXISTS idx_videos_status_updated_at ON videos(status, updated_at);

CREATE TABLE IF NOT EXISTS video_tracks (
    id BIGSERIAL PRIMARY KEY,
    video_id BIGINT NOT NULL,
    language VARCHAR(32) NOT NULL,
    label VARCHAR(100),
    kind VARCHAR(20) NOT NULL,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    raw_url VARCHAR(512),
    raw_uploaded_at TIMESTAMP WITH TIME ZONE,
    vtt_url VARCHAR(512),
    vtt_updated_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL DEFAULT 'CREATED',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_video_tracks_video_id FOREIGN KEY (video_id) REFERENCES videos(id),
    CONSTRAINT uk_video_tracks_video_language_kind UNIQUE (video_id, language, kind),
    CONSTRAINT chk_video_tracks_kind CHECK (kind IN ('SUBTITLE', 'CAPTION')),
    CONSTRAINT chk_video_tracks_status CHECK (status IN ('CREATED', 'UPLOADED', 'PROCESSING', 'READY', 'FAILED', 'DELETED')),
    CONSTRAINT chk_video_tracks_raw_url CHECK (raw_url IS NULL OR raw_url LIKE '/file/%'),
    CONSTRAINT chk_video_tracks_vtt_url CHECK (vtt_url IS NULL OR vtt_url LIKE '/file/%')
);

CREATE TABLE IF NOT EXISTS resources (
    id BIGSERIAL PRIMARY KEY,
    url VARCHAR(512) NOT NULL UNIQUE,
    resource_type VARCHAR(40) NOT NULL,
    owner_type VARCHAR(20) NOT NULL,
    owner_id BIGINT NOT NULL,
    file_name VARCHAR(255),
    content_type VARCHAR(255),
    size_bytes BIGINT,
    sha256 VARCHAR(128),
    visibility VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'CREATED',
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT chk_resources_url CHECK (url LIKE '/file/%'),
    CONSTRAINT chk_resources_resource_type CHECK (resource_type IN ('IMAGE', 'VIDEO', 'HLS_PLAYLIST', 'TUTORIAL_SOURCE', 'SUBTITLE', 'ATTACHMENT', 'AVATAR')),
    CONSTRAINT chk_resources_owner_type CHECK (owner_type IN ('USER', 'COMMUNITY', 'TUTORIAL', 'VIDEO')),
    CONSTRAINT chk_resources_visibility CHECK (visibility IN ('PUBLIC', 'PRIVATE')),
    CONSTRAINT chk_resources_status CHECK (status IN ('CREATED', 'READY', 'FAILED', 'DELETED')),
    CONSTRAINT chk_resources_size_bytes CHECK (size_bytes IS NULL OR size_bytes >= 0)
);

CREATE INDEX IF NOT EXISTS idx_resources_owner ON resources(owner_type, owner_id);
CREATE INDEX IF NOT EXISTS idx_resources_type_status ON resources(resource_type, status);
CREATE INDEX IF NOT EXISTS idx_resources_created_by_created_at ON resources(created_by, created_at);

CREATE TABLE IF NOT EXISTS resource_upload_sessions (
    id VARCHAR(64) PRIMARY KEY,
    resource_id BIGINT,
    user_id BIGINT NOT NULL,
    resource_type VARCHAR(40) NOT NULL,
    owner_type VARCHAR(20) NOT NULL,
    owner_id BIGINT NOT NULL,
    purpose VARCHAR(40) NOT NULL,
    url VARCHAR(512) NOT NULL,
    file_name VARCHAR(255),
    content_type VARCHAR(255),
    size_bytes BIGINT,
    sha256 VARCHAR(128),
    status VARCHAR(20) NOT NULL DEFAULT 'CREATED',
    write_token_expires_at TIMESTAMP WITH TIME ZONE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE,
    canceled_at TIMESTAMP WITH TIME ZONE,
    failed_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resource_upload_sessions_resource_id FOREIGN KEY (resource_id) REFERENCES resources(id),
    CONSTRAINT chk_resource_upload_sessions_url CHECK (url LIKE '/file/%'),
    CONSTRAINT chk_resource_upload_sessions_size_bytes CHECK (size_bytes IS NULL OR size_bytes >= 0),
    CONSTRAINT chk_resource_upload_sessions_status CHECK (status IN ('CREATED', 'COMPLETED', 'EXPIRED', 'CANCELED', 'FAILED')),
    CONSTRAINT chk_resource_upload_sessions_purpose CHECK (purpose IN ('upload_cover', 'upload_avatar', 'upload_profile_background', 'upload_source_video', 'upload_tutorial_source', 'upload_subtitle')),
    CONSTRAINT chk_resource_upload_sessions_resource_type CHECK (resource_type IN ('IMAGE', 'VIDEO', 'TUTORIAL_SOURCE', 'SUBTITLE', 'AVATAR')),
    CONSTRAINT chk_resource_upload_sessions_owner_type CHECK (owner_type IN ('USER', 'COMMUNITY', 'TUTORIAL', 'VIDEO')),
    CONSTRAINT chk_resource_upload_sessions_combo CHECK (
        (resource_type = 'IMAGE' AND owner_type = 'TUTORIAL' AND purpose = 'upload_cover') OR
        (resource_type = 'IMAGE' AND owner_type = 'COMMUNITY' AND purpose = 'upload_cover') OR
        (resource_type = 'AVATAR' AND owner_type = 'USER' AND purpose = 'upload_avatar') OR
        (resource_type = 'IMAGE' AND owner_type = 'USER' AND purpose = 'upload_profile_background') OR
        (resource_type = 'VIDEO' AND owner_type = 'VIDEO' AND purpose = 'upload_source_video') OR
        (resource_type = 'TUTORIAL_SOURCE' AND owner_type = 'TUTORIAL' AND purpose = 'upload_tutorial_source') OR
        (resource_type = 'SUBTITLE' AND owner_type = 'VIDEO' AND purpose = 'upload_subtitle')
    )
);

CREATE INDEX IF NOT EXISTS idx_resource_upload_sessions_resource_id ON resource_upload_sessions(resource_id);
CREATE INDEX IF NOT EXISTS idx_resource_upload_sessions_url ON resource_upload_sessions(url);
CREATE INDEX IF NOT EXISTS idx_resource_upload_sessions_user_created_at ON resource_upload_sessions(user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_resource_upload_sessions_status_expires_at ON resource_upload_sessions(status, expires_at);

CREATE TABLE IF NOT EXISTS comments (
    id BIGSERIAL PRIMARY KEY,
    tutorial_id BIGINT NOT NULL,
    parent_id BIGINT,
    root_id BIGINT,
    author_user_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_comments_tutorial_id FOREIGN KEY (tutorial_id) REFERENCES tutorials(id),
    CONSTRAINT chk_comments_status CHECK (status IN ('NORMAL', 'DELETED', 'HIDDEN'))
);

CREATE TABLE IF NOT EXISTS media_pipelines (
    id BIGSERIAL PRIMARY KEY,
    pipeline_id VARCHAR(128) NOT NULL UNIQUE,
    tutorial_id BIGINT NOT NULL,
    video_id BIGINT NOT NULL,
    source_url VARCHAR(512) NOT NULL,
    output_prefix_url VARCHAR(512) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'CREATED',
    submitted_by BIGINT NOT NULL,
    submitted_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    error_message TEXT,
    review_record_id BIGINT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_media_pipelines_status CHECK (status IN ('CREATED', 'QUEUED', 'RUNNING', 'SUCCEEDED', 'FAILED', 'CANCELED')),
    CONSTRAINT chk_media_pipelines_source_url CHECK (source_url LIKE '/file/%'),
    CONSTRAINT chk_media_pipelines_output_prefix_url CHECK (output_prefix_url LIKE '/file/%' AND output_prefix_url LIKE '%/'),
    CONSTRAINT fk_media_pipelines_tutorial_id FOREIGN KEY (tutorial_id) REFERENCES tutorials(id),
    CONSTRAINT fk_media_pipelines_video_id FOREIGN KEY (video_id) REFERENCES videos(id),
    CONSTRAINT fk_media_pipelines_review_record_id FOREIGN KEY (review_record_id) REFERENCES tutorial_review_records(id)
);

CREATE INDEX IF NOT EXISTS idx_media_pipelines_video_created_at ON media_pipelines(video_id, created_at);
CREATE INDEX IF NOT EXISTS idx_media_pipelines_tutorial_created_at ON media_pipelines(tutorial_id, created_at);
CREATE INDEX IF NOT EXISTS idx_media_pipelines_status_updated_at ON media_pipelines(status, updated_at);
-- Note: partial unique index for active pipelines is PostgreSQL-only and is defined in
-- src/main/resources/sql/schema-content-postgresql.sql.
