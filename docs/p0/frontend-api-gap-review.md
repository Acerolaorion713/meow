# P0 前端 API 差异评审

## 当前后端基线

当前 `main` 分支的后端已具备 P0 首页和播放 API 纵向切片的足够基础：

- `DataGateway` 暴露了查询和事务入口，使控制器和应用服务无需关注 mapper/数据库细节。
- 内容模型包括 `tutorials`、`videos`、`video_tracks`、`resources`、`resource_upload_sessions`、`comments` 以及教程媒体发布字段。
- 记录模型包括 `likes`、`saves`、`user_follows` 和 `user_tutorial_progress`。
- 身份模型包括 `users.avatar_url`。
- 缺失的部分不是表设计，而是跨 Resource、Workspace、Progress、继续学习、首页推荐流以及媒体就绪时发布的 P0 业务 API 实现。

## 当前前端调用

首页目前期望：

- `GET /api/tutorials?sort=RECOMMENDED&page=1&size=20`
- `GET /api/tutorials?keyword=xxx&sort=RECOMMENDED&page=1&size=20`
- `GET /api/me/continue-learning`

工作区/画布目前期望：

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

本分支实现首个 P0 闭环：

- 支持教程源文件、教程封面和用户头像的资源上传。
- 用于画布播放的完整 Workspace DTO。
- 播放进度 API。
- 继续学习 API。
- 首页推荐流 API。
- 媒体就绪时发布。

以下变更类 API 属于 P0 后续工作：

- `POST/DELETE /api/tutorials/{tutorialId}/like`
- `POST/DELETE /api/tutorials/{tutorialId}/save`
- `POST/DELETE /api/users/{userId}/follow`
- `GET/POST /api/tutorials/{tutorialId}/comments`

在以上变更类 API 落地之前，Workspace/Home DTO 可返回默认值或聚合状态：

- `likeCount`、`saveCount`、`commentCount` 和 `followerCount` 在可用时使用真实聚合，否则返回 `0`。
- `liked`、`saved` 和 `followed` 在可用时使用真实记录；匿名或缺失记录根据 DTO 不同返回 `false` 或 `null`。
- 后端命名保持 `saved`、`followed`、`saveCount` 和 `followerCount`，不得引入 `favorited`、`subscribed`、`favoriteCount` 或 `subscriberCount`。

## 前端集成注意事项

- axios 请求拦截器必须从 `localStorage["meow-auth"]` 读取 `accessToken`，并为 API 请求注入 `Authorization: Bearer <token>`。
- 不要将用户 JWT 附加到 `/file/**` 的 OSS 写入令牌请求中。这些请求使用资源写入令牌。
- 如果端点允许匿名访问，但请求携带了无效的 `Authorization` 头，后端必须返回 `401`，不得静默降级为匿名访问。
- `Workspace.source.url` 必须可由浏览器直接获取，不能是一个没有读取令牌或签名 URL 的裸 `/file/private/**` 私有路径。
- 评论回复在实现评论之后必须始终为 `[]`，不得省略或为 `null`。
- 后端响应字段为 `saved`、`followed`、`saveCount` 和 `followerCount`；前端适配器不应期望 `favorited` 或 `subscribed`。

## 源文件 URL 策略

P0 采用 `public_source_url` 策略：

- `tutorials.source_url` 保留上传的规范源文件 URL。
- `tutorials.public_source_url` 是 Workspace 返回的、浏览器可直接获取的 URL。
- 在 P0 中，通过 `upload_tutorial_source` 上传的教程 DSL/markdown 源文件存储在公共的 `/file/public/tutorials/{tutorialId}/source/...` URL 下，以便前端直接获取。
- 私有源文件的读取令牌或签名访问 URL 策略可在之后利用现有的存储读取签名基础进行添加。

这意味着 P0 不需要 `POST /api/resources/{resourceId}/access-url` 来获取 Workspace 源文件。如果后续添加 access-url，它必须返回一个实际可获取的 URL，而不仅仅是一个占位字符串。

## 测试策略

本分支应优先采用 MockMvc 和 DataGateway/service 集成测试：

- 首页推荐流分页和过滤应填充足够的教程以验证分页元数据。
- Workspace 测试应验证 DTO 聚合以及 `source.url` 可被获取。
- 进度和继续学习测试应验证从进度写入到首页继续学习卡片的完整用户旅程。
- Resource 测试应在保持现有源视频/字幕行为通过的同时，增加源文件/封面/头像的覆盖。

重型真实媒体 E2E 测试在本分支中仍保持手动测试。媒体运行时路径已被 backend-media 工作覆盖，本分支主要添加业务聚合 API。如有需要，可在 WSL 中通过 `backend/scripts/media-e2e --mode real-media` 手动运行真实媒体测试。
