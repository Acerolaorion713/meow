# 审核中心 API

审核中心提供后台审核工作台的读侧接口。教程级审核动作继续复用已有接口，不持久化 Step 级审核状态。

## API 列表

已实现：

- `GET /api/admin/reviews/overview`
- `GET /api/admin/reviews`
- `GET /api/admin/reviews/{tutorialId}`
- `GET /api/admin/reviews/{tutorialId}/structure-check`
- `GET /api/admin/reviews/{tutorialId}/records`

复用已有审核动作：

- `POST /api/tutorials/{tutorialId}/review/approve`
- `POST /api/tutorials/{tutorialId}/review/reject`

本模块不实现：

- admin 版重复 approve/reject 路由
- Step approve/reject/note 路由
- `/api/admin/reviews/**` 下的 source 编辑、字幕上传、转码、分配、锁定路由

## 权限规则

所有 `/api/admin/**` 审核接口都要求已登录且拥有 `ROLE_ADMIN`。

- 缺少或无效 token 返回现有 `401xx` 认证错误。
- 已登录但不是 admin 的用户返回 `40300`。
- 即使 controller 方法使用 `@PreAuthorize`，Service 方法仍会显式检查 admin 角色。

## 查询范围

Overview 按 `review_status` 统计未删除教程：

- `PENDING_REVIEW`
- `APPROVED`
- `REJECTED`

不统计 `DRAFT`、`WITHDRAWN` 或已删除教程。

列表只返回满足以下条件的教程：

- `deleted_at IS NULL`
- `review_status IN (PENDING_REVIEW, APPROVED, REJECTED)`
- `status NOT IN (ARCHIVED, DELETED)`
- 主视频为 `READY`
- `playback_url` 存在
- `duration_ms` 存在
- source URL 存在，且 source resource 为 `READY`

列表会跳过视频或 source 异常的数据；overview 仍只按审核状态统计规则计算。

## DTO

响应遵循审核中心契约：

- `AdminReviewOverviewDTO`
- `AdminReviewListItemDTO`
- `AdminReviewDetailDTO`
- `AdminReviewVideoDTO`
- `AdminVideoTrackDTO`
- `AdminStructureCheckDTO`
- `AdminStructureIssueDTO`
- `AdminParsedStepDTO`
- `AdminReviewRecordDTO`

分页使用现有 `PageResponse<T>` 结构：

- `items`
- `page`
- `size`
- `total`
- `hasNext`

## Structure Check 规则

`GET /structure-check` 与详情接口使用同一套分析逻辑。分析器在 Service 中通过 `StorageObjectClient` 读取 Markdown，不写数据库状态。

规则：

- 只要不存在 ERROR issue，`markdown.status` 为 `SUCCESS`。
- Step 从 `##` 标题解析。
- Step 前的 metadata block 可以包含时间戳和 `>- brief <-`。
- 兼容旧格式 `[00:00 - 00:01]` 时间戳。
- 相邻 Step 间隔超过 5000 ms 时产生 `STEP_TIMESTAMP_GAP`。
- 缺少 READY VTT 字幕轨时返回 subtitle `NOT_UPLOADED` INFO。
- 缺少封面时返回 `COVER_NOT_UPLOADED` INFO。

Step 级审核状态只保存在前端内存中。

## URL 签名

审核详情返回可直接 fetch 的 URL：

- `/file/private/**` source URL 会签名并附带 `expires` 和 `sign`。
- private VTT URL 会签名。
- public playback URL 原样返回。

前端不应自行拼接 `/file/**` URL。

## 错误码

- `40002`：查询参数非法或 reject reason 非法
- `401xx`：token 缺失、无效或过期
- `40300`：已登录用户不是 admin
- `40400`：教程不存在、已删除或不在审核范围
- `40936`：source/video/playback/duration 未就绪
- `40937`：出现非预期 PROCESSING 状态

## 审核动作复用

Approve/reject 继续使用已有教程审核路由和事务。Approve 额外校验：

- 教程为 `PENDING_REVIEW`
- 主视频为 `READY`
- playback URL 存在
- duration 存在
- source URL 存在，且 source resource 为 `READY`

Approve 会直接发布并写入 `APPROVE` 记录。Reject 会把教程退回草稿/拒绝状态并写入 `REJECT` 记录。

## E2E

```bash
python3 backend/scripts/admin-review-e2e/run_e2e.py \
  --start-db \
  --start-backend \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

报告路径：

```text
backend/target/admin-review-e2e-reports/admin-review-api-e2e-report.json
```

## 与 Creator / Search 的关系

- Creator 负责草稿、source、视频、字幕和 submit-review 等提交前准备。
- Admin Review 只提供只读审核工作台和教程级 approve/reject。
- Search 只读取已发布公开结果，不依赖 Admin Review 读侧 API。
