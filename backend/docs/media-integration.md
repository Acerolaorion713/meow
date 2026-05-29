# Media Integration Contract

本文档记录 API 主服务对接独立 Media worker 的 Phase M0/M1/M2 契约。当前阶段只落地文档、配置、抽象 client、ByteArray frame codec、pipeline plan builder、stage DAG 和状态映射；真实 Protobuf RPC 留到 Phase M3。

## 1. Media 职责

Media 是独立 Go worker，负责处理 raw video / raw subtitle，并输出 HLS、poster、WebVTT 等媒体产物。

Media 不负责：

- 用户鉴权。
- 业务 API。
- content / record / identity DB 更新。
- Workspace 聚合。
- API 主服务的业务状态持久化。

Media 自己的 SQLite 状态库只用于 worker 内部 pipeline、stage、event 状态，不是 API 主服务业务库。

## 2. API 主服务职责

API 主服务负责业务编排和业务库登记：

- 调用 Media socket 提交 pipeline。
- 维护 `media_pipelines` 业务侧索引记录。
- 更新 `videos`、`video_tracks`、`resources`。
- 记录 raw video / raw subtitle / output resources。
- 轮询或同步 pipeline 状态。
- Media 成功后登记 HLS master、poster、VTT 等输出资源。
- 给 Workspace 提供可播放 URL。

API 主服务不在本阶段绑定 `VideoMapper`、`ResourceMapper`、`MediaPipelineMapper`，因为 schema 与 orchestration 由后续阶段并行落地。

## 3. 业务 URL 模型

业务数据库统一存站内 URL：

```text
/file/{bucket}/{key}
```

规则：

- 不存协议、域名、端口。
- 不在业务表拆成 bucket 与 key 字段。
- `videos` 存 `source_url`、`playback_url`、`poster_url`。
- `video_tracks` 存 `raw_url`、`vtt_url`。
- `media_pipelines` 存 `output_prefix_url`。
- 数据库中不得存 `/internal/file/**`。
- `/internal/file/**` 只用于 Media worker 内部访问 OSS。

## 4. URL 到 Media Object 解析

Media submit 前必须把业务 URL 解析为 Media RPC 所需的 `bucket` 和 `key/prefix`。Media RPC 中仍必须分离 `bucket` 和 `key/prefix`，不要把 bucket 写进 object key。

示例：

```text
/file/private/videos/501/raw/source.mp4
-> bucket = private
-> key = videos/501/raw/source.mp4
```

`output_prefix_url` 是前缀，不是普通文件：

```text
/file/public/videos/501/
-> bucket = public
-> prefix = videos/501/
```

本阶段新增的 `FileObjectUrl` 只接受 `/file/{bucket}/{key}`，拒绝 `/internal/file/**`、`http://`、`https://`、`file://` 等外部或内部服务 URL。

## 5. 路径契约

输入 raw video：

```text
videos.source_url = /file/private/videos/{videoId}/raw/source.{ext}
Media source_object.bucket = private
Media source_object.key = videos/{videoId}/raw/source.{ext}
```

输入 raw subtitle：

```text
video_tracks.raw_url = /file/private/videos/{videoId}/raw/subtitles/{lang}.{ext}
Media subtitle.bucket = private
Media subtitle.key = videos/{videoId}/raw/subtitles/{lang}.{ext}
```

输出 HLS master：

```text
videos.playback_url = /file/public/videos/{videoId}/hls/master.m3u8
Media output bucket = public
Media output key = videos/{videoId}/hls/master.m3u8
```

输出 HLS segment：

```text
/file/public/videos/{videoId}/hls/segment_000001.ts
```

HLS segment 不需要逐个登记为 resources，业务上登记 master.m3u8 即可。

输出 poster：

```text
videos.poster_url = /file/public/videos/{videoId}/poster/cover.jpg
Media output key = videos/{videoId}/poster/cover.jpg
```

输出 timeline frames：

```text
/file/public/videos/{videoId}/frames/frame_000001.jpg
```

P0 可以不登记每张 frame；如果后续需要 Timeline 预览，再扩展。

输出 WebVTT subtitle：

```text
video_tracks.vtt_url = /file/public/videos/{videoId}/subtitles/{lang}.vtt
Media output key = videos/{videoId}/subtitles/{lang}.vtt
```

Media output prefix：

```text
media_pipelines.output_prefix_url = /file/public/videos/{videoId}/
Media output_object.bucket = public
Media output_object.prefix = videos/{videoId}/
```

## 6. Source 与 Playback 不可混用

`videos.source_url` 是 Media 输入，例如：

```text
/file/private/videos/{videoId}/raw/source.mp4
```

`videos.playback_url` 才是 Workspace 播放地址，例如：

```text
/file/public/videos/{videoId}/hls/master.m3u8
```

Workspace 不得把 `source_url` 返回成 `playbackUrl`。

## 7. Raw Subtitle 与 VTT 不可混用

