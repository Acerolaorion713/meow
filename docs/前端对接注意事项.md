# P0 前端 API 差异评审

## 后端基线

当前后端底座已经足够支撑 P0 首页、播放、资源控制、互动和评论 API 闭环：

- `DataGateway` 已提供 query/transaction 入口，Controller 和 Application Service 不需要直接依赖 mapper。
- 内容库已有 `tutorials`、`videos`、`video_tracks`、`resources`、`resource_upload_sessions`、媒体 pipeline 字段，以及 tutorial source/cover 相关字段。
- 记录库已有 `likes`、`saves`、`user_follows`、`user_tutorial_progress` 和 `comments`。
- 身份库已有 `users.avatar_url`。
- 当前 P0 缺口不再是 Home/Workspace/Progress/Resource/Interaction/Comments 主链路，而是推荐排序、复杂权限模型、以及后续非 P0 业务 API。

## 当前前端调用

Home 当前调用：

- `GET /api/tutorials?sort=RECOMMENDED&page=1&size=20`
- `GET /api/tutorials?keyword=xxx&sort=RECOMMENDED&page=1&size=20`
- `GET /api/me/continue-learning`

Workspace/Canvas 当前调用：

- `GET /api/tutorials/{tutorialId}/workspace`
- `PATCH /api/tutorials/{tutorialId}/progress`
- `GET /api/tutorials/{tutorialId}/comments`
- `POST /api/tutorials/{tutorialId}/comments`
- `POST /api/tutorials/{tutorialId}/like`
- `DELETE /api/tutorials/{tutorialId}/like`
- `POST /api/tutorials/{tutorialId}/save`
- `DELETE /api/tutorials/{tutorialId}/save`
- `POST /api/users/{userId}/follow`
- `DELETE /api/users/{userId}/follow`

## 本分支范围

本分支实现 P0 主链路闭环：

- 支持教程源文件、教程封面、用户头像的 Resource 上传。
- 支持 `GET /api/resources/{resourceId}`、`POST /api/resources/{resourceId}/access-url`、`DELETE /api/resources/{resourceId}`。
- 返回播放画布所需的完整 Workspace DTO。
- 支持 `PATCH /api/tutorials/{tutorialId}/progress`。
- 支持 `GET /api/me/continue-learning`。
- 支持 `GET /api/tutorials` 首页 feed。
- 支持 approved primary video ready 后自动 publish。
- 支持 `POST/DELETE /api/tutorials/{tutorialId}/like`。
- 支持 `POST/DELETE /api/tutorials/{tutorialId}/save`。
- 支持 `POST/DELETE /api/users/{userId}/follow`。
- 支持 `GET/POST /api/tutorials/{tutorialId}/comments`。

Workspace/Home DTO 已接入真实聚合：

- `likeCount`、`saveCount`、`commentCount`、`followerCount` 来自 record/content 聚合。
- `liked`、`saved`、`followed` 来自当前登录用户状态；匿名时 viewerState 为 `null` 或 author follow 为 `false`。
- 后端命名保持 `saved`、`followed`、`saveCount`、`followerCount`，不引入 `favorited`、`subscribed`、`favoriteCount`、`subscriberCount`。

## 源文件 URL 策略

P0 当前采用 private canonical source 策略。

- `upload_tutorial_source` 上传到 `/file/private/tutorials/{tutorialId}/source/{fileName}`。
- `tutorials.source_url` 写入 private canonical source URL。
- `tutorials.public_source_url` 保留为发布态 public copy 字段；当前不强制写入，也不会和 `source_url` 强行同值。后续如果引入 object copy / publish artifact，可写入 `/file/public/tutorials/{tutorialId}/source/{fileName}`。
- `Workspace.source.url` 仍是浏览器可直接 fetch 的 URL，用于前端 `fetchText(workspace.source.url)`。
- Workspace 优先使用 `public_source_url`；否则对 `PUBLISHED` tutorial 的 private `source_url` 生成短期 signed read URL，形如 `/file/private/**?expires=...&sign=...`。
- Workspace 不会裸返回 unsigned `/file/private/**`。未发布教程不会通过 public workspace 派发 private source signed URL。
- 前端不能假设 `Workspace.source.url` 一定是 `/file/public/**`；只能假设它是可 fetch 的 URL。signed URL 可能过期，前端不应长期缓存，过期后应重新请求 Workspace 或 Resource access-url。
- Resource access-url 已实现：
  - public resource 返回原始 `/file/public/**` URL，`expiresAt=null`。
  - private resource 使用现有 OSS private read signature，返回 `/file/private/**?expires=...&sign=...`，可被 `/file/**` 读取鉴权验证。
  - private resource metadata/access-url 需要 owner 或 admin；无权限返回 `40300`，未登录返回 `40101`，invalid Authorization 由 JWT filter 返回 `40102/40103`。
- `DELETE /api/resources/{resourceId}` 当前只 soft delete resource metadata：
  - resources 记录标记为 `DELETED` 并写入 `deleted_at`。
  - 不物理删除 OSS object。
  - 不自动清空 `tutorials.cover_url`、`tutorials.source_url`、`users.avatar_url`、`videos.playback_url` 等业务表 URL 引用；删除后 resource lookup 会把已删除 metadata 视为不存在。

## 首页排序语义

P0 当前只接受以下 `sort`：

- `RECOMMENDED`
- `LATEST`
- `HOT`

