# Meow OSS 模块说明（当前实现版，类 S3 API）

本文档以当前代码实现为准，描述 Meow OSS 模块的接口契约、鉴权方式与使用流程。

## 0. 设计与架构

### 0.1 设计目标

1. 接口风格接近 S3：`/file/{bucket}/{key}`，通过 query 参数驱动 multipart 生命周期。
2. 同时支持小文件直传和大文件分片上传。
3. 对象读取支持 `Range`，可直接用于音视频拖拽播放。
4. 读写访问分离：写入使用短期写令牌，私有读取使用短期签名。
5. 持久层记录对象元数据与分片任务，物理文件与分片清单落本地磁盘。

### 0.2 请求主链路

`HTTP Request -> StorageController -> StorageService(LocalStorageServiceImpl) -> Mapper(MyBatis) -> DB + Local FS`

### 0.3 当前能力清单

1. 写令牌签发与校验。
2. 私有对象读签名签发与校验。
3. 小文件上传（multipart 或 raw bytes）。
4. 分片上传（initiate/upload part/complete）。
5. 对象下载（全量 + Range）。
6. 对象元数据查询（GET `?meta=1` + HEAD）。
7. 对象删除。
8. 分片 SHA-256 校验与最终对象 SHA-256 校验。
9. 分片哈希分桶存储 + 清单（manifest）记录分片映射。
10. 按内容哈希去重存储（相同内容复用同一物理文件或清单）。

### 0.4 运行机制详解

#### 0.4.1 内容寻址存储

物理文件按 SHA-256 哈希分两级目录落盘，不保留原始文件名：

```
{basePath}/{hash[0:2]}/{hash[2:4]}/{hash}            # 小文件直传
{basePath}/manifest/{hash[0:2]}/{hash[2:4]}/{hash}.json  # 分片清单
{basePath}/parts/{hash[0:2]}/{hash[2:4]}/{hash}      # 分片文件
```

设计目的：

1. 相同内容自动复用同一物理文件（去重）。
2. 避免单目录文件数过多。
3. 路径与 bucket/key 解耦，同一物理文件可被多个对象引用。

#### 0.4.2 分片上传生命周期

**Initiate** —— 客户端声明 `totalSize` + `fileHash`（完整对象 SHA-256）。后端计算 `totalParts = ceil(totalSize / multipartPartSize)`，超过 `multipartMaxPartCount`（默认 10000）时拒绝。创建 `uploadId`（UUID）和临时目录 `temp/{uploadId}`。`expiresAt` 使用 `writeTokenExpireSeconds`（默认 900s）。

**UploadPart** —— 客户端逐个上传分片。后端计算每片 SHA-256，按内容哈希落盘到 `parts/` 目录。非最后一片必须 >= `multipartMinPartSize`（默认 100MB）。重复上传同一 `partNumber` 会覆盖映射，若新老分片哈希不同则清理老分片文件（仅在无引用时）。

**Complete** —— 校验三个阶段：

1. 分片完整性：分片编号必须从 1 开始连续无缺漏，且数量等于 `totalParts`。
2. 分片级校验：重读每片文件计算 SHA-256，与 UploadPart 阶段记录的哈希逐一比对。
3. 对象级校验：流式拼接所有分片计算总 SHA-256 与 `totalSize`，与 Init 声明的值比对（哈希使用常量时间比较防时序攻击）。

校验通过后生成清单（manifest JSON），记录 `fileHash`、`totalSize`、`partSize` 和排序后的 `[{partNumber, partHash, size}]` 列表。清单先写入临时文件，再优先通过 `ATOMIC_MOVE` 发布；如果底层文件系统不支持原子移动，则回退为替换移动，并依赖 manifest/hash/integrity 校验发现异常。发布后，`object_meta` 记录 `storage_type = "manifest"`，`object_part` 表记录分片映射。之后删除 `multipart_upload` 和 `multipart_upload_part` 行，清理临时目录。

**过期处理**：上传任务的 `expiresAt` 到期后，写操作会直接拒绝（返回 "上传任务已过期"），GC 会异步清理。

**断点续传**：通过 `GET ...?uploadId=...&parts=1&detail=1` 查询已上传分片及其哈希，客户端可跳过已上传分片。

#### 0.4.3 去重机制

