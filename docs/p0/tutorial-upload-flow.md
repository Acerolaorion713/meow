# 教程上传与创作中心 Authoring API

本文档描述后端新增的教程创作与上传流程。Tutorial 是业务聚合对象；Resource 只保存文件元数据与上传会话。source、cover、video、subtitle 都通过 Resource API 上传，Authoring API 只负责教程草稿、编辑态详情和审核状态流转。

## API 列表

- `POST /api/tutorials`：创建教程草稿，同时创建 `PRIMARY` video。
- `PATCH /api/tutorials/{tutorialId}`：修改草稿基础信息。
- `GET /api/me/tutorials`：查询当前用户教程，支持 `status`、`reviewStatus`、`keyword`、`page`、`size`、`sort=UPDATED_DESC/CREATED_DESC`。
- `GET /api/me/tutorials/{tutorialId}`：查询当前用户编辑态详情，ADMIN 可看。
- `POST /api/tutorials/{tutorialId}/submit-review`：提交审核。
- `POST /api/tutorials/{tutorialId}/withdraw-review`：撤回审核。
- `POST /api/tutorials/{tutorialId}/review/approve`：ADMIN 审核通过并提交 Media。
- `POST /api/tutorials/{tutorialId}/review/reject`：ADMIN 审核拒绝。
- `DELETE /api/tutorials/{tutorialId}`：软删除可删除状态的草稿。

## 状态机

- `tutorials.status`：`DRAFT/PUBLISHED/ARCHIVED/DELETED`
- `tutorials.review_status`：`DRAFT/PENDING_REVIEW/APPROVED/REJECTED/WITHDRAWN`
- `submit-review`：只允许 `DRAFT/REJECTED/WITHDRAWN -> PENDING_REVIEW`
- `approve`：只允许 `PENDING_REVIEW -> APPROVED`
- `reject`：只允许 `PENDING_REVIEW -> REJECTED`
- `withdraw-review`：只允许 `PENDING_REVIEW -> WITHDRAWN`
- `PATCH`：只允许 `status=DRAFT` 且 `review_status in DRAFT/REJECTED/WITHDRAWN`

本分支采用严格审核流，不保留 DRAFT 直接 approve 的 ADMIN bypass。旧测试应改为 `submit-review -> approve`。

提交审核后内容冻结。Resource API 对 `upload_tutorial_source`、`upload_cover`、`upload_source_video`、`upload_subtitle` 会在创建 upload session 和 complete upload session 时检查所属 tutorial 是否仍可编辑；可编辑定义为 `tutorials.status=DRAFT` 且 `tutorials.review_status in DRAFT/REJECTED/WITHDRAWN`。审核中、已通过、已发布、已归档或已删除的教程不得通过 Resource API 替换 source、cover、video、subtitle。ADMIN 默认不绕过该冻结规则。

## 前端上传顺序

1. 登录，带 `Authorization: Bearer <accessToken>`。
2. `POST /api/tutorials`，传 `communityId/title/summary`，拿到 `tutorialId` 和 `primaryVideo.id`。
3. `POST /api/resources/upload-sessions`，`purpose=upload_tutorial_source`、`resourceType=TUTORIAL_SOURCE`、`ownerType=TUTORIAL`、`ownerId=tutorialId`。
4. 用返回的 `uploadUrl/writeToken` 上传文件，再 `POST /api/resources/upload-sessions/{id}/complete`。
5. 可选上传 cover：`purpose=upload_cover`、`resourceType=IMAGE`、`ownerType=TUTORIAL`。
6. 上传原始视频：`purpose=upload_source_video`、`resourceType=VIDEO`、`ownerType=TUTORIAL`、`ownerId=tutorialId`。落库时 session/resource 的 `owner_type=VIDEO`、`owner_id=primaryVideo.id`，video source 为 `/file/private/videos/{primaryVideo.id}/raw/source.mp4`。
7. 可选字幕：`purpose=upload_subtitle`、`resourceType=SUBTITLE`、`ownerType=VIDEO`、`ownerId=primaryVideo.id`，metadata 带 `language/format/label`。
8. `POST /api/tutorials/{tutorialId}/submit-review`。
9. ADMIN 调 `POST /api/tutorials/{tutorialId}/review/approve` 或 `/review/reject`。
10. Media sync 成功后，Home `GET /api/tutorials` 可见，Workspace `GET /api/tutorials/{id}/workspace` 可播放。

