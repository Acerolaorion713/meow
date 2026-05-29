# P0 Error Code Migration

当前阶段 API response body 错误码统一采用五位码：`HTTP status * 100 + 两位业务码`。HTTP status 必须与 body code 前三位一致。

## 范围

- Auth：token missing / invalid / expired、账号密码错误、session invalid、账号冲突和账号状态类错误迁移到 `ApiErrorCodes`。
- Credential：写凭证请求参数校验迁移到 `40002`。
- OSS：write token、private read signature、internal media token、对象不存在、multipart 状态冲突、存储 IO 和 upload init 错误迁移到 `ApiErrorCodes`。
- Resource：继续使用 `ApiErrorCodes`，并兼容旧 OSS 404 code。
- P0 Home / Workspace / Progress：继续使用 `ApiErrorCodes`。

## 兼容策略

- 旧 `ErrorCode` enum 保留，但不推荐新代码继续使用。
- `GlobalExceptionHandler` 仍映射旧 enum，避免历史路径抛旧码时 HTTP status 失真。
- 404 不新增模块化码，统一使用 `40400`。
- 405 body code 统一使用 `40500`。
- `40910` / `40911` / `40912` / `40930`-`40938` / `40970` 返回 HTTP 409。
- `50010` / `50011` 返回 HTTP 500。

## OSS E2E Schema

OSS E2E runner 使用当前拆分 schema：

- `schema-identity.sql` -> `meow_e2e`
- `schema-content.sql` -> `meow_content_e2e`
- `schema-content-postgresql.sql` -> `meow_content_e2e`
- `schema-record.sql` -> `meow_record_e2e`
- `schema-storage.sql` -> `meow_storage_e2e`

本地 OSS E2E 是否通过以实际运行报告为准；如果 PostgreSQL 未启动或凭据不可用，不记录为通过。