**小文件上传去重** —— 上传完成后按 SHA-256 查 `object_meta` 是否已有相同哈希的 `"file"` 类型记录。若有且物理文件存在，新上传直接复用该路径，丢弃临时文件。仅更新 `(bucket, key)` 的元数据映射。

**分片去重** —— UploadPart 时若 `parts/{hash}` 已存在文件，跳过拷贝直接复用。

**清单去重** —— Complete 时若同一 `fileHash` 的清单已存在且磁盘文件完好，复用已有清单文件。`object_part` 行也只写入一次（按 `fileHash` 判断）。

**效果**：不同 bucket/key 上传相同内容只存储一份物理拷贝，`object_meta` 中有多条记录指向同一 `fileHash`。

#### 0.4.4 引用计数与删除

`DELETE /file/{bucket}/{key}` 并非直接删除物理文件，而是：

1. 删除 `object_meta` 中该 `(bucket, key)` 的行。
2. 检查 `object_meta` 中是否还有其他记录引用同一 `fileHash`：
   - **有引用**：物理文件/清单保留，只删元数据。
   - **无引用**：删除物理文件/清单。对于清单类型，还会删除 `object_part` 行，并逐片检查分片文件是否仍被 `multipart_upload_part` 或 `object_part` 引用，无引用则删除分片文件。

覆盖上传（PutObject / CompleteMultipartUpload 覆盖已有 key）也会对旧元数据执行相同的引用计数清理。

#### 0.4.5 垃圾回收（GC）

GC 是一个**全局维护操作**，分三个阶段执行：

| 阶段        | 操作                                                                                                | 作用域 |
| ----------- | --------------------------------------------------------------------------------------------------- | ------ |
| 1. 过期上传 | 删除 `expires_at < now` 的 `multipart_upload` 及其 parts 和临时目录                                 | 全局   |
| 2. 孤儿清单 | 遍历 `manifest/` 目录，删除无 `object_meta` 引用的清单及 `object_part` 行                           | 全局   |
| 3. 孤儿分片 | 对前两阶段收集的 partHash，删除在 `multipart_upload_part` 和 `object_part` 中均无引用的物理分片文件 | 全局   |

> **为什么阶段 3 不能按 bucket 执行？** 分片文件按内容哈希存储，天然跨 bucket 共享。同一个分片可能同时被 `public` 和 `private` 桶的对象引用。若按 bucket A 执行 GC 时删除分片，bucket B 中的对象将损坏。

普通小文件的内容哈希文件不通过 GC 主动全盘扫描删除；其无引用清理由对象删除、覆盖写和同 key 写入串行化共同保证。对同一 `(bucket, key)` 的 PutObject / CompleteMultipartUpload / DeleteObject 会在 PostgreSQL 事务内获取对象级 advisory lock，避免并发覆盖或删除竞态留下不一致状态。

**触发方式**：

| 方式     | 触发者               | 时机                                                                                                          |
| -------- | -------------------- | ------------------------------------------------------------------------------------------------------------- |
| 定时调度 | `StorageGcScheduler` | 启动后 `gcInitialDelaySeconds`（默认 600s）首次执行，之后每 `gcFixedDelaySeconds`（默认 21600s = 6h）执行一次 |
| 手动调用 | 管理员               | `POST /api/storage/admin/gc`（需 Bearer + ADMIN 角色）                                                        |

可通过 `meow.storage.local.gc-enabled: false` 关闭定时调度（手动调用不受影响）。

#### 0.4.6 写令牌与读签名机制

**写令牌（Write Token）**：

- 算法：RS256 JWT
- Header 含 `kid` 用于 JWKS 公钥匹配
- Payload：`{iss, sub, aud, action: "oss:PutObject", bucket, key, purpose, iat, exp}`
- 私钥支持三种来源：直接 PEM 字符串、`file:` 路径、`classpath:` 路径
- TTL 默认 900s，范围限制 `[30s, 7d]`

**JWKS 公钥管理**：

- 启动时从 `jwksUrl`（支持 URL/`file:`/`classpath:`）拉取 JWKS
- 缓存 TTL 由 `jwksCacheSeconds`（默认 300s）控制，使用 `ReentrantLock` 保证线程安全
- 验签失败时自动强制刷新 JWKS 并重试一次；即使缓存 TTL 未过期，也会绕过缓存重新拉取（处理运行中密钥轮换）
- 若 `kid` 缺失但仅有一把密钥，降级使用该密钥

