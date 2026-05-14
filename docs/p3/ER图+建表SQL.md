# Meow P3 数据库设计（v0.1）

> 本文档用于 P3 任务 3：数据库设计。设计目标是与 P2 的三库架构保持一致，同时兼容当前后端已经存在的 Auth 与 OSS 实现。

---

## 1. 设计范围与分库原则

### 1.1 数据库划分

本系统后端数据建议分为四个数据库，其中 OSS 数据库保持独立，不经过数据访问网关：

| 数据库 | 建议库名 | 职责 | 是否经过 DataAccessGateway |
|---|---|---|---|
| 身份与安全数据库 | `meow_identity` | 用户账号、认证凭据、会话、用户偏好 | 是 |
| 内容主数据库 | `meow_content` | 社区、教程、步骤、标签、资源业务记录、视频元数据、评论 | 是 |
| 用户记录数据库 | `meow_record` | 学习进度、收藏、点赞、历史、笔记、卡住标记 | 是 |
| OSS 存储数据库 | `meow_storage` | 对象元数据、分片任务、分片映射、清单映射 | 否 |

### 1.2 关键约束

1. **禁止跨库 join**。跨库查询由 DataAccessGateway 执行多步查询并在代码层聚合。
2. **跨库关系只保留逻辑外键**。例如 `tutorials.author_user_id` 指向 `meow_identity.users.id`，但不建立数据库级 FK。
3. **同库内部关系建立物理外键**。例如 `tutorial_steps.tutorial_id` 指向 `tutorials.id`。
4. **OSS 表不进入业务 ER 图主链路**。业务侧通过 `resources.oss_bucket + resources.oss_object_key` 指向 OSS 对象；前端只使用 `resource_id`。
5. **MVP 可以先单库实现，但文档按逻辑三库设计**。如果课程时间紧，可先把三组表建在同一个 PostgreSQL 实例/数据库中，但包结构、Mapper 和文档仍按 identity/content/record 三域隔离。

---

## 2. 核心 ER 图

### 2.1 总体逻辑 ER 图

```mermaid
erDiagram
    USERS ||--|| AUTH : has
    USERS ||--o{ SESSIONS : owns
    USERS ||--|| USER_PREFERENCES : configures

    USERS ||--o{ TUTORIALS : authors_logical_fk
    COMMUNITIES ||--o{ TUTORIALS : contains
    TUTORIALS ||--o{ TUTORIAL_STEPS : has
    TUTORIALS ||--o{ TUTORIAL_TAGS : tagged_by
    TAGS ||--o{ TUTORIAL_TAGS : used_by
    TUTORIAL_STEPS ||--o{ STEP_BLOCKS : contains
    RESOURCES ||--o{ RESOURCE_UPLOAD_SESSIONS : uploaded_by
    RESOURCES ||--o{ VIDEOS : source_of
    TUTORIALS ||--o{ VIDEOS : uses
    VIDEOS ||--o{ VIDEO_STEP_SEGMENTS : maps
    TUTORIAL_STEPS ||--o{ VIDEO_STEP_SEGMENTS : bound_to
    COMMENTS ||--o{ COMMENTS : replies

    USERS ||--o{ USER_TUTORIAL_PROGRESS : tracks_logical_fk
    USERS ||--o{ USER_STEP_PROGRESS : tracks_logical_fk
    USERS ||--o{ FAVORITES : owns_logical_fk
    USERS ||--o{ WATCH_HISTORY : owns_logical_fk
    USERS ||--o{ USER_NOTES : writes_logical_fk
    USERS ||--o{ STEP_STUCK_MARKS : marks_logical_fk
```

说明：Mermaid 图中跨库关系使用 `logical_fk` 标注；实际 SQL 不建立跨库外键。

---

## 3. 身份与安全数据库：`meow_identity`

### 3.1 ER 图

```mermaid
erDiagram
    USERS {
        bigint id PK
        varchar username UK
        varchar nickname
        varchar email UK
        varchar avatar_url
        varchar role
        varchar status
        int level
        text bio
        timestamp created_at
        timestamp updated_at
    }

    AUTH {
        bigint id PK
        bigint user_id FK,UK
        varchar password_hash
        timestamp password_updated_at
        timestamp last_login_at
        int login_fail_count
        timestamp locked_until
        timestamp created_at
        timestamp updated_at
    }

    SESSIONS {
        bigint id PK
        bigint user_id FK
        varchar refresh_token_hash UK
        uuid jti UK
        boolean revoked
        timestamp revoked_at
        timestamp expires_at
        timestamp last_used_at
        timestamp created_at
        timestamp updated_at
    }

    USER_PREFERENCES {
        bigint id PK
        bigint user_id FK,UK
        varchar default_view_mode
        boolean message_do_not_disturb
        timestamp created_at
        timestamp updated_at
    }

    USERS ||--|| AUTH : has
    USERS ||--o{ SESSIONS : owns
    USERS ||--|| USER_PREFERENCES : configures
```

