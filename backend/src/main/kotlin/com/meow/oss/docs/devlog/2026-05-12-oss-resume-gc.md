# 2026-05-12 - OSS 断点续传、GC、Python e2e 与并发写修复

## 目标

1. 增加 multipart 断点续传接口。
2. 增加过期分片上传与孤儿资源清理能力。
3. 将 OSS e2e 从旧 PowerShell 核心脚本迁移到跨平台 Python runner。
4. 通过真实 e2e/stress 定位并修复 Windows wrapper、private read 时间戳和同 key 并发覆盖问题。

## 主要改动

1. 新增 `GET /file/{bucket}/{key}?uploadId=...&parts=1` 返回已上传分片列表与进度。
2. 新增管理员 GC 接口 `POST /api/storage/admin/gc`，支持清理过期 upload 与未引用分片/清单。
3. 增加定时 GC 调度与配置项。
4. 完善 GC 与断点续传的集成测试。
5. 新增 Python e2e 架构：
   - `run-all.py` 负责环境检查、数据库重建、schema 初始化、文件系统清理、密钥准备、Spring Boot 子进程和报告。
   - `run-all.ps1` / `run-all.sh` 只保留薄入口，不再承载复杂逻辑。
   - `oss_e2e.py` 覆盖功能场景，`oss_stress.py` 覆盖并发 workload。
   - `e2e_token.py` 生成 HS256 access token、RS256 OSS write token、HMAC private read sign 和 RSA/JWKS。
   - `e2e_db.py` 通过 `psql` 管理真实 PostgreSQL e2e 数据库。
   - `e2e_server.py` 启动真实 Spring Boot，并记录 stdout/stderr。
6. 旧 PowerShell 核心脚本移动到 `scripts/e2e/legacy/`，仅保留对照。
7. 修复 Windows `mvnw.cmd` 在普通 `.m2` 目录上访问 `.Target[0]` 导致的启动失败。
8. 修复 private read sign 在非 UTC 时区下被误判过期的问题：后端 epoch seconds 改为 `Instant.now().epochSecond`。
9. 修复同 key 并发覆盖写：
   - PostgreSQL 路径使用 `pg_advisory_xact_lock(hashtext(bucket), hashtext(key))` 串行化同一对象 key 的写事务。
   - `object_meta` 覆盖写使用 PostgreSQL `ON CONFLICT` upsert。
   - H2 test profile 使用 `MERGE ... KEY(bucket_name, object_key)` 兼容默认 MockMvc/H2 测试。
   - MyBatis `VendorDatabaseIdProvider` 负责按数据库厂商选择 SQL。

## 测试覆盖

1. `StorageMultipartIntegrationTest` 增加 resume 查询用例。
2. `StorageGcIntegrationTest` 验证过期 upload 清理。
3. `StorageSecurityIntegrationTest` 验证 GC 权限控制。
4. Python 功能 e2e 覆盖：
   - `public-small-file`
   - `private-sign-read`
   - `write-token-scope`
   - `multipart-flow`
   - `delete`
   - `admin-gc`
   - `key-validation`
   - `dedupe-basic`
5. Python stress 覆盖：
   - `small-object-mixed`
   - `same-key-race`
   - `dedupe-race`
   - `multipart-heavy`
   - `multipart-concurrent-parts`
   - `range-read-heavy`
   - `private-read-sign-heavy`
   - `gc-with-residue`

## 失败定位记录

本次根据 `git log --oneline` 和提交 diff 复核了相关改动：

1. `f68aa9e feat(e2e):change lang to python and keep a powershell entry for windows`
   - 引入 Python e2e 主体，并保留 Windows PowerShell 入口。
2. `84f2c37 move(e2e):move ps to legacy`
   - 将旧 PowerShell 核心脚本移动到 `scripts/e2e/legacy/`。
3. `d0c659a fix(e2e):fix some bugs`
   - 修复 Python runner 前置检查、file URI、stress dedupe 校验等问题。
4. `fea896c fix(e2e):fix some bugs`
   - 继续修复 e2e runner 和 stress workload。
5. `217829c fix: handle Maven wrapper m2 target on Windows`
   - 修复 `mvnw.cmd` 中 `.Target` 为 `$null` 时索引失败。
6. `6b7dc41 fix: harden OSS object writes under e2e load`
   - 修复 OSS 写入在真实 e2e/stress 下暴露的时间戳、upsert、H2 兼容和并发覆盖问题。

真实失败及结论：

1. Windows 启动失败：
   - 现象：`mvnw.cmd` 报 `Cannot index into a null array`。
   - 原因：普通目录 `Get-Item $MAVEN_M2_PATH` 的 `Target` 为 `$null`。
   - 修复：先保存 `$mavenM2Target`，判断 `$null` 或空集合后再访问 `[0]`。
2. `private-sign-read` 失败：
   - 现象：signed GET 返回 401，后端日志显示 `TOKEN_EXPIRED`。
   - 原因：`LocalDateTime.now().toEpochSecond(ZoneOffset.UTC)` 在 `Asia/Shanghai` 下把本地时间当 UTC，服务端 epoch 快 8 小时。
   - 修复：使用 `Instant.now().epochSecond`。
3. `same-key-race` stress 失败：
   - 现象：并发 PUT 同一 key 产生 500，日志显示 `object_meta(bucket_name, object_key)` 唯一键冲突。
   - 原因：原实现使用 `delete + insert`，同 key 并发覆盖时存在竞争窗口。
   - 修复：同 key 写事务先拿 PostgreSQL advisory lock，再执行原子 upsert。
4. H2 回归失败：
   - 现象：`.\mvnw.cmd test` 中 H2 224 不支持 PostgreSQL `ON CONFLICT`，上传相关 MockMvc 测试返回 500。
   - 修复：MyBatis 按 `databaseId` 选择 PostgreSQL `ON CONFLICT` 或 H2 `MERGE ... KEY(...)`。
5. 普通物理文件 orphan 风险：
   - 现象：未加对象级锁时，stress 后只读核查得到 `db_file_hashes=6 object_files=104 orphan_object_files=98`。
   - 原因：同 key 并发不同内容覆盖，最终 DB 只指向最后一次 hash，早期写入的普通 hash 文件可能无引用。
   - 修复：同 `(bucket, key)` 的 PutObject / CompleteMultipartUpload 在 PostgreSQL 事务内串行化。复测后核查为 `db_file_hashes=6 object_files=6 orphan_object_files=0`。

## 验证结果

1. `.\mvnw.cmd test`
   - `Tests run: 49, Failures: 0, Errors: 0`
2. 功能 e2e：
   - 8 个场景全部 PASS。
3. 功能 + stress：
   - `unexpectedFailed=0`
   - `validationFailures=0`
   - `dedupe-race`: `distinct_file_hash=1 distinct_physical_path=1`
4. orphan 复核：
   - `db_file_hashes=6 object_files=6 orphan_object_files=0`

## 结论

1. 断点续传和 GC 能力已可用。
2. Python e2e 已成为 OSS 真实端到端验收入口，旧 PowerShell 核心脚本仅保留为 legacy。
3. OSS 写入路径在真实 PostgreSQL 下支持同 key 并发覆盖，不再出现唯一键 500 或普通文件 orphan。
4. 默认 MockMvc/H2 测试和真实 PostgreSQL e2e/stress 都已通过，后续涉及 SQL 方言或 OSS 写入语义的变更必须同时验证这两条测试链路。