**读签名（Read Signature）**：

- 算法：HMAC-SHA256，密钥为 `tokenSecret`
- 签名载荷：`"r:{bucket}:{key}:{expires}"`
- 验证时使用常量时间比较（`MessageDigest.isEqual`）防时序攻击
- TTL 默认 300s，范围限制 `[30s, 7d]`

Credential 迁移说明：

- 写令牌私钥只由内部 `credential` 模块加载。
- OSS 不再加载 `private-key-pem`，也不再签发写令牌。
- OSS 通过 JWKS 验证 `X-Write-Token`，并检查 issuer、audience、signature、expiration、`action`、`bucket` 和 `key`。
- 私有读签名保持不变，仍使用 `meow.storage.local.token-secret` / `MEOW_STORAGE_TOKEN_SECRET`。

#### 0.4.7 并发控制

- **分片完成锁**：`completeMultipartUpload` 使用 `ConcurrentHashMap<uploadId, ReentrantLock>` 防止同一 `uploadId` 被并发完成。锁在 `finally` 中释放并无等待线程时从 Map 移除，防止内存泄漏。
- **对象级事务锁**：`putObject`、`completeMultipartUpload` 和 `deleteObject` 会在 PostgreSQL 事务内执行 `pg_advisory_xact_lock(hashtext(bucket), hashtext(key))`，串行化同一 `(bucket, key)` 的 PUT、multipart complete、DELETE。这样可以避免同 key 并发 PUT/DELETE 触发竞态，也避免不同内容并发覆盖后留下无引用普通物理文件。
- **原子 upsert**：`object_meta` 覆盖写使用数据库 upsert。PostgreSQL 运行时使用 `INSERT ... ON CONFLICT (bucket_name, object_key) DO UPDATE`；H2 test profile 使用 `MERGE ... KEY(bucket_name, object_key)`，由 MyBatis `databaseId` 自动选择。
- **事务边界**：`putObject`、`deleteObject`、`completeMultipartUpload`、`runGarbageCollector` 标记 `@Transactional`（使用独立 `storageTransactionManager`）。DB 操作在事务内，回滚时自动撤销；文件系统操作不受事务保护，catch 块中手动清理临时文件。
- **UploadPart 限制**：`uploadPart` 是“文件先行 + DB 映射更新 + GC/integrity 补偿”的路径，不声称文件系统与 DB 被单个 Spring 事务严格原子覆盖。当前依赖 `partHash` 内容寻址、complete 阶段逐片 hash 校验、GC 和 e2e integrity 检查保证最终一致性。Future 工作是增强失败补偿、事务边界和 orphan part 自动清理。

#### 0.4.8 对象 Key 校验规则

Controller 层从请求路径提取 key，并先检查 raw encoded key 中的危险编码；Service 层再校验 decode 后的路径段：