### 3.2 建表 SQL

```sql
-- schema-identity.sql

CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) NOT NULL,
    nickname VARCHAR(50) NOT NULL,
    email VARCHAR(100) NOT NULL,
    avatar_url VARCHAR(512),
    role VARCHAR(32) NOT NULL DEFAULT 'USER',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    level INTEGER NOT NULL DEFAULT 1,
    bio TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'CREATOR', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'DISABLED', 'LOCKED', 'DELETED'))
);

CREATE INDEX IF NOT EXISTS idx_users_status ON users(status);
CREATE INDEX IF NOT EXISTS idx_users_created_at ON users(created_at);

CREATE TABLE IF NOT EXISTS auth (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    password_updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_login_at TIMESTAMP,
    login_fail_count INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_auth_user_id UNIQUE (user_id),
    CONSTRAINT fk_auth_user_id FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_auth_locked_until ON auth(locked_until);

CREATE TABLE IF NOT EXISTS sessions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    refresh_token_hash VARCHAR(64) NOT NULL,
    jti UUID NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    revoked_at TIMESTAMP,
    expires_at TIMESTAMP NOT NULL,
    last_used_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sessions_refresh_token_hash UNIQUE (refresh_token_hash),
    CONSTRAINT uk_sessions_jti UNIQUE (jti),
    CONSTRAINT fk_sessions_user_id FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_sessions_user_id ON sessions(user_id);
CREATE INDEX IF NOT EXISTS idx_sessions_expires_at ON sessions(expires_at);
CREATE INDEX IF NOT EXISTS idx_sessions_user_revoked ON sessions(user_id, revoked);

CREATE TABLE IF NOT EXISTS user_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    default_view_mode VARCHAR(32) NOT NULL DEFAULT 'FOLLOW',
    message_do_not_disturb BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_preferences_user_id UNIQUE (user_id),
    CONSTRAINT fk_user_preferences_user_id FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_user_preferences_view_mode CHECK (default_view_mode IN ('IMMERSIVE', 'FOLLOW', 'PRACTICE', 'CHECKLIST'))
);
```

### 3.3 隐私与安全说明

1. `password_hash` 只保存 BCrypt/Argon2 哈希，不保存明文密码。
2. `refresh_token_hash` 只保存刷新令牌 SHA-256 哈希，不保存明文 refresh token。
3. 邮箱属于个人信息，应限制日志输出；如后续保存手机号，建议单独建 `user_private_profiles` 表，并对手机号使用应用层加密或脱敏展示。
4. 账号注销不建议物理删除用户记录，应使用 `status = 'DELETED'` + 匿名化策略，避免破坏内容归属与审计链路。

---

## 4. 内容主数据库：`meow_content`

### 4.1 ER 图

```mermaid
erDiagram
    COMMUNITIES {
        bigint id PK
        varchar slug UK
        varchar name
        text description
        text rules
        bigint cover_resource_id FK "logical"
        varchar status
        int sort_order
        timestamp created_at
        timestamp updated_at
    }
    TUTORIALS {
        bigint id PK
        bigint author_user_id FK "logical"
        bigint community_id FK
        varchar title
        text summary
        bigint cover_resource_id FK "logical"
        varchar difficulty
        varchar status
        varchar visibility
        timestamp published_at
        timestamp created_at
        timestamp updated_at
    }
    TUTORIAL_STEPS {
        bigint id PK
        bigint tutorial_id FK
        int step_no
        varchar title
        text markdown_body
        int start_time_ms
        int end_time_ms
        varchar status
        timestamp created_at
        timestamp updated_at
    }
    STEP_BLOCKS {
        bigint id PK
        bigint step_id FK
        int block_order
        varchar block_type
        text content
        varchar language
        timestamp created_at
    }
    TAGS {
        bigint id PK
        varchar name UK
        varchar slug UK
    }
    TUTORIAL_TAGS {
        bigint tutorial_id FK
        bigint tag_id FK
    }
    RESOURCES {
        bigint id PK
        bigint owner_user_id FK "logical"
        varchar resource_type
        varchar oss_bucket
        varchar oss_object_key
        varchar original_filename
        varchar mime_type
        bigint size_bytes
        varchar sha256
        varchar status
        timestamp created_at
        timestamp updated_at
    }
    RESOURCE_UPLOAD_SESSIONS {
        bigint id PK
        uuid upload_session_id UK
        bigint resource_id FK
        bigint owner_user_id FK "logical"
        varchar status
        varchar upload_mode
        bigint expected_size
        bigint uploaded_size
        timestamp expires_at
        timestamp created_at
        timestamp updated_at
    }
    VIDEOS {
        bigint id PK
        bigint tutorial_id FK
        bigint source_resource_id FK
        bigint playback_resource_id FK
        bigint thumbnail_resource_id FK
        varchar status
        int duration_ms
        timestamp created_at
        timestamp updated_at
    }
    VIDEO_STEP_SEGMENTS {
        bigint id PK
        bigint video_id FK
        bigint step_id FK
        int start_time_ms
        int end_time_ms
    }
    COMMENTS {
        bigint id PK
        varchar target_type
        bigint target_id
        bigint author_user_id FK "logical"
        bigint parent_comment_id FK
        text content
        int video_time_ms
        varchar status
        timestamp created_at
        timestamp updated_at
    }
    COMMUNITIES ||--o{ TUTORIALS : contains
    TUTORIALS ||--o{ TUTORIAL_STEPS : has
    TUTORIAL_STEPS ||--o{ STEP_BLOCKS : contains
    TUTORIALS ||--o{ TUTORIAL_TAGS : uses
    TAGS ||--o{ TUTORIAL_TAGS : used_by
    TUTORIALS ||--o{ VIDEOS : has
    RESOURCES ||--o{ RESOURCE_UPLOAD_SESSIONS : uploaded_by
    RESOURCES ||--o{ VIDEOS : source_or_output
    VIDEOS ||--o{ VIDEO_STEP_SEGMENTS : maps
    TUTORIAL_STEPS ||--o{ VIDEO_STEP_SEGMENTS : mapped_by
    COMMENTS ||--o{ COMMENTS : replies
```

