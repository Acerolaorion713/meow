CREATE TABLE IF NOT EXISTS likes (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tutorial_id BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_likes_user_tutorial UNIQUE (user_id, tutorial_id)
);

CREATE INDEX IF NOT EXISTS idx_likes_tutorial_id ON likes(tutorial_id);
CREATE INDEX IF NOT EXISTS idx_likes_user_created_at ON likes(user_id, created_at);

CREATE TABLE IF NOT EXISTS saves (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tutorial_id BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_saves_user_tutorial UNIQUE (user_id, tutorial_id)
);

CREATE INDEX IF NOT EXISTS idx_saves_tutorial_id ON saves(tutorial_id);
CREATE INDEX IF NOT EXISTS idx_saves_user_created_at ON saves(user_id, created_at);

CREATE TABLE IF NOT EXISTS user_follows (
    id BIGSERIAL PRIMARY KEY,
    follower_user_id BIGINT NOT NULL,
    target_user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_follows_follower_target UNIQUE (follower_user_id, target_user_id),
    CONSTRAINT chk_user_follows_not_self CHECK (follower_user_id <> target_user_id)
);

CREATE INDEX IF NOT EXISTS idx_user_follows_target_user_id ON user_follows(target_user_id);
CREATE INDEX IF NOT EXISTS idx_user_follows_follower_created_at ON user_follows(follower_user_id, created_at);

CREATE TABLE IF NOT EXISTS community_follows (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    community_id BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_community_follows_user_community UNIQUE (user_id, community_id)
);

CREATE INDEX IF NOT EXISTS idx_community_follows_community_id ON community_follows(community_id);
CREATE INDEX IF NOT EXISTS idx_community_follows_user_created_at ON community_follows(user_id, created_at);

CREATE TABLE IF NOT EXISTS user_tutorial_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tutorial_id BIGINT NOT NULL,
    last_position_ms BIGINT NOT NULL DEFAULT 0,
    progress_percent DOUBLE PRECISION NOT NULL DEFAULT 0,
    current_step_index INTEGER,
    first_viewed_at TIMESTAMP WITH TIME ZONE,
    last_viewed_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_tutorial_progress_user_tutorial UNIQUE (user_id, tutorial_id),
    CONSTRAINT chk_user_tutorial_progress_last_position_ms CHECK (last_position_ms >= 0),
    CONSTRAINT chk_user_tutorial_progress_progress_percent CHECK (progress_percent >= 0 AND progress_percent <= 1),
    CONSTRAINT chk_user_tutorial_progress_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED'))
);

CREATE INDEX IF NOT EXISTS idx_user_tutorial_progress_user_last_viewed_at ON user_tutorial_progress(user_id, last_viewed_at);
CREATE INDEX IF NOT EXISTS idx_user_tutorial_progress_tutorial_id ON user_tutorial_progress(tutorial_id);

CREATE TABLE IF NOT EXISTS watch_history (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tutorial_id BIGINT NOT NULL,
    position_ms BIGINT NOT NULL DEFAULT 0,
    current_step_index INTEGER,
    visited_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_watch_history_user_tutorial UNIQUE (user_id, tutorial_id),
    CONSTRAINT chk_watch_history_position_ms CHECK (position_ms >= 0)
);

CREATE INDEX IF NOT EXISTS idx_watch_history_user_visited_at ON watch_history(user_id, visited_at DESC);
CREATE INDEX IF NOT EXISTS idx_watch_history_tutorial_id ON watch_history(tutorial_id);

CREATE TABLE IF NOT EXISTS user_notes (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tutorial_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    content_type VARCHAR(20) NOT NULL DEFAULT 'MARKDOWN',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_notes_user_tutorial UNIQUE (user_id, tutorial_id),
    CONSTRAINT chk_user_notes_content_type CHECK (content_type IN ('MARKDOWN', 'HTML', 'TEXT'))
);

CREATE INDEX IF NOT EXISTS idx_user_notes_user_updated_at ON user_notes(user_id, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_user_notes_tutorial_id ON user_notes(tutorial_id);