本阶段三者都是合法参数，但排序行为都退化为 latest published order。真正的推荐排序和热度排序属于后续优化。非法 `sort` 返回 `40002`。

## 前端集成注意事项

- axios request interceptor 需要从 `localStorage["meow-auth"]` 读取 `accessToken`，并为 API 请求注入 `Authorization: Bearer <token>`。
- 不要把用户 JWT 附加到 `/file/**` OSS writeToken 请求上；这些请求使用 Resource 写凭证。
- 如果接口允许匿名访问，但请求携带 invalid `Authorization` header，后端必须返回 `401`，不能静默降级为匿名。
- `Workspace.source.url` 必须可由浏览器 fetch，可能是 `/file/public/**`，也可能是带 `expires/sign` 的 `/file/private/**`。
- Comments replies 始终返回数组；没有回复时返回 `[]`，不会省略或返回 `null`。
- 后端响应字段使用 `saved`、`followed`、`saveCount`、`followerCount`；前端适配器不应期望 `favorited` 或 `subscribed`。
- like/save/follow 写入按唯一约束做并发幂等：并发重复 insert 视为成功，重复 delete 也视为成功。

## 交付说明

本轮没有新的 blocker，但交审时需要主动说明两个设计取舍：

- `upload_tutorial_source` 已回归 private canonical source；`public_source_url` 仅作为可选 public copy 字段保留，Workspace 会在 published private source 场景生成短期 signed read URL。
- `RECOMMENDED` 和 `HOT` 当前只是合法参数，实际排序仍退化为 latest；它们是 P0 fallback，不作为推荐算法验收项。真正推荐算法和热度排序后续单独优化。

## 错误码对齐

当前阶段 API 错误码采用五位码：

- 格式为 `HTTP status * 100 + 两位业务码`。
- HTTP status 与 response body code 前三位应一致，例如 `40400 -> HTTP 404`、`40040 -> HTTP 400`、`40970 -> HTTP 409`。
- 目标不存在统一返回 `40400 NOT_FOUND`，不暴露 `TUTORIAL_NOT_FOUND`、`RESOURCE_NOT_FOUND`、`COMMENT_NOT_FOUND`、`USER_NOT_FOUND` 这类模块化 404。

本分支已落地：

- `ApiErrorCodes` 当前阶段错误码常量。
- `GlobalExceptionHandler` 对五位码的 HTTP status 映射。
- P0 Home / Workspace / Progress / Resource 新增代码优先使用 `ApiErrorCodes`，避免继续散落裸数字。
- Auth / Credential / OSS 主要外部出口已迁移到五位错误码。
- OSS multipart incomplete / size mismatch / hash mismatch 归入 HTTP 409，body code 分别为 `40910` / `40911` / `40912`。
- 405 统一返回 `40500`，404 统一返回 `40400`。

兼容策略：

- 旧 `ErrorCode` enum 暂时保留。
- 新代码不推荐继续使用旧 `ErrorCode` enum。
- `GlobalExceptionHandler` 仍保留旧 enum fallback，避免历史内部路径抛旧码时破坏 HTTP status。
- Community 等非本阶段范围的历史业务路径仍可能使用旧 enum，后续可单独做 backward-compatible migration。

OSS E2E 当前使用拆分 schema：

- `schema-identity.sql`
- `schema-content.sql`
- `schema-content-postgresql.sql`
- `schema-record.sql`
- `schema-storage.sql`

Interaction / Comments 当前使用：

- `40040 COMMENT_CONTENT_INVALID`
- `40041 COMMENT_PARENT_INVALID`
- `40060 SELF_OPERATION_NOT_ALLOWED`
- `40400 NOT_FOUND`
- `40300 FORBIDDEN`

## 测试策略

本分支优先使用 MockMvc 和 DataGateway/service 集成测试：

- Home feed 测试覆盖分页、keyword、匿名访问、invalid Authorization、DTO 字段完整性。
- Workspace 测试覆盖 DTO 聚合、public source 优先、private published source 返回 signed URL 且可 fetch，以及不泄漏 unsigned `/file/private/**`。
- Progress 和 Continue Learning 测试覆盖从进度写入到继续学习卡片的完整路径。
- Resource 测试保持现有 source video/subtitle 行为不破坏，并覆盖 source/cover/avatar 正向与权限负例。
- Resource 控制面测试覆盖 public metadata/access-url、private metadata/access-url 权限、soft delete 后 404。
- Interaction/Comments 测试覆盖 like/save/follow 幂等、comment/reply 创建、replies 数组、commentCount 与 viewerState 回流。
- Publish 测试覆盖 approved primary video ready 时发布，以及非 approved、非 primary、已 published 等不应发布或不应刷新 `published_at` 的场景。

Perf/stress 不进入默认 `./mvnw test`，需手动通过 profile 运行：

- `./mvnw test -Pperf-tests -Dtest=HomeFeedPerformanceTest`
- `./mvnw test -Pperf-tests -Dtest=WorkspacePerformanceTest`
- `./mvnw test -Pstress-tests -Dtest=TutorialProgressStressTest,ResourceStableUrlStressTest,InteractionStressTest,CommentsStressTest`

P0 Python 黑盒 E2E 位于 `backend/scripts/p0-e2e`，复用 OSS E2E 的 PostgreSQL schema/server helpers，覆盖真实 backend process + HTTP + PostgreSQL + `/file/**` 上传路径。该 E2E 直接 seed READY playback，不重复验收 real-media；Media runtime 仍由 `backend/scripts/media-e2e` 独立覆盖。