### 4.2 建表 SQL

```sql
-- schema-content.sql

CREATE TABLE IF NOT EXISTS communities (
    id BIGSERIAL PRIMARY KEY,
    slug VARCHAR(80) NOT NULL,
    name VARCHAR(80) NOT NULL,
    description TEXT,
    rules TEXT,
    cover_resource_id BIGINT,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_communities_slug UNIQUE (slug),
    CONSTRAINT ck_communities_status CHECK (status IN ('ACTIVE', 'HIDDEN', 'ARCHIVED'))
);

CREATE INDEX IF NOT EXISTS idx_communities_status_sort ON communities(status, sort_order);

CREATE TABLE IF NOT EXISTS tutorials (
    id BIGSERIAL PRIMARY KEY,
    author_user_id BIGINT NOT NULL, -- logical FK: meow_identity.users.id
    community_id BIGINT,
    title VARCHAR(120) NOT NULL,
    summary TEXT,
    cover_resource_id BIGINT, -- logical FK: resources.id; nullable until uploaded
    difficulty VARCHAR(32) NOT NULL DEFAULT 'BEGINNER',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    visibility VARCHAR(32) NOT NULL DEFAULT 'PUBLIC',
    published_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tutorials_community_id FOREIGN KEY (community_id) REFERENCES communities(id) ON DELETE SET NULL,
    CONSTRAINT ck_tutorials_difficulty CHECK (difficulty IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    CONSTRAINT ck_tutorials_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED', 'DELETED')),
    CONSTRAINT ck_tutorials_visibility CHECK (visibility IN ('PUBLIC', 'PRIVATE', 'UNLISTED'))
);

CREATE INDEX IF NOT EXISTS idx_tutorials_status_published_at ON tutorials(status, published_at DESC);
CREATE INDEX IF NOT EXISTS idx_tutorials_community_status ON tutorials(community_id, status, published_at DESC);
CREATE INDEX IF NOT EXISTS idx_tutorials_author_status ON tutorials(author_user_id, status, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_tutorials_title ON tutorials(title);

-- Optional PostgreSQL full-text index for title/summary search.
CREATE INDEX IF NOT EXISTS idx_tutorials_search_text ON tutorials
USING GIN (to_tsvector('simple', coalesce(title, '') || ' ' || coalesce(summary, '')));

CREATE TABLE IF NOT EXISTS tutorial_steps (
    id BIGSERIAL PRIMARY KEY,
    tutorial_id BIGINT NOT NULL,
    step_no INTEGER NOT NULL,
    title VARCHAR(120) NOT NULL,
    markdown_body TEXT,
    start_time_ms INTEGER,
    end_time_ms INTEGER,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tutorial_steps_tutorial_id FOREIGN KEY (tutorial_id) REFERENCES tutorials(id) ON DELETE CASCADE,
    CONSTRAINT uk_tutorial_steps_tutorial_step_no UNIQUE (tutorial_id, step_no),
    CONSTRAINT ck_tutorial_steps_status CHECK (status IN ('ACTIVE', 'HIDDEN', 'DELETED')),
    CONSTRAINT ck_tutorial_steps_time CHECK (start_time_ms IS NULL OR end_time_ms IS NULL OR start_time_ms <= end_time_ms)
);

CREATE INDEX IF NOT EXISTS idx_tutorial_steps_tutorial_id ON tutorial_steps(tutorial_id, step_no);
CREATE INDEX IF NOT EXISTS idx_tutorial_steps_title ON tutorial_steps(title);
CREATE INDEX IF NOT EXISTS idx_tutorial_steps_search_text ON tutorial_steps
USING GIN (to_tsvector('simple', coalesce(title, '') || ' ' || coalesce(markdown_body, '')));

-- P3/Future: for structured Markdown blocks and code-block search.
CREATE TABLE IF NOT EXISTS step_blocks (
    id BIGSERIAL PRIMARY KEY,
    step_id BIGINT NOT NULL,
    block_order INTEGER NOT NULL,
    block_type VARCHAR(32) NOT NULL,
    content TEXT NOT NULL,
    language VARCHAR(40),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_step_blocks_step_id FOREIGN KEY (step_id) REFERENCES tutorial_steps(id) ON DELETE CASCADE,
    CONSTRAINT uk_step_blocks_step_order UNIQUE (step_id, block_order),
    CONSTRAINT ck_step_blocks_type CHECK (block_type IN ('TEXT', 'CODE', 'IMAGE', 'COMMAND', 'LINK'))
);

CREATE INDEX IF NOT EXISTS idx_step_blocks_step_id ON step_blocks(step_id, block_order);
CREATE INDEX IF NOT EXISTS idx_step_blocks_type_language ON step_blocks(block_type, language);
CREATE INDEX IF NOT EXISTS idx_step_blocks_search_text ON step_blocks
USING GIN (to_tsvector('simple', coalesce(content, '')));

CREATE TABLE IF NOT EXISTS tags (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    slug VARCHAR(60) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_tags_name UNIQUE (name),
    CONSTRAINT uk_tags_slug UNIQUE (slug)
);

CREATE TABLE IF NOT EXISTS tutorial_tags (
    tutorial_id BIGINT NOT NULL,
    tag_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (tutorial_id, tag_id),
    CONSTRAINT fk_tutorial_tags_tutorial_id FOREIGN KEY (tutorial_id) REFERENCES tutorials(id) ON DELETE CASCADE,
    CONSTRAINT fk_tutorial_tags_tag_id FOREIGN KEY (tag_id) REFERENCES tags(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_tutorial_tags_tag_id ON tutorial_tags(tag_id);

CREATE TABLE IF NOT EXISTS resources (
    id BIGSERIAL PRIMARY KEY,
    owner_user_id BIGINT NOT NULL, -- logical FK: meow_identity.users.id
    resource_type VARCHAR(32) NOT NULL,
    oss_bucket VARCHAR(32),
    oss_object_key VARCHAR(512),
    original_filename VARCHAR(255),
    mime_type VARCHAR(100),
    size_bytes BIGINT,
    sha256 VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_UPLOAD',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_resources_type CHECK (resource_type IN ('AVATAR', 'COVER', 'MARKDOWN', 'IMAGE', 'VIDEO_SOURCE', 'VIDEO_PLAYBACK', 'HLS_SEGMENT', 'ATTACHMENT')),
    CONSTRAINT ck_resources_status CHECK (status IN ('PENDING_UPLOAD', 'UPLOADING', 'READY', 'PROCESSING', 'FAILED', 'DELETED'))
);

CREATE INDEX IF NOT EXISTS idx_resources_owner_status ON resources(owner_user_id, status, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_resources_oss_object ON resources(oss_bucket, oss_object_key);
CREATE INDEX IF NOT EXISTS idx_resources_sha256 ON resources(sha256);

CREATE TABLE IF NOT EXISTS resource_upload_sessions (
    id BIGSERIAL PRIMARY KEY,
    upload_session_id UUID NOT NULL,
    resource_id BIGINT NOT NULL,
    owner_user_id BIGINT NOT NULL, -- logical FK: meow_identity.users.id
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED',
    upload_mode VARCHAR(32) NOT NULL DEFAULT 'SINGLE',
    expected_size BIGINT,
    uploaded_size BIGINT NOT NULL DEFAULT 0,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resource_upload_sessions_upload_session_id UNIQUE (upload_session_id),
    CONSTRAINT fk_resource_upload_sessions_resource_id FOREIGN KEY (resource_id) REFERENCES resources(id) ON DELETE CASCADE,
    CONSTRAINT ck_resource_upload_sessions_status CHECK (status IN ('CREATED', 'UPLOADING', 'COMPLETING', 'READY', 'FAILED', 'EXPIRED', 'CANCELLED')),
    CONSTRAINT ck_resource_upload_sessions_mode CHECK (upload_mode IN ('SINGLE', 'MULTIPART'))
);

CREATE INDEX IF NOT EXISTS idx_resource_upload_sessions_owner ON resource_upload_sessions(owner_user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_resource_upload_sessions_expires ON resource_upload_sessions(expires_at);
CREATE INDEX IF NOT EXISTS idx_resource_upload_sessions_resource ON resource_upload_sessions(resource_id);

CREATE TABLE IF NOT EXISTS videos (
    id BIGSERIAL PRIMARY KEY,
    tutorial_id BIGINT,
    source_resource_id BIGINT NOT NULL,
    playback_resource_id BIGINT,
    thumbnail_resource_id BIGINT,
    status VARCHAR(32) NOT NULL DEFAULT 'UPLOADED',
    duration_ms INTEGER,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_videos_tutorial_id FOREIGN KEY (tutorial_id) REFERENCES tutorials(id) ON DELETE SET NULL,
    CONSTRAINT fk_videos_source_resource_id FOREIGN KEY (source_resource_id) REFERENCES resources(id) ON DELETE RESTRICT,
    CONSTRAINT fk_videos_playback_resource_id FOREIGN KEY (playback_resource_id) REFERENCES resources(id) ON DELETE SET NULL,
    CONSTRAINT fk_videos_thumbnail_resource_id FOREIGN KEY (thumbnail_resource_id) REFERENCES resources(id) ON DELETE SET NULL,
    CONSTRAINT ck_videos_status CHECK (status IN ('UPLOADED', 'PROCESSING', 'READY', 'FAILED', 'DELETED'))
);

CREATE INDEX IF NOT EXISTS idx_videos_tutorial_id ON videos(tutorial_id);
CREATE INDEX IF NOT EXISTS idx_videos_status ON videos(status, updated_at DESC);

CREATE TABLE IF NOT EXISTS video_step_segments (
    id BIGSERIAL PRIMARY KEY,
    video_id BIGINT NOT NULL,
    step_id BIGINT NOT NULL,
    start_time_ms INTEGER NOT NULL,
    end_time_ms INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_video_step_segments_video_id FOREIGN KEY (video_id) REFERENCES videos(id) ON DELETE CASCADE,
    CONSTRAINT fk_video_step_segments_step_id FOREIGN KEY (step_id) REFERENCES tutorial_steps(id) ON DELETE CASCADE,
    CONSTRAINT ck_video_step_segments_time CHECK (start_time_ms <= end_time_ms),
    CONSTRAINT uk_video_step_segments_video_step UNIQUE (video_id, step_id)
);

CREATE INDEX IF NOT EXISTS idx_video_step_segments_step_id ON video_step_segments(step_id);
CREATE INDEX IF NOT EXISTS idx_video_step_segments_video_time ON video_step_segments(video_id, start_time_ms, end_time_ms);

CREATE TABLE IF NOT EXISTS comments (
    id BIGSERIAL PRIMARY KEY,
    target_type VARCHAR(32) NOT NULL,
    target_id BIGINT NOT NULL,
    author_user_id BIGINT NOT NULL, -- logical FK: meow_identity.users.id
    parent_comment_id BIGINT,
    content TEXT NOT NULL,
    video_time_ms INTEGER,
    status VARCHAR(32) NOT NULL DEFAULT 'VISIBLE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_comments_parent_comment_id FOREIGN KEY (parent_comment_id) REFERENCES comments(id) ON DELETE CASCADE,
    CONSTRAINT ck_comments_target_type CHECK (target_type IN ('TUTORIAL', 'STEP', 'VIDEO')),
    CONSTRAINT ck_comments_status CHECK (status IN ('VISIBLE', 'HIDDEN', 'DELETED'))
);

CREATE INDEX IF NOT EXISTS idx_comments_target_created ON comments(target_type, target_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_comments_author_created ON comments(author_user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_comments_parent ON comments(parent_comment_id);
```