第 8 步之后前端不应再发起 source、cover、video、subtitle 的上传会话或 complete；如果用户需要替换内容，应先撤回审核或等拒绝后回到可编辑状态。

## Source/Public 语义

- tutorial source 上传到 private canonical path：`/file/private/tutorials/{tutorialId}/source/{fileName}`。
- 本分支不实现 private tutorial source 到 public tutorial source 的复制。
- `POST /api/tutorials` 和 `PATCH /api/tutorials/{id}` 不接受、不处理 `publicSourceUrl`。
- source upload complete 后只写 `tutorials.source_url`，`tutorials.public_source_url` 保持 `null`。
- submit/approve/reject/withdraw 不写 `public_source_url`。
- Workspace 返回 source 时：`public_source_url` 非空则返回它；否则仅在 `PUBLISHED` 时对 private `source_url` 生成 signed read URL。
- 匿名 Workspace 不允许裸返回 unsigned `/file/private/**`。
- cover/avatar 是 public display resource；raw video/subtitle 是 private Media input；playback/poster/vtt 是 public Media output。

## 错误码

本分支复用现有 `ApiErrorCodes` 常量，不新增旧式裸错误码，不使用 `40901` 表示 title/nickname invalid。

- `40002 PARAM_INVALID`：标题空、标题过长、summary/reason 过长、过滤参数非法。
- `40003 REQUEST_BODY_INVALID`：JSON body malformed。
- `40300 FORBIDDEN`：非 author 且非 ADMIN，或非 ADMIN 审核。
- `40400 NOT_FOUND`：tutorial/community 不存在或 deleted。
- `40920 STATUS_INVALID`：community 非 ACTIVE、教程状态不允许、审核状态不允许、审核后内容冻结时创建或 complete authoring upload session。
- `40936 RESOURCE_NOT_READY`：source/video/subtitle resource 未 READY，或 primary video 未 UPLOADED/READY。
- `40937 RESOURCE_PROCESSING`：Media active pipeline exists 或 Media submit failed。

## DataGateway 边界

Service 层读取当前登录用户与角色。Transaction command 显式携带 `actorUserId/actorIsAdmin`。DataGateway 不读取 `SecurityContext`，不调用 `SecurityUtil`，只基于 command 和 DB snapshot 判断 author/admin 权限。

## Cover 策略

P0 阶段 cover 可选。`submit-review` 不因 `cover_url` 缺失失败。前端仍推荐上传 cover；如果已上传，detail/list/workspace/home 会返回对应 cover。

## 测试结果

- 基线：`./mvnw test`，`Tests run: 258, Failures: 0, Errors: 0, Skipped: 2`。
- 专项：`./mvnw -Dtest=TutorialAuthoringApiTest test`，`Tests run: 4, Failures: 0, Errors: 0, Skipped: 0`。
- 回归专项：`./mvnw -Dtest=TutorialAuthoringApiTest,TutorialReviewApproveTest,ResourceServiceTest,ResourceControlPlaneApiTest,P0PlaybackHomeApiTest,MediaDataGatewayTransactionTest,MediaUploadToWorkspaceApiE2ETest,MediaUploadToWorkspaceE2ETest test`，`Tests run: 58, Failures: 0, Errors: 0, Skipped: 0`。
- 最终全量：`./mvnw test`，`Tests run: 262, Failures: 0, Errors: 0, Skipped: 2`。
- 状态机补丁后专项：`./mvnw -Dtest=TutorialAuthoringApiTest,ResourceServiceTest,P0PlaybackHomeApiTest test`，`Tests run: 30, Failures: 0, Errors: 0, Skipped: 0`。
- 状态机补丁后全量：`./mvnw test`，`Tests run: 265, Failures: 0, Errors: 0, Skipped: 2`。
- P0 Python E2E：`python3 backend/scripts/p0-e2e/run_e2e.py --start-db --start-backend --pg-host localhost --pg-port 5432 --pg-user postgres --pg-password funare --verbose`，通过，报告 `backend/target/p0-e2e-reports/p0-api-e2e-report.json` 状态为 `passed`。本地 P0 E2E 未启动真实 media；`approve` 在 `meow.media.enabled=false` 下返回 `40937` 后，脚本使用 SQL fallback 发布并植入 READY media outputs，继续验证 Home/Workspace/Resource/互动链路。

本地尝试 `git fetch origin` 时远端 SSH 连接被关闭，未能确认最新远端 main。当前实现基于本地 `feat/backend-tutorial-upload`。