`video_tracks.raw_url` 是 Media 输入字幕，例如：

```text
/file/private/videos/{videoId}/raw/subtitles/zh.srt
```

`video_tracks.vtt_url` 才是 Workspace 字幕地址，例如：

```text
/file/public/videos/{videoId}/subtitles/zh.vtt
```

Workspace 只能返回 `vtt_url`，不得把 `raw_url` 当字幕播放地址。

## 8. Media 成功后的 resources 登记

Media 成功后必须登记输出 resources。

HLS master：

```text
resources.url = /file/public/videos/{videoId}/hls/master.m3u8
resource_type = HLS_PLAYLIST
owner_type = VIDEO
owner_id = videoId
status = READY
```

Poster：

```text
resources.url = /file/public/videos/{videoId}/poster/cover.jpg
resource_type = IMAGE
owner_type = VIDEO
owner_id = videoId
status = READY
```

VTT subtitle：

```text
resources.url = /file/public/videos/{videoId}/subtitles/{lang}.vtt
resource_type = SUBTITLE
owner_type = VIDEO
owner_id = videoId
status = READY
```

HLS segments 不需要逐个登记 resources，只登记 `master.m3u8`。

## 9. /file 与 /internal/file 分离

`/file/**` 用于普通业务访问和普通 credential writeToken。

`/internal/file/**` 用于 Media worker 内部访问 OSS，必须使用 Media internal token。

两者都可能使用：

```text
Authorization: Bearer <token>
```

但 verifier、issuer、audience、claims、action 不同，不能混用。

数据库只存 `/file/**`，不存 `/internal/file/**`。

## 10. UDS RPC 调用方式

Media 通过 Unix Domain Socket 提供 RPC：

- 默认 socket: `.runtime/sockets/media.sock`
- frame 格式: `4 bytes big-endian unsigned length + protobuf payload bytes`
- 最大 frame size: `4 MiB` (`4194304` bytes)
- 一次请求对应一次响应。

Phase M3 开始接入真实 protobuf 调用，包括 `submit_pipeline`、`get_pipeline_status`、`list_pipeline_events`、`cancel_pipeline` 的 protobuf 序列化与反序列化。

当前已完成 M3 第一部分：

- backend 直接引用 `media/proto/media_service.proto` 自动生成 Java protobuf 类。
- `MediaProtoCodec` 负责 backend DTO 与 protobuf message 互转。
- `ProtoMediaClient` 负责 protobuf request/response 编解码。
- `SocketMediaClient` 通过 `MediaFrameRpcClient` 发送和接收 protobuf bytes。
- 默认 `meow.media.enabled=false` 时仍使用 `NoopMediaClient`，应用启动不连接 `media.sock`。

真实 Linux Media worker 联调、socket contract test、业务编排和数据库落库仍留到后续阶段。

## 11. 状态映射

Media pipeline 状态到后端业务状态建议：

| Media status                | media_pipelines.status | videos.status | video_tracks.status |
| --------------------------- | ---------------------- | ------------- | ------------------- |
| `PIPELINE_STATUS_CREATED`   | `CREATED`              | `PROCESSING`  | `PROCESSING`        |
| `PIPELINE_STATUS_QUEUED`    | `QUEUED`               | `PROCESSING`  | `PROCESSING`        |
| `PIPELINE_STATUS_RUNNING`   | `RUNNING`              | `PROCESSING`  | `PROCESSING`        |
| `PIPELINE_STATUS_SUCCEEDED` | `SUCCEEDED`            | `READY`       | `READY`             |
| `PIPELINE_STATUS_FAILED`    | `FAILED`               | `FAILED`      | `FAILED`            |
| `PIPELINE_STATUS_CANCELING` | `RUNNING`              | `PROCESSING`  | `PROCESSING`        |
| `PIPELINE_STATUS_CANCELED`  | `CANCELED`             | `FAILED`      | `FAILED`            |

注意：

- `videos.status = READY` 只能表示 Media 输出已登记完成。
- raw video 上传完成只能让 `videos.status = UPLOADED`。
- `videos.source_url` 是 Media 输入，不是 Workspace 播放地址。
- `videos.playback_url` 才是 Workspace 播放地址。
- `video_tracks.raw_url` 是字幕输入。
- `video_tracks.vtt_url` 才是 Workspace 字幕地址。

## 12. Schema 依赖

本轮不修改 schema，只声明后续编排需要 schema 同学确认的字段。

`videos`:

- `id`
- `tutorial_id`
- `source_url`
- `playback_url`
- `poster_url`
- `duration_ms`
- `width`
- `height`
- `status`

`video_tracks`:

- `id`
- `video_id`
- `raw_url`
- `vtt_url`
- `kind`
- `label`
- `language`
- `source_format` 或能表达原始字幕格式的字段
- `status`

`resources`:

- `id`
- `url`
- `resource_type`
- `owner_type`
- `owner_id`
- `file_name`
- `content_type`
- `size_bytes`
- `sha256`
- `visibility`
- `status`

`resource_upload_sessions`:

- `id`
- `user_id`
- `resource_type`
- `owner_type`
- `owner_id`
- `purpose`
- `url`
- `status`
- `completed_at`
- `failed_reason`

`media_pipelines`:

- `id`
- `pipeline_id`
- `tutorial_id`
- `video_id`
- `source_url`
- `output_prefix_url`
- `status`
- `submitted_by`
- `submitted_at`
- `completed_at`
- `error_message`
- `review_record_id`

## 13. ResourceService 依赖

ResourceService complete raw video 后应该：

- `resources.status = READY`
- `videos.source_url = /file/private/videos/{videoId}/raw/source.{ext}`
- `videos.status = UPLOADED`
- 不要把 `videos.status` 设成 `READY`

ResourceService complete raw subtitle 后应该：

- `resources.status = READY`
- `video_tracks.status = UPLOADED`
- `video_tracks.raw_url = /file/private/videos/{videoId}/raw/subtitles/{lang}.{ext}`
- 不要把 `video_tracks.status` 设成 `READY`

## 14. Workspace 消费规则

Workspace 应该：

- `videos.status = READY` 时，使用 `videos.playback_url` 生成 `playbackUrl`。
- `videos.status != READY` 时，返回 `videos.status`，但 `playbackUrl = null`；P0 推荐返回 DTO，`playbackUrl = null`。
- tracks 只返回 `status = READY` 且 `vtt_url` 非空的字幕。
- 不要把 `videos.source_url` 当播放资源。
- 不要把 `video_tracks.raw_url` 当字幕资源。

## 15. 本地 Windows 不运行真实 Media

- Media 未来作为独立线程或进程运行。
- 真实 Media worker 仅 Linux 环境支持。
- Windows 本地不要求跑真实 Media。
- 本轮测试使用 pure unit test 和 fake client。
- Linux-only socket contract test 留到 M3。

## 16. 后续依赖清单

后续真实联调和业务编排还需要：

- 增加 Linux-only Unix socket contract test。
- 增加 fake media server 或真实 `media_service` 联调。
- 确认 `/internal/file/**` 不被普通 Authorization Bearer writeToken 改造破坏。
- 接入 schema/mapper 后实现 Media orchestration。

## 17. M3 canonical URL hardening

Current M3/M4 preparation supports only the canonical media output prefix:

```text
/file/public/videos/{videoId}/
```

Custom output buckets or prefixes are not supported in this layer. `MediaPipelinePlanBuilder`
rejects any `outputPrefixUrl` that is not exactly `/file/public/videos/{videoId}/`.

Canonical raw video input:

```text
videos.source_url = /file/private/videos/{videoId}/raw/source.{ext}
```

`source_url` must use the `private` bucket and must belong to the same `videoId` as the
pipeline being built. It must not point to another video's raw object.

Canonical raw subtitle input:

```text
video_tracks.raw_url = /file/private/videos/{videoId}/raw/subtitles/{language}.{format}
```

`raw_url` must use the `private` bucket and must match the pipeline `videoId`, subtitle
`language`, and subtitle `format`. Current M3 validation requires lowercase subtitle
formats such as `srt`, `vtt`, or `ass`.

`videos.status = READY` may only be set after Media outputs have been registered. Raw upload
completion should not mark the video ready for Workspace playback.

## DataGateway-backed orchestration

Media orchestration now uses DataGateway-backed ports for API service persistence:

- `MediaOrchestrationService` calls `MediaClient` for worker RPC and calls media ports backed by `DataGateway` for business DB reads/writes.
- `DataGateway` only performs database work. It must not call `MediaClient`, OSS, ResourceService, or import media orchestration DTOs.
- The DB-backed path can read and write `videos`, `video_tracks`, `media_pipelines`, and media output rows in `resources`.
- The `SUCCEEDED` path completes through `DataGateway.transaction.completeMediaPipeline` in one content transaction:
  resources upsert, `videos` READY, `video_tracks` READY, and `media_pipelines` SUCCEEDED.
- `completeMediaPipeline` is the final database commit point for Media `SUCCEEDED`. It validates:
  - `pipeline.videoId == command.videoId`.
  - `pipeline.sourceUrl == video.sourceUrl`.
  - `pipeline.outputPrefixUrl == /file/public/videos/{videoId}/`.
  - `playbackUrl`, `posterUrl`, every subtitle `vttUrl`, and every `outputResource.url` are under `pipeline.outputPrefixUrl`.
  - `outputResources` must include at least `playbackUrl`, `posterUrl`, and every subtitle `vttUrl`. Extra output resources are allowed.
  - `command.tracks = emptyList()` is valid.
  - Non-empty `command.tracks` must have unique languages, and every language must map to an existing `video_track` in `UPLOADED`, `PROCESSING`, or `READY`.