### 4.3 内容库设计说明

1. `resources` 是 API 主服务中的业务资源记录；OSS 的 `bucket/key` 是内部对象定位，不暴露为前端契约。
2. `tutorials.author_user_id`、`resources.owner_user_id`、`comments.author_user_id` 是跨库逻辑外键，指向身份库 `users.id`。
3. `comments` 使用 `target_type + target_id` 支持教程、步骤、视频评论。该设计简化了评论系统，但数据库无法对多态目标建立物理 FK，需要业务层校验。
4. `step_blocks` 是 P3 设计保留表，支撑代码块搜索、Checklist 模式和 Markdown 结构化编辑；MVP 可先只使用 `tutorial_steps.markdown_body`。

---

## 5. 用户记录数据库：`meow_record`

### 5.1 ER 图

```mermaid
erDiagram
    USER_TUTORIAL_PROGRESS {
        bigint id PK
        bigint user_id FK "logical"
        bigint tutorial_id FK "logical"
        bigint current_step_id FK "logical"
        int last_position_ms
        varchar status
        timestamp started_at
        timestamp completed_at
        timestamp updated_at
    }
    USER_STEP_PROGRESS {
        bigint id PK
        bigint user_id FK "logical"
        bigint tutorial_id FK "logical"
        bigint step_id FK "logical"
        varchar status
        int position_ms
        timestamp updated_at
    }
    FAVORITES {
        bigint id PK
        bigint user_id FK "logical"
        varchar target_type
        bigint target_id FK "logical"
        varchar folder_name
        timestamp created_at
    }
    LIKES {
        bigint id PK
        bigint user_id FK "logical"
        varchar target_type
        bigint target_id FK "logical"
        timestamp created_at
    }
    WATCH_HISTORY {
        bigint id PK
        bigint user_id FK "logical"
        bigint tutorial_id FK "logical"
        bigint step_id FK "logical"
        bigint resource_id FK "logical"
        int position_ms
        timestamp visited_at
    }
    USER_NOTES {
        bigint id PK
        bigint user_id FK "logical"
        bigint tutorial_id FK "logical"
        bigint step_id FK "logical"
        text content
        text tags
        timestamp created_at
        timestamp updated_at
    }
    STEP_STUCK_MARKS {
        bigint id PK
        bigint user_id FK "logical"
        bigint tutorial_id FK "logical"
        bigint step_id FK "logical"
        boolean public_visible
        text message
        timestamp resolved_at
        timestamp created_at
    }
```