| 检查项       | 规则                                                          |
| ------------ | ------------------------------------------------------------- |
| 空白 key     | 拒绝                                                          |
| 首尾 `/`     | 自动去除                                                      |
| raw URL 编码穿越 | Controller 拒绝 `%2e`（`.`）、`%2f`（`/`）、`%5c`（`\`）（不区分大小写） |
| 字面反斜杠   | 拒绝 `\`                                                      |
| decoded 路径段 | Service 拒绝空白段、`.`、`..`，并继续拒绝 decoded 后残留的危险编码与反斜杠 |

> 注：Spring Security 的 `StrictHttpFirewall` 在过滤器层也会拦截编码后的路径穿越，返回 400。

#### 0.4.9 数据源与 Schema 自动初始化

OSS 模块使用独立数据源（`storageDataSource`）和独立事务管理器（`storageTransactionManager`），与主应用数据源隔离。

启动时通过 `ResourceDatabasePopulator` 自动执行 `schema-storage.sql`，无需手动 DDL 迁移。`basePath`、`tempPath`、`partsPath`、`manifestPath` 四个目录在 `LocalStorageServiceImpl` 初始化时自动创建。

Storage MyBatis `SqlSessionFactory` 配置了 `VendorDatabaseIdProvider`：

| 数据库产品名 | databaseId   | 用途                                                                         |
| ------------ | ------------ | ---------------------------------------------------------------------------- |
| `PostgreSQL` | `postgresql` | 生产/e2e 使用 PostgreSQL 方言，例如 `ON CONFLICT` 和 `pg_advisory_xact_lock` |
| `H2`         | `h2`         | test profile 使用 H2 兼容 SQL，例如 `MERGE ... KEY(...)` 和 no-op lock       |

这样可以保持真实 PostgreSQL 路径的并发语义，同时让默认 `.\mvnw.cmd test` 的 MockMvc/H2 集成测试继续作为快速回归。

#### 0.4.10 端到端测试

OSS 端到端测试位于 [scripts/e2e/README.md](../../../../../../scripts/e2e/README.md)。它会启动真实 Spring Boot 进程、连接真实 PostgreSQL，并通过真实 HTTP 客户端验证：

1. public/private 对象读写。
2. RS256 OSS 写令牌。
3. HS256 访问令牌。
4. 私有读 HMAC 签名。
5. multipart 流程和跨分片 Range。
6. admin GC 权限。
7. key 校验（含 raw encoded key 拦截）。
8. dedupe 数据库校验。
9. same-key 并发覆盖、same-key PUT/DELETE 竞争、dedupe race、range-heavy、private sign-heavy、GC residue 等 stress workload。

端到端测试不调用 `/api/auth/register` 或 `/api/auth/login`，也不使用 MockMvc/H2/fake storage。它的验收链路是：

```text
Python HTTP 客户端 -> 真实 Spring Boot 进程 -> 真实 PostgreSQL -> 真实文件系统
```

本地快速运行：

```powershell
cd backend
python scripts\e2e\run-all.py --pg-user postgres --pg-password 你的数据库密码 --skip-stress --keep-env
python scripts\e2e\run-all.py --pg-user postgres --pg-password 你的数据库密码 --keep-env
```

## 1. 路径模型与 S3 对照

### 1.1 路径模型

- Bucket：`public` 或 `private`
- Key：`/file/{bucket}/**` 中 bucket 之后的全部路径
- 对象地址：`/file/{bucket}/{key}`

示例：

- `bucket = public`
- `key = video/demo.mp4`
- 对象路径：`/file/public/video/demo.mp4`

### 1.2 与 S3 概念对照

- `PUT /file/{bucket}/{key}`：类似 `PutObject`
- `GET /file/{bucket}/{key}`：类似 `GetObject`
- `HEAD /file/{bucket}/{key}`：类似 `HeadObject`
- `DELETE /file/{bucket}/{key}`：类似 `DeleteObject`
- `POST /file/{bucket}/{key}?uploads=1`：类似 `CreateMultipartUpload`
- `PUT /file/{bucket}/{key}?uploadId=...&partNumber=...`：类似 `UploadPart`
- `POST /file/{bucket}/{key}?uploadId=...&complete=1`：类似 `CompleteMultipartUpload`

## 2. 鉴权与访问控制

### 2.1 全局规则

1. 安全层放行 `GET/HEAD /file/**`，但控制器会继续做 bucket 级访问校验。
2. 所有写操作都需要 `X-Write-Token`。
3. 写令牌、读签名接口本身需要登录态（`Authorization: Bearer <accessToken>`）。
4. 所有写对象接口（PUT/POST/DELETE `/file/**`）也需要登录态（Bearer）+ 写令牌。

### 2.2 Bucket 访问规则

1. `public`：可直接读（GET/HEAD），无需签名。
2. `private`：读请求必须带 `expires` + `sign`，否则返回 `401`。

### 2.3 写令牌机制

1. 先调用 `POST /file/{bucket}/{key}?tokenWrite=1` 申请写令牌。
2. 写请求在 header 中携带 `X-Write-Token: <token>`。
3. 写令牌为 RS256 JWT，包含 `bucket`、`key`、`action=oss:PutObject`、`exp` 等字段，并通过 `kid` 指向 JWKS 公钥。
4. OSS 使用 JWKS 公钥验签，校验 issuer、audience、`exp` 与 `bucket/key` 权限范围。

JWKS 拉取与校验流程：

1. OSS 从 `meow.storage.auth.jwks-url` 拉取 JWKS，按 `kid` 选择公钥。
2. 验签失败时会触发一次强制刷新 JWKS，再次尝试验签。
3. JWKS 会按 `meow.storage.auth.jwks-cache-seconds` 缓存，避免频繁拉取。

### 2.4 私有读签名机制

1. 先调用 `POST /file/{bucket}/{key}?signRead=1` 获取 `sign` 和 `expires`。
2. 访问私有对象时拼接 `?expires=...&sign=...`。

## 3. API 总览（当前实现）

| 分类         | Method | Path                                               | 认证要求                    | 说明                        |
| ------------ | ------ | -------------------------------------------------- | --------------------------- | --------------------------- |
| 申请写令牌   | POST   | `/file/{bucket}/{key}?tokenWrite=1`                | Bearer                      | 按 bucket/key 申请写令牌    |
| 申请读签名   | POST   | `/file/{bucket}/{key}?signRead=1`                  | Bearer                      | 按 bucket/key 申请读签名    |
| 小文件上传   | PUT    | `/file/{bucket}/{key}`                             | Bearer + `X-Write-Token`    | 支持 multipart 或 raw bytes |
| 初始化分片   | POST   | `/file/{bucket}/{key}?uploads=1`                   | Bearer + `X-Write-Token`    | 返回 `uploadId`             |
| 上传分片     | PUT    | `/file/{bucket}/{key}?uploadId=...&partNumber=...` | Bearer + `X-Write-Token`    | 上传单个分片                |
| 完成分片     | POST   | `/file/{bucket}/{key}?uploadId=...&complete=1`     | Bearer + `X-Write-Token`    | 写清单并校验分片（不合并）  |
| 查询分片     | GET    | `/file/{bucket}/{key}?uploadId=...&parts=1`        | Bearer + `X-Write-Token`    | 查询已上传分片列表          |
| 下载对象     | GET    | `/file/{bucket}/{key}`                             | public 免签；private 需签名 | 支持 `Range`                |
| 查询元数据   | GET    | `/file/{bucket}/{key}?meta=1`                      | 同下载规则                  | 返回 JSON 元数据            |
| 查询元信息头 | HEAD   | `/file/{bucket}/{key}`                             | 同下载规则                  | 返回 header                 |
| 删除对象     | DELETE | `/file/{bucket}/{key}`                             | Bearer + `X-Write-Token`    | 删除对象映射与文件          |
| 管理 GC      | POST   | `/api/storage/admin/gc`                            | Bearer + ADMIN              | 清理过期上传与孤儿资源      |

> 注：GC 接口使用独立的 `/api/storage/admin/gc` 路径而非 `/file/{bucket}/{key}` 风格，是刻意设计。GC 是全局维护操作，不作用于单一 bucket/key；且分片文件跨 bucket 共享，若做成 bucket 级别 GC 存在误删风险。详见 [4.12 节](#412-管理-gcadmin-gc)。

## 4. 接口契约

### 4.1 通用响应

JSON 接口统一返回 `ApiResponse<T>`：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

说明：

1. `code = 0` 表示业务成功。
2. `code != 0` 表示业务失败（配合 HTTP 状态码判断）。

### 4.2 申请写令牌

`POST /file/{bucket}/{key}?tokenWrite=1&expireSeconds=300`

响应 `data`：

```json
{
  "token": "<jwt_header>.<jwt_payload>.<jwt_signature>",
  "expires": 1760000000
}
```

说明：`token` 为 RS256 JWT，包含 `bucket`、`key`、`action=oss:PutObject`、`exp`，并带 `kid` 以匹配 JWKS 公钥。

示例（解码后的 Header/Payload）：

```json
// Header
{
  "alg": "RS256",
  "typ": "JWT",
  "kid": "meow-oss-key-1"
}
```

```json
// Payload
{
  "iss": "meow-oss",
  "sub": "oss-write-token",
  "action": "oss:PutObject",
  "bucket": "public",
  "key": "docs/demo.txt",
  "exp": 1760000000,
  "iat": 1759999100
}
```

说明：实际返回的 `token` 为 Base64URL 编码后的三段式字符串 `header.payload.signature`。

### 4.3 申请私有读签名

`POST /file/{bucket}/{key}?signRead=1&expireSeconds=300`

响应 `data`：

```json
{
  "sign": "<signature>",
  "expires": 1760000000,
  "url": "http://localhost:8080/file/private/video/secret.mp4?expires=...&sign=..."
}
```

### 4.4 上传对象（PutObject）

`PUT /file/{bucket}/{key}`

请求头：

1. `X-Write-Token: <token>`

请求体支持两种方式：

1. `multipart/form-data`，字段名 `file`
2. raw bytes（直接二进制请求体）

成功响应 `data`：

```json
{
  "key": "docs/readme.txt",
  "url": "http://localhost:8080/file/public/docs/readme.txt"
}
```

### 4.5 初始化分片上传（CreateMultipartUpload）

`POST /file/{bucket}/{key}?uploads=1`

可选参数：

1. `contentType`（query）

必填参数：

1. `totalSize`（query，总字节数）
2. `fileHash`（query，SHA-256 hex）

说明：

1. `fileHash` 为最终完整对象的 SHA-256（非单片哈希）。
2. 后端会根据 `totalSize` 与 `multipart-part-size` 计算并固化 `totalParts`。

请求头：

1. `X-Write-Token: <token>`

成功响应 `data`：

```json
{
  "uploadId": "<uuid>",
  "bucket": "public",
  "key": "video/demo.mp4"
}
```

### 4.6 上传分片（UploadPart）

`PUT /file/{bucket}/{key}?uploadId=<uploadId>&partNumber=<n>`

请求头：

1. `X-Write-Token: <token>`

请求体：

1. 推荐 `multipart/form-data` 的 `file`
2. 也支持 raw bytes

约束：

1. `partNumber > 0`
2. `partNumber` 不能超过声明的总分片数
3. 除最后一片外，分片大小必须 >= `multipart-min-part-size`

说明：

1. 分片落盘以内容哈希命名，避免覆盖或重复上传引发的安全问题。
2. 重复上传同一 `partNumber` 会覆盖映射，但分片文件按哈希复用。

### 4.7 完成分片（CompleteMultipartUpload）

`POST /file/{bucket}/{key}?uploadId=<uploadId>&complete=1`

请求头：

1. `X-Write-Token: <token>`

行为：

1. 以清单（manifest）记录分片映射，不再合并成单一大文件。
2. 遍历分片计算总大小与最终 SHA-256。
3. 若大小或哈希与 Init 声明不一致，返回 `STORAGE_SIZE_MISMATCH` / `STORAGE_HASH_MISMATCH`。

说明：

1. 清单用于驱动后续的流式读取与 Range 读。
2. 如果清单已存在且哈希相同，会复用已有清单。

成功响应 `data`：

```json
{
  "key": "video/demo.mp4",
  "url": "http://localhost:8080/file/public/video/demo.mp4"
}
```

### 4.8 查询分片（ListMultipartParts）

`GET /file/{bucket}/{key}?uploadId=<uploadId>&parts=1`

可选参数：

1. `detail=1`：返回 `partHash`，便于断点续传或秒传判断。

请求头：

1. `X-Write-Token: <token>`

成功响应 `data`：

```json
{
  "uploadId": "<uuid>",
  "bucket": "public",
  "key": "video/demo.mp4",
  "totalParts": 20,
  "totalSize": 2147483648,
  "uploadedParts": 6,
  "uploadedSize": 629145600,
  "parts": [
    { "partNumber": 1, "size": 104857600, "partHash": "<sha256>" },
    { "partNumber": 2, "size": 104857600, "partHash": "<sha256>" }
  ]
}
```

状态码：

1. `200` 成功
2. `404` 上传任务不存在或已过期（`STORAGE_UPLOAD_NOT_FOUND`）

### 4.9 下载对象（GetObject）

`GET /file/{bucket}/{key}`

行为：

1. 无 `Range` 时返回 `200` 全量内容。
2. 有 `Range` 时返回 `206` 分段内容。
3. 始终返回 `Accept-Ranges: bytes`。

说明：

1. manifest 类型对象按清单分片顺序拼接输出。
2. file 类型对象直接读取物理文件。

私有对象需追加：

1. `expires`
2. `sign`

### 4.10 元数据查询

1. `GET /file/{bucket}/{key}?meta=1`：返回 JSON 元数据。
2. `HEAD /file/{bucket}/{key}`：返回对象头信息。

`HEAD` 额外响应头：

1. `X-Object-Key`
2. `X-Object-Bucket`
3. `X-Object-Hash`
4. `X-Object-Created-At`

### 4.11 删除对象（DeleteObject）

`DELETE /file/{bucket}/{key}`

请求头：

1. `X-Write-Token: <token>`

说明：

1. 删除 bucket+key 元数据映射。
2. 若该物理文件或清单仍被其他 key 引用，不会删除物理文件或清单。

### 4.12 管理 GC（Admin GC）

`POST /api/storage/admin/gc`

请求头：

1. `Authorization: Bearer <accessToken>`

说明：

1. 仅管理员可调用。
2. 清理过期 multipart upload、`multipart_upload_part` 行、临时 upload 目录、无引用 part 文件、无引用 manifest、`object_part` 行。
3. 普通小文件 hash 文件不做 GC 全盘扫描；其无引用清理由删除/覆盖路径的引用计数和同 key 写入事务锁保证。
4. 当前 functional e2e 覆盖 ADMIN/USER 权限、过期 multipart 清理、孤儿 manifest 清理、保留 live multipart parts；stress 覆盖 `gc-with-residue-cleanup`；integrity runner 在 after-gc/after-stress 阶段严格检查 orphan manifest/part 文件为 0。

> **设计说明：为什么 GC 接口不使用 `/file/{bucket}/{key}` 风格？**
>
> GC 是一个**全局维护操作**，而非对象级别的 CRUD 操作。它扫描所有 bucket 下的过期分片上传、孤儿清单和孤儿分片文件，与单个 bucket/key 无关。
>
> 尤其关键的是，分片文件按内容哈希去重存储（`parts/{hash[0:2]}/{hash[2:4]}/{hash}`），天然跨 bucket 共享——`public` 桶和 `private` 桶的对象可能引用同一个分片文件。若将 GC 做成 bucket 级别（如 `POST /file/public/**?gc=1`），清理 bucket A 时可能误删仍被 bucket B 引用的分片，造成数据损坏。
>
> 因此 GC 保持独立的 `/api/storage/admin/gc` 路径 + ADMIN 角色鉴权，形式上与对象操作风格不一致，但这种不一致是**刻意设计**，目的是在概念层面明确区分"对象操作"与"系统维护"两类不同的职责边界。

> 普通对象文件的 orphan 防护不依赖 GC 扫描，而依赖写入路径的对象级事务锁和覆盖后的引用计数清理。这样可以避免 GC 与正在上传但尚未提交 `object_meta` 的事务竞争。

响应 `data`：

```json
{
  "expiredUploads": 3,
  "deletedPartFiles": 12,
  "deletedManifestFiles": 2,
  "deletedObjectPartRows": 4
}
```

## 5. 错误码与 HTTP 映射

| code | name                         | HTTP | 含义                   |
| ---- | ---------------------------- | ---- | ---------------------- |
| 2001 | STORAGE_OBJECT_NOT_FOUND     | 404  | 对象不存在             |
| 2002 | STORAGE_UPLOAD_INIT_FAILED   | 500  | 初始化分片任务失败     |
| 2003 | STORAGE_UPLOAD_NOT_FOUND     | 404  | 上传任务不存在或已过期 |
| 2004 | STORAGE_PART_INVALID         | 400  | 分片编号非法           |
| 2005 | STORAGE_MULTIPART_INCOMPLETE | 400  | 分片缺失或校验失败     |
| 2006 | STORAGE_SIZE_MISMATCH        | 400  | 总大小校验失败         |
| 2007 | STORAGE_HASH_MISMATCH        | 400  | 最终哈希校验失败       |
| 2008 | STORAGE_PART_TOO_SMALL       | 400  | 分片大小不足           |
| 2500 | STORAGE_IO_ERROR             | 500  | 本地存储读写异常       |
| 1007 | TOKEN_INVALID                | 401  | 写令牌或读签名无效     |
| 1008 | TOKEN_EXPIRED                | 401  | 写令牌或读签名过期     |

## 6. 配置项

`application.yaml` 相关配置：

```yaml
meow:
  credential:
    issuer: meow-credential
    key-id: credential-key-1
    private-key-pem: ${MEOW_CREDENTIAL_PRIVATE_KEY_PEM}
    private-key-passphrase: ${MEOW_CREDENTIAL_PRIVATE_KEY_PASSPHRASE}
    default-expire-seconds: 900
    min-expire-seconds: 30
    max-expire-seconds: 604800
    clock-skew-seconds: 5
  storage:
    datasource:
      url: jdbc:postgresql://localhost:5432/meow_storage
      username: postgres
      password: ""
    local:
      base-path: ./data/storage
      temp-path: ./data/temp
      token-secret: ReplaceThisWithAtLeast32CharsStorageTokenSecret
      write-token-expire-seconds: 900
      read-sign-expire-seconds: 300
      multipart-part-size: 104857600
      multipart-min-part-size: 104857600
      multipart-max-part-count: 10000
      gc-enabled: true
      gc-fixed-delay-seconds: 21600
      gc-initial-delay-seconds: 600
    auth:
      issuer: meow-credential
      audience: meow-oss
      jwks-url: http://auth.example.com/.well-known/jwks.json
      jwks-cache-seconds: 300
      clock-skew-seconds: 5
```

`meow.storage.auth.private-key-pem` / `MEOW_OSS_WRITE_TOKEN_PRIVATE_KEY_PEM` 已废弃。OSS 不再签发写令牌，新部署应使用 `meow.credential.private-key-pem` / `MEOW_CREDENTIAL_PRIVATE_KEY_PEM`。私有读 URL 仍使用 `meow.storage.local.token-secret` / `MEOW_STORAGE_TOKEN_SECRET`。

## 7. 快速自测（curl）

以下示例以 `bucket=public`、`key=docs/demo.txt` 为例。

### 7.1 先登录拿业务 accessToken

```bash
curl -X POST "http://localhost:8080/api/auth/login" \
   -H "Content-Type: application/json" \
   -d '{"account":"demo_user","password":"123456"}'
```

### 7.2 申请写令牌

```bash
curl -X POST "http://localhost:8080/file/public/docs/demo.txt?tokenWrite=1&expireSeconds=900" \
   -H "Authorization: Bearer <accessToken>"
```

### 7.3 上传对象

```bash
curl -X PUT "http://localhost:8080/file/public/docs/demo.txt" \
  -H "Authorization: Bearer <accessToken>" \
   -H "X-Write-Token: <writeToken>" \
   -F "file=@./demo.txt"
```

### 7.4 发起分片

```bash
curl -X POST "http://localhost:8080/file/public/video/demo.mp4?uploads=1&contentType=video/mp4&totalSize=123456&fileHash=<sha256>" \
  -H "Authorization: Bearer <accessToken>" \
   -H "X-Write-Token: <writeTokenForVideoKey>"
```

### 7.5 上传分片

```bash
curl -X PUT "http://localhost:8080/file/public/video/demo.mp4?uploadId=<uploadId>&partNumber=1" \
  -H "Authorization: Bearer <accessToken>" \
   -H "X-Write-Token: <writeTokenForVideoKey>" \
   -F "file=@./part-1.bin"
```

### 7.6 完成分片

```bash
curl -X POST "http://localhost:8080/file/public/video/demo.mp4?uploadId=<uploadId>&complete=1" \
  -H "Authorization: Bearer <accessToken>" \
   -H "X-Write-Token: <writeTokenForVideoKey>"
```

### 7.7 Range 下载

```bash
curl -H "Range: bytes=0-1023" "http://localhost:8080/file/public/video/demo.mp4"
```

### 7.8 私有对象读签名

```bash
curl -X POST "http://localhost:8080/file/private/video/secret.mp4?signRead=1&expireSeconds=300" \
   -H "Authorization: Bearer <accessToken>"
```

## 8. 实现文件索引

1. `backend/src/main/kotlin/com/meow/oss/controller/StorageController.kt`
2. `backend/src/main/kotlin/com/meow/oss/service/StorageService.kt`
3. `backend/src/main/kotlin/com/meow/oss/service/impl/LocalStorageServiceImpl.kt`
4. `backend/src/main/kotlin/com/meow/oss/config/StorageProperties.kt`
5. `backend/src/main/kotlin/com/meow/oss/config/StorageDataSourceConfig.kt`
6. `backend/src/main/kotlin/com/meow/oss/mapper/ObjectMetaDataMapper.kt`
7. `backend/src/main/kotlin/com/meow/oss/mapper/MultipartUploadMapper.kt`
8. `backend/src/main/kotlin/com/meow/oss/mapper/ObjectPartMapper.kt`
9. `backend/src/main/resources/sql/schema-storage.sql`

## 9. 维护约定

1. 接口行为变更后，必须同步更新本 README。
2. 新增错误码后，必须同步更新 `ErrorCode` 与 `GlobalExceptionHandler` 映射。
3. 任何绕过分片校验或写令牌校验的改动，必须附带安全评审说明。

## 10. 未来可以增强的地方（ai建议）

1. oss鉴权增强：

- 支持更细粒度的 bucket/key 前缀范围与可写操作集合。