- If the URL prefix is wrong, a required output resource is missing, a subtitle language is missing, or a track cannot be marked READY,
  `completeMediaPipeline` returns `InvalidPipelineState` and does not commit `media_pipelines.status = SUCCEEDED`.
- `media_pipelines.submitted_by` is NOT NULL, so orchestration submit commands require non-null `submittedBy`. Retries should reuse the persisted `media_pipelines.submitted_by`.
- HLS master, poster, and VTT outputs are registered as `resources`; HLS segments are not registered one by one.
- Future ResourceService upload-complete handling must write `videos.source_url` and `videos.status = UPLOADED` for raw video,
  and `video_tracks.raw_url` plus `video_tracks.status = UPLOADED` for raw subtitles.
- Future Workspace consumption must use only `videos.playback_url`, `videos.poster_url`, and `video_tracks.vtt_url`.
  It must not expose `source_url` or `raw_url` as playback/subtitle output URLs.

## Active pipeline sync

The DataGateway query path exposes active Media pipelines for polling:

- `DataQuery.listActiveMediaPipelines(ListActiveMediaPipelinesQuery(limit = 50))`.
- Active statuses are `CREATED`, `QUEUED`, and `RUNNING`.
- Terminal statuses `SUCCEEDED`, `FAILED`, and `CANCELED` are excluded.
- Results are ordered by `updated_at ASC, id ASC`.
- The query is read-only and clamps `limit` into `1..200`.

## Scheduler/no-op policy

Media sync scheduling is intentionally opt-in:

```yaml
meow:
  media:
    enabled: false
    sync:
      enabled: false
      fixed-delay-ms: 30000
      batch-size: 50
```

Production sync must set both:

- `meow.media.enabled=true`, so `SocketMediaClient` is used instead of `NoopMediaClient`.
- `meow.media.sync.enabled=true`, so `MediaPipelineSyncJob` is registered.

The scheduler only syncs existing `media_pipelines` state:

- It queries `DataGateway.query.listActiveMediaPipelines`.
- It calls `MediaOrchestrationService.syncPipeline(pipelineId)` for each active pipeline.
- One pipeline failure is logged and does not stop the rest of the batch.
- It does not create pipelines.
- It does not call `submitForVideo`.
- It does not call `MediaClient` directly.
- It does not access mappers directly.
- It does not operate OSS, perform OSS HEAD, upload complete, or Workspace response work.

If `meow.media.sync.enabled=true` while `meow.media.enabled=false`, the job may reach
`NoopMediaClient` through orchestration and fail sync attempts. That is a configuration error,
not an implicit request to connect a real `media.sock`.

## Completion transaction safety

The completion transaction is the safety boundary for later real scheduler, retry, and manual
sync flows. Even if a caller passes a stale or mismatched Media result, the transaction refuses to
mark the pipeline `SUCCEEDED` unless all DB-side invariants match the persisted pipeline and video.

The canonical output prefix remains fixed:

```text
/file/public/videos/{videoId}/
```

Custom buckets or prefixes are still not supported.

## Remaining blockers

Still not complete in this phase:

- ResourceService upload-complete control plane.
- OSS HEAD validation.
- Review approve trigger.
- `/internal/file/**` integration.
- `/internal/file/**` Media internal token integration.
- Controller trigger.
- Workspace consumption.
- Real `media_service` end-to-end flow.

Future ResourceService upload-complete handling must write:

- `upload_source_video complete`: `videos.source_url` and `videos.status = UPLOADED`.
- `upload_subtitle complete`: `video_tracks.raw_url` and `video_tracks.status = UPLOADED`.

Future Workspace READY consumption must return only:

- `videos.playback_url`.
- `videos.poster_url`.
- `video_tracks.vtt_url`.

Workspace must not return `videos.source_url` or `video_tracks.raw_url` as playback/subtitle URLs.

## 18. Current Minimal External Media Closure

This section supersedes the older "remaining blockers" notes above for the current
`feat/backend-media` implementation. The current scope is intentionally a minimal upload-to-playback
business closure, not the full Resource, Workspace, Home, creator-center, or admin-console product surface.

Implemented external APIs:

- `POST /api/resources/upload-sessions`
- `GET /api/resources/upload-sessions/{uploadSessionId}`
- `POST /api/resources/upload-sessions/{uploadSessionId}/complete`
- `POST /api/resources/upload-sessions/{uploadSessionId}/cancel`
- `POST /api/tutorials/{tutorialId}/review/approve`
- `GET /api/tutorials/{tutorialId}/workspace`
- `GET /api/media/pipelines/{pipelineId}`
- `POST /api/media/pipelines/{pipelineId}/sync`
- `POST /api/media/pipelines/{pipelineId}/cancel`

The upload data plane remains OSS `/file/**`. The Resource API is control plane only and must not stream
object content.

### Source video upload session

`upload_source_video` accepts:

```json
{
  "resourceType": "VIDEO",
  "ownerType": "TUTORIAL",
  "ownerId": 101,
  "purpose": "upload_source_video",
  "fileName": "source.mp4",
  "contentType": "video/mp4",
  "sizeBytes": 12345678,
  "sha256": "..."
}
```

Rules:

- `ownerType = TUTORIAL`, `ownerId = tutorialId`.
- The tutorial must exist.
- The transaction finds `tutorials.primary_video_id`, finds an existing primary video, or creates a new
  `videos` row with `role = PRIMARY`, `sort_order = 0`, and `status = CREATED`.
- The tutorial is updated with `primary_video_id`.
- The stable upload URL is `/file/private/videos/{videoId}/raw/source.{ext}`.
- `resources.url` is unique and may be reused by later sessions.
- `resource_upload_sessions.id` is unique. `resource_id` and `url` are not unique and are safe for retry,
  expiration, and stable URL reuse.
- The response returns `uploadSessionId`, `resourceId`, `uploadUrl`, `writeToken`, `expiresAt`, and
  `writeTokenExpiresAt`. It does not return bucket/key.

### Subtitle upload session

`upload_subtitle` accepts:

```json
{
  "resourceType": "SUBTITLE",
  "ownerType": "VIDEO",
  "ownerId": 501,
  "purpose": "upload_subtitle",
  "fileName": "zh.srt",
  "contentType": "application/x-subrip",
  "sizeBytes": 12345,
  "sha256": "...",
  "metadata": {
    "language": "zh",
    "format": "srt",
    "label": "Chinese"
  }
}
```

Rules:

- `ownerType = VIDEO`, `ownerId = videoId`.
- The video must exist.
- `metadata.language` is required and must match `[a-zA-Z0-9_-]+`.
- The current minimal closure only creates or reuses `kind = SUBTITLE`.
- The upload URL is `/file/private/videos/{videoId}/raw/subtitles/{language}.{format}`.
- The matching `video_tracks` row remains `CREATED` until complete.

### Complete upload session

`complete` performs OSS HEAD through `StorageHeadClient` outside DataGateway. DataGateway receives only
the HEAD result and performs database writes in one content transaction.

`upload_source_video` complete writes:

- `resource_upload_sessions.status = COMPLETED`
- `resource_upload_sessions.completed_at = now`
- `resources.status = READY`
- `resources.size_bytes`, `resources.sha256`, `resources.content_type`
- `videos.source_url = session.url`
- `videos.status = UPLOADED`

It does not set `videos.status = READY` and does not write `playback_url`.

`upload_subtitle` complete writes:

- `resource_upload_sessions.status = COMPLETED`
- `resource_upload_sessions.completed_at = now`
- `resources.status = READY`
- `resources.size_bytes`, `resources.sha256`, `resources.content_type`
- `video_tracks.raw_url = session.url`
- `video_tracks.status = UPLOADED`

It does not set `video_tracks.status = READY` and does not write `vtt_url`.

Validation errors use explicit conflict-style codes:

- Missing session: `40400`
- Forbidden session access: `40300`
- Expired session: `40930`
- Non-`CREATED` session: `40931`
- Missing object or content type verification failure: `40932`
- Size mismatch: `40934`
- SHA-256 mismatch: `40935`
- Invalid purpose/type/owner combination: `40002`

### Review approve trigger

`POST /api/tutorials/{tutorialId}/review/approve` is the minimal business trigger for Media submit.

Rules:

- Requires `ADMIN` role in the current minimal implementation.
- The tutorial must exist and have a primary video.
- The primary video must be `UPLOADED`.
- The service writes a `tutorial_review_records` row with `action = APPROVE`.
- The service updates `tutorials.review_status = APPROVED`.
- Then it calls `MediaOrchestrationService.submitForVideo(primaryVideoId, reviewerId, reviewRecordId)`.
- If Media submit fails, the review approval transaction is not rolled back.
- Existing active pipeline conflicts are surfaced as conflict errors for API mapping.

### Workspace consumption

`GET /api/tutorials/{tutorialId}/workspace` is a minimal playback DTO, not the complete future Workspace DTO.

Rules:

- `READY` returns `playbackUrl = videos.playback_url`, `posterUrl = videos.poster_url`, and ready subtitle tracks.
- `CREATED`, `UPLOADED`, `PROCESSING`, and `FAILED` return null playback/poster URLs and no tracks.
- The response never includes `videos.source_url`.
- The response never includes `video_tracks.raw_url`.
- Tracks include only `kind = SUBTITLE`, `status = READY`, and nonblank `vtt_url`.
- Non-SUBTITLE tracks such as `CAPTION` are not exposed by this minimal Workspace response.

### Media management endpoints

The `/api/media/pipelines/**` endpoints are admin-only management/debug endpoints:

- `GET /api/media/pipelines/{pipelineId}` reads the DB snapshot through DataGateway.
- `POST /api/media/pipelines/{pipelineId}/sync` calls `MediaOrchestrationService.syncPipeline`.
- `POST /api/media/pipelines/{pipelineId}/cancel` calls `MediaOrchestrationService.cancelPipeline`.

They are not ordinary frontend playback APIs.

### State protection

The DataGateway transaction path now rejects a second active pipeline for the same video.

Active statuses:

- `CREATED`
- `QUEUED`
- `RUNNING`

Terminal statuses do not block a new pipeline:

- `SUCCEEDED`
- `FAILED`
- `CANCELED`

Subtitle handling is restricted to `kind = SUBTITLE`:

- submit only includes uploaded SUBTITLE tracks with nonblank `raw_url`.
- processing updates only SUBTITLE tracks.
- completion counts and marks ready only SUBTITLE tracks.
- failed track updates only SUBTITLE tracks.
- Workspace returns only ready SUBTITLE tracks with `vtt_url`.

### DataGateway boundary

The current implementation keeps the boundary:

- Controller -> Application Service -> DataGateway -> Mapper -> Database.
- DataGateway only performs database work.
- DataGateway does not call OSS, Media, JWT, HTTP, or external systems.
- ResourceService owns upload control plane and OSS HEAD.
- MediaOrchestrationService owns Media submit, sync, and cancel.
- Workspace service owns playback DTO aggregation.
- OSS owns `/file/**` data plane.

### Tests and real E2E

`MediaUploadToWorkspaceE2ETest` covers the API/service closure with MockMvc and `MockBean<MediaClient>`:

1. Create source video upload session.
2. Mock OSS HEAD object metadata.
3. Complete upload session.
4. Assert `videos.status = UPLOADED`.
5. Review approve.
6. Assert Media pipeline submission path.
7. Stub Media status as `SUCCEEDED`.
8. Sync pipeline.
9. Assert `videos.status = READY`, `playback_url`, `poster_url`, and output `resources`.
10. Read Workspace and assert playable URLs are returned without source/raw URLs.

Python `real-media` under `backend/scripts/media-e2e` is the Media functionality acceptance path. It requires Linux/WSL, a real Go `media_service`, a reachable `media.sock`, working `/internal/file/**` internal auth, OSS storage backend, and a tiny real video fixture. `fake-uds` is retained only as a UDS/protobuf diagnostic and is not a Media functionality acceptance substitute.

### Configuration

Default local and CI behavior remains:

```yaml
meow:
  media:
    enabled: false
    sync:
      enabled: false
```

Real Media validation must set:

```text
MEOW_MEDIA_ENABLED=true
MEOW_MEDIA_SYNC_ENABLED=true
```

The application now fails fast if `meow.media.sync.enabled=true` while `meow.media.enabled=false`.

Production code no longer provides `FakeMediaClient`, `meow.media.fake.enabled`, or `MEOW_MEDIA_FAKE_ENABLED`. Tests may still use `MockBean<MediaClient>` or test-only stubs; those are not production beans.

### Tutorial source URL policy

Tutorial markdown/source uploads use the Resource pipeline but are not Media runtime inputs. `upload_tutorial_source` writes the canonical source to:

```text
tutorials.source_url = /file/private/tutorials/{tutorialId}/source/{fileName}
```

`tutorials.public_source_url` is reserved for an optional published public copy and is not forced to match `source_url`. Workspace keeps the frontend contract that `Workspace.source.url` is directly fetchable: it returns `public_source_url` when present; otherwise, for `PUBLISHED` tutorials, it signs the private `source_url` with the same OSS private read signer used by Resource access-url. Frontend code should expect `Workspace.source.url` may contain `expires` and `sign` query parameters and should refresh it through Workspace or Resource access-url after expiry.

### Explicit non-goals in this closure

Not complete in this minimal round:

- Full Resource API: `GET /api/resources/{resourceId}`, access-url, delete.
- Full Workspace DTO: progress, comments, likes, saves, viewer state, markdown/source URLs.
- Home API.
- Comments, likes, saves, follows.
- Full creator center.
- Full admin console.
- Any protobuf wire contract changes.

## 19. Upload Closure Hardening

This hardening round keeps the same module boundary while tightening the minimal external media closure.

Resource upload session ownership:

- `upload_source_video` can only be created by the tutorial author or an `ADMIN`.
- `upload_subtitle` first resolves the video to its tutorial, then allows only that tutorial author or an `ADMIN`.
- DataGateway only returns upload tutorial/video snapshots; it does not inspect `SecurityContext`, call OSS, or perform HTTP/JWT work.
- Existing get/complete/cancel session access remains limited to the session owner or an `ADMIN`.

HTTP/API E2E coverage:

- `MediaUploadToWorkspaceApiE2ETest` exercises the external API path with MockMvc, JSON payloads, Spring Security filters, and HTTP status mapping.
- The covered path is `POST /api/resources/upload-sessions` -> complete -> `POST /api/tutorials/{tutorialId}/review/approve` -> `POST /api/media/pipelines/{pipelineId}/sync` -> `GET /api/tutorials/{tutorialId}/workspace`.
- The API E2E also asserts non-author source upload creation is forbidden and non-admin review/media management calls are forbidden.

Credential test boundary:

- ResourceService unit tests may mock `CredentialService`; those tests validate upload business state transitions, not RSA signing.
- `CredentialServiceTest` covers real RS256 credential issuing and the credential purpose allowlist.
- Python black-box Media E2E under `backend/scripts/media-e2e` covers the full ResourceService -> CredentialService -> `/file/**` PUT path. Existing OSS E2E continues to cover low-level write-token verification.

## Python Media E2E

`backend/scripts/media-e2e` is the standalone black-box Media E2E suite. It does not move or rename the existing OSS E2E under `backend/scripts/e2e`; OSS verifier and storage integrity coverage stays there.

Supported modes:

- `real-media`: Media functionality acceptance path. It uses a real backend process, real Go `media_service`, real `media.sock`, and real `/internal/file/**` media internal-token data plane.
- `fake-uds`: diagnostic path for backend `SocketMediaClient` and protobuf framing. It talks to a Python fake media server over Unix Domain Socket and does not count as Media functionality acceptance.

Media E2E authentication rules:

- user access tokens come from `POST /api/auth/login`;
- Resource writeTokens come from `POST /api/resources/upload-sessions`;
- Python does not hand-sign user JWTs or OSS writeTokens in the Media main path;
- `/file/**` PUT uses `Authorization: Bearer <writeToken>` returned by Resource API;
- `/internal/file/**` is exercised by real `media_service` in `real-media`, not by Python as a substitute.

Example commands:

```bash
backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py \
  --mode real-media \
  --platform linux \
  --start-db \
  --start-backend \
  --start-media \
  --media-socket "$(pwd)/backend/target/media-e2e/media.sock" \
  --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose

backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py \
  --mode fake-uds \
  --platform linux \
  --start-db \
  --start-backend \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

`--start-db` recreates e2e PostgreSQL databases and applies schemas; it does not start a PostgreSQL daemon because this repository currently has no docker compose file. The database must already be reachable by `psql`.

The suite validates create upload session -> real `/file/**` PUT -> complete -> review approve -> sync -> workspace READY. It also covers key negative checks: non-owner upload session creation, invalid `Authorization` on public workspace, non-admin approve, and non-admin sync.

Stable URL and transaction safety:

- Upload resources use an atomic upsert by `resources.url`, then read the row back. Stable URL retries create new upload sessions pointing at the same resource.
- Existing `READY` resources are not downgraded to `CREATED` by a new upload session.
- `resource_upload_sessions.url` is not unique; multiple sessions may reuse the same stable URL.
- `completeUploadSession` checks every critical DB update row count. If resource, session, video, or subtitle-track updates do not match, the content transaction rolls back and returns an invalid state/purpose result.
- `ResourceReader` no longer converts a null `videos.tutorial_id` to `0`; null tutorial ownership is treated as dirty data.

## 2026-05-24 WSL Media Validation

Clean test behavior:

- Windows clean test currently skips 3 tests.
- WSL/Linux clean test skips 2 tests because `SocketMediaClientContractTest` runs on Linux/UDS; the remaining expected skips are `SchemaConstraintsIntegrationTest` skipped 2.
- Final WSL/Linux result in this round: `./mvnw clean test` -> 237 tests, failures 0, errors 0, skipped 2.

`MediaDataGatewayQueryTest.activeMediaPipelineQueryShouldFilterSortAndClampLimit` was hardened to match production constraints:

- pipeline ids are unique per run instead of fixed strings such as `pipeline-failed`;
- the test no longer creates several active pipelines for the same video;
- each `CREATED`/`QUEUED`/`RUNNING`/terminal fixture uses a different video;
- assertions still verify active status filtering, terminal exclusion, `updated_at` ordering, and limit clamp behavior.

Python Media E2E WSL/Linux results:

```bash
python3 -m venv backend/target/media-e2e-venv
backend/target/media-e2e-venv/bin/python -m pip install -r backend/scripts/e2e/requirements.txt grpcio-tools
backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py --mode fake-uds --platform linux --start-db --start-backend --pg-user postgres --pg-password "$PGPASSWORD" --verbose
```

Result: PASS as UDS/protobuf diagnostic. The run generated protobuf with `grpcio-tools`, started the Python fake Unix Domain Socket server, created `backend/target/media-e2e/media.sock`, and exercised backend `SocketMediaClient` over the 4-byte big-endian protobuf frame protocol.

Media failure and conflict mapping:

- `MediaClientException` is mapped to HTTP 409 with API code `40937`, not 500.
- Review approve and media submit are intentionally not one database transaction. `APPROVED` is a persisted business fact; media submit failure is surfaced as `40937` and repaired later through retry/admin repair.
- Active pipeline creation keeps the application-level `countActiveByVideoId` precheck, while PostgreSQL `uk_media_pipelines_video_active` remains the final concurrent-write guard.
- DB duplicate conflicts from active video unique index become `ActivePipelineExists`; duplicate `pipeline_id` becomes `AlreadyExists`; both are business conflicts rather than server errors.
- `DataGatewayMediaPipelinePort.create` treats `AlreadyExists` as a conflict, not as idempotent success. A duplicate generated `pipeline_id` therefore becomes `40937` through approve-review conflict handling instead of silently continuing to media submit.

Resource upload session validation:

- DTO validation covers required string fields, positive `ownerId`, non-negative `sizeBytes`, max 255 filename/content-type length, and 64-hex `sha256`.
- `metadata` remains nullable so a source video minimal request can omit it.
- Service validation remains responsible for semantic checks such as purpose, owner authorization, subtitle language, and subtitle format.

## Real Media Auto Start

`backend/scripts/media-e2e/run_e2e.py` can now auto-start the Go media service for `real-media`:

```bash
backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py \
  --mode real-media \
  --platform linux \
  --start-db \
  --start-backend \
  --start-media \
  --media-socket "$(pwd)/backend/target/media-e2e/media.sock" \
  --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

New options:

- `--start-media`
- `--media-command`, default `go run ./cmd/media_service`
- `--media-home`, default `backend/target/media-e2e/media-home`
- `--media-state-path`, default `<media-home>/state/media.db`
- `--media-storage-backend`, default `oss`
- `--keep-media`, keep the auto-started `media_service` process plus its `media_home` and socket.
- `--keep-env`, keep backend/media processes, storage, socket, logs, and runtime directories.
- `--media-start-timeout-seconds`, default 60
- `--media-log-dir`

Preconditions:

- Linux/WSL.
- Go toolchain for default `go run ./cmd/media_service`.
- PostgreSQL reachable by `psql`.
- `tiny.mp4` fixture, or `ffmpeg` so the script can generate it.
- backend e2e credential key for Resource writeToken signing.
- separate Media internal-token key aligned between media signer and backend `/internal/file/**` verifier.
- backend URL reachable from `media_service`.
- `MEOW_MEDIA_STORAGE_BACKEND=oss` for true `/internal/file/**` validation.

Auto-start env alignment:

- backend media client: `MEOW_MEDIA_ENABLED=true`, `MEOW_MEDIA_SYNC_ENABLED=true`, `MEOW_MEDIA_SOCKET_PATH=<media.sock>`.
- media runtime: `MEOW_MEDIA_HOME`, `MEOW_MEDIA_SOCKET_PATH`, `MEOW_MEDIA_STATE_PATH`.
- media OSS backend: `MEOW_MEDIA_OSS_ENDPOINT=<backend-url>`, `MEOW_MEDIA_OSS_INTERNAL_BASE_URL=<backend-url>/internal/file`.
- media internal JWT: issuer `meow-media-e2e`, audience `meow-oss-internal`, kid `e2e-media-internal-key-1`, private key file from `backend/e2e/keys/media-internal-private.pem`.
- backend internal verifier: matching `backend/e2e/keys/media-internal-jwks.json`.

Pass criteria:

- socket exists and accepts a UDS connection;
- backend uses `SocketMediaClient`;
- `submit_pipeline` succeeds;
- media reads private raw source via `/internal/file/**`;
- media writes public HLS, poster, and VTT;
- sync makes DB READY;
- workspace returns playback/poster/vtt;
- public `/file/**` GET succeeds for all returned output URLs.

Failure diagnosis:

- missing Go toolchain;
- media service build/start failure;
- socket missing or not connectable;
- internal token issuer/audience/kid/JWKS/private-key mismatch;
- storage root or backend URL mismatch;
- invalid fixture video; the local generator now creates an 8-second 320x180 H.264/AAC MP4 so cover extraction and HLS generation are stable;
- pipeline FAILED;
- output URL missing or public GET failure.

2026-05-24 WSL real-media auto-start result:

```bash
env PATH=/usr/local/go/bin:/usr/bin:/bin:/usr/sbin:/sbin backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py --mode real-media --platform linux --start-db --start-backend --start-media --media-socket "$(pwd)/backend/target/media-e2e/media.sock" --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 --pg-user postgres --pg-password "$PGPASSWORD" --verbose
```

Result: PASS.

The run started a real backend and real Go `media_service`, created and connected `media.sock`, submitted the pipeline over `SocketMediaClient`, read private source/subtitle through `/internal/file/**`, wrote public HLS/poster/WebVTT outputs, synced DB video state to READY, returned workspace playback/poster/vtt URLs, and fetched playback, poster, and subtitle through public `/file/**` with HTTP 200.

The script now polls real-media sync until a terminal status so a legitimate in-progress `RUNNING` state is not treated as failure.