### 5.2 建表 SQL

```sql
-- schema-record.sql

CREATE TABLE IF NOT EXISTS user_tutorial_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,       -- logical FK: meow_identity.users.id
    tutorial_id BIGINT NOT NULL,   -- logical FK: meow_content.tutorials.id
    current_step_id BIGINT,        -- logical FK: meow_content.tutorial_steps.id
    last_position_ms INTEGER,
    status VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS',
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_tutorial_progress_user_tutorial UNIQUE (user_id, tutorial_id),
    CONSTRAINT ck_user_tutorial_progress_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'ARCHIVED'))
);

CREATE INDEX IF NOT EXISTS idx_user_tutorial_progress_user_updated ON user_tutorial_progress(user_id, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_user_tutorial_progress_tutorial ON user_tutorial_progress(tutorial_id);
CREATE INDEX IF NOT EXISTS idx_user_tutorial_progress_status ON user_tutorial_progress(user_id, status, updated_at DESC);

CREATE TABLE IF NOT EXISTS user_step_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,      -- logical FK: meow_identity.users.id
    tutorial_id BIGINT NOT NULL,  -- logical FK: meow_content.tutorials.id
    step_id BIGINT NOT NULL,      -- logical FK: meow_content.tutorial_steps.id
    status VARCHAR(32) NOT NULL DEFAULT 'TODO',
    position_ms INTEGER,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_step_progress_user_step UNIQUE (user_id, step_id),
    CONSTRAINT ck_user_step_progress_status CHECK (status IN ('TODO', 'DONE', 'SKIPPED', 'STUCK'))
);

CREATE INDEX IF NOT EXISTS idx_user_step_progress_user_tutorial ON user_step_progress(user_id, tutorial_id);
CREATE INDEX IF NOT EXISTS idx_user_step_progress_step_status ON user_step_progress(step_id, status);

CREATE TABLE IF NOT EXISTS favorites (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL, -- logical FK: meow_identity.users.id
    target_type VARCHAR(32) NOT NULL,
    target_id BIGINT NOT NULL,
    folder_name VARCHAR(80),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_favorites_user_target UNIQUE (user_id, target_type, target_id),
    CONSTRAINT ck_favorites_target_type CHECK (target_type IN ('TUTORIAL', 'COMMUNITY'))
);

CREATE INDEX IF NOT EXISTS idx_favorites_user_created ON favorites(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_favorites_target ON favorites(target_type, target_id);

CREATE TABLE IF NOT EXISTS likes (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL, -- logical FK: meow_identity.users.id
    target_type VARCHAR(32) NOT NULL,
    target_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_likes_user_target UNIQUE (user_id, target_type, target_id),
    CONSTRAINT ck_likes_target_type CHECK (target_type IN ('TUTORIAL', 'COMMENT'))
);

CREATE INDEX IF NOT EXISTS idx_likes_target ON likes(target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_likes_user_created ON likes(user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS watch_history (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,      -- logical FK: meow_identity.users.id
    tutorial_id BIGINT NOT NULL,  -- logical FK: meow_content.tutorials.id
    step_id BIGINT,               -- logical FK: meow_content.tutorial_steps.id
    resource_id BIGINT,           -- logical FK: meow_content.resources.id
    position_ms INTEGER,
    visited_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_watch_history_user_visited ON watch_history(user_id, visited_at DESC);
CREATE INDEX IF NOT EXISTS idx_watch_history_tutorial ON watch_history(tutorial_id, visited_at DESC);

-- P3 design retained: private step notes and note aggregation.
CREATE TABLE IF NOT EXISTS user_notes (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,      -- logical FK: meow_identity.users.id
    tutorial_id BIGINT NOT NULL,  -- logical FK: meow_content.tutorials.id
    step_id BIGINT NOT NULL,      -- logical FK: meow_content.tutorial_steps.id
    content TEXT NOT NULL,
    tags TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_notes_user_step UNIQUE (user_id, step_id)
);

CREATE INDEX IF NOT EXISTS idx_user_notes_user_updated ON user_notes(user_id, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_user_notes_tutorial ON user_notes(user_id, tutorial_id, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_user_notes_search_text ON user_notes
USING GIN (to_tsvector('simple', coalesce(content, '') || ' ' || coalesce(tags, '')));

-- P3 design retained: supports community stuck-step aggregation.
CREATE TABLE IF NOT EXISTS step_stuck_marks (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,      -- logical FK: meow_identity.users.id
    tutorial_id BIGINT NOT NULL,  -- logical FK: meow_content.tutorials.id
    step_id BIGINT NOT NULL,      -- logical FK: meow_content.tutorial_steps.id
    public_visible BOOLEAN NOT NULL DEFAULT FALSE,
    message TEXT,
    resolved_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_step_stuck_marks_user_step UNIQUE (user_id, step_id)
);

CREATE INDEX IF NOT EXISTS idx_step_stuck_marks_step_public ON step_stuck_marks(step_id, public_visible, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_step_stuck_marks_tutorial_public ON step_stuck_marks(tutorial_id, public_visible, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_step_stuck_marks_user_created ON step_stuck_marks(user_id, created_at DESC);
```

### 5.3 记录库设计说明

1. `user_tutorial_progress` 用于“继续学习”和教程级进度。
2. `user_step_progress` 用于 Step 状态：已完成、跳过、卡住。
3. `favorites` 与 `likes` 使用 `target_type + target_id`，便于未来扩展到社区、评论等对象。
4. `watch_history` 是高频追加表，后续数据量可能较大，应考虑定期归档或只保留最近 N 条。
5. `user_notes` 和 `step_stuck_marks` 是 P3 设计保留；MVP-A 可不实现。

---

## 6. 索引设计说明

| 表 | 索引 | 目的 |
|---|---|---|
| `users` | `username` / `email` 唯一索引 | 注册去重、登录查询 |
| `sessions` | `refresh_token_hash` 唯一索引 | 刷新 Token 时快速定位会话 |
| `tutorials` | `(status, published_at DESC)` | 首页教程流按发布时间排序 |
| `tutorials` | `(community_id, status, published_at DESC)` | 社区教程列表筛选 |
| `tutorials` | `(author_user_id, status, updated_at DESC)` | 创作者“我的投稿” |
| `tutorial_steps` | `(tutorial_id, step_no)` | 教程详情和工作台按步骤顺序加载 |
| `resources` | `(owner_user_id, status, updated_at DESC)` | 用户资源列表与资源权限检查 |
| `resources` | `(oss_bucket, oss_object_key)` | API 主服务通过资源记录定位 OSS 对象 |
| `comments` | `(target_type, target_id, created_at DESC)` | 教程/步骤评论分页 |
| `user_tutorial_progress` | `(user_id, updated_at DESC)` | 继续学习面板 |
| `user_step_progress` | `(user_id, tutorial_id)` | 工作台加载用户所有 Step 状态 |
| `favorites` | `(user_id, target_type, target_id)` 唯一索引 | 幂等收藏/取消收藏 |
| `watch_history` | `(user_id, visited_at DESC)` | 历史记录页 |
| `step_stuck_marks` | `(tutorial_id, public_visible, created_at DESC)` | 社区 stuck steps 聚合 |

---

## 7. 典型聚合查询路径

### 7.1 `GET /api/tutorials/{tutorialId}/workspace`

数据来源：

1. `meow_content`: `tutorials`, `tutorial_steps`, `videos`, `video_step_segments`, `resources`。
2. `meow_record`: `user_tutorial_progress`, `user_step_progress`, `favorites`。
3. `meow_identity`: `users` 作者公开信息。

查询方式：

```text
1. Content DB 查询教程、步骤、视频、资源 ID。
2. Record DB 按 viewerId + tutorialId 查询进度、收藏、Step 状态。
3. Identity DB 按 author_user_id 查询作者公开资料。
4. API 主服务通过 DataAccessGateway 组装 WorkspaceAggregate DTO。
```

### 7.2 `GET /api/users/me/continue-learning`

数据来源：

1. `meow_record.user_tutorial_progress`：最近学习记录。
2. `meow_content.tutorials/tutorial_steps/resources`：教程标题、封面、当前 Step。
3. `meow_identity.users`：必要时补作者信息。

查询方式：

```text
1. Record DB 按 userId + updated_at DESC 取最近 N 条 progress。
2. Content DB 使用 tutorialId / stepId 批量查询教程与步骤摘要。
3. 代码层聚合，不跨库 join。
```

---

## 8. AI 辅助审查记录

### 8.1 是否满足第三范式？

总体满足第三范式：

1. 用户认证信息拆分为 `users`、`auth`、`sessions`，避免把密码哈希、登录失败次数和用户公开资料混在一起。
2. 教程与步骤是一对多，步骤内容独立；标签通过 `tutorial_tags` 处理多对多关系。
3. 资源业务记录 `resources` 与 OSS 对象元数据分离，避免教程表直接保存物理存储细节。
4. 用户记录表按行为拆分为 progress、favorites、likes、history、notes，避免“大而全”的 user_records 表。

需要人工接受的折中：

1. `comments.target_type + target_id` 是多态关联，数据库无法建立强 FK；原因是评论目标可为教程、步骤或视频。修正措施是在业务层校验目标存在，并通过索引保证查询效率。
2. 跨库逻辑外键不能用数据库约束保证一致性；原因是 P2 设计禁止跨库 join。修正措施是通过 DataAccessGateway、事务边界和补偿机制维护一致性。

### 8.2 索引设计是否合理？

索引基本围绕前端页面访问路径设计：

1. 首页、社区列表依赖 `tutorials(status, published_at)` 与 `tutorials(community_id, status, published_at)`。
2. 工作台依赖 `tutorial_steps(tutorial_id, step_no)` 和 `user_step_progress(user_id, tutorial_id)`。
3. 继续学习依赖 `user_tutorial_progress(user_id, updated_at)`。
4. 评论区依赖 `comments(target_type, target_id, created_at)`。
5. 收藏/点赞使用唯一索引保证幂等。

潜在问题：

1. GIN 全文索引对中文分词支持有限，后续如果要做高质量中文/代码搜索，可能需要引入专用搜索引擎或 PostgreSQL 中文分词扩展。
2. `watch_history` 是高频追加表，数据量增长后需要分页、归档或按时间分区。
3. `comments` 在热门教程下可能成为热点表，应使用游标分页而不是大 offset。

### 8.3 是否有潜在性能瓶颈？

1. **Workspace 聚合接口**：需要访问 content、record、identity 多个数据域。解决方案是 DataAccessGateway 批量查询、避免 N+1 查询、按 ID 批量聚合。
2. **资源流量走 API 主服务**：大文件下载/播放会占用 API 主服务连接和带宽。当前 P3 阶段接受统一入口；后续可使用 Nginx internal redirect、X-Accel-Redirect 或 API 内部流式转发优化。
3. **评论分页**：热门教程评论量大时，建议使用 `created_at + id` 游标分页，避免 `OFFSET` 扫描。
4. **历史记录写入**：观看页频繁上报会导致写入压力。MVP 阶段可只保存 progress，history 作为 P3 保留；后续可批量写入或降低上报频率。

---

## 9. 当前阶段推荐落地范围

### MVP-A 必做表

```text
identity:
- users
- auth
- sessions

content:
- communities
- tutorials
- tutorial_steps
- resources
- resource_upload_sessions
- comments

record:
- user_tutorial_progress
- user_step_progress
- favorites
```

### MVP-B 可做表

```text
identity:
- user_preferences

content:
- tags
- tutorial_tags
- videos
- video_step_segments

record:
- watch_history
- likes
```

### P3 设计保留表

```text
content:
- step_blocks

record:
- user_notes
- step_stuck_marks
```

---

## 10. 与当前代码的兼容说明

1. 当前 Auth 代码已经使用 `users`、`auth`、`sessions` 三张表名，因此 identity schema 保留这些名称，避免迁移成本过高。
2. 当前 OSS 已经有 `object_meta`、`multipart_upload`、`multipart_upload_part`、`object_part` 等表，这些表继续保留在 `meow_storage`，不合并进业务三库。
3. 当前 OSS 的 `bucket/key` 是基础设施内部定位；业务 API 只暴露 `resource_id`，由 `resources` 表保存到 OSS 对象的映射。
