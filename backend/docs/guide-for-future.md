```text
docs/p3/API主服务接入OSS与Credential指南.md
```

---

# Meow 后端：API 主服务接入 OSS 与 Credential 指南

## 1. 项目背景

Meow 后端当前是 Kotlin + Spring Boot + Maven + MyBatis + PostgreSQL 项目。现阶段已经存在几个核心模块：

```text
auth / security：
  用户注册、登录、刷新 token、用户 JWT 校验。

oss：
  对象存储模块。
  当前使用本地文件系统 + storage 数据库实现。
  支持 public/private bucket、小文件上传、Range 读取、multipart upload、manifest、delete、GC、dedupe、e2e/stress 测试。

credential：
  后端内部资源凭据签发模块。
  负责加载 RSA 私钥、管理 kid、签发 RS256 resource credential。
```

P2/P3 架构方向是：

```text
前端
  -> API 主服务 /api/**
  -> auth / tutorial / resource / media / credential / oss / 数据访问网关
```

也就是说，**前端最终不应该直接理解 OSS 的 bucket/key 权限模型**，而是通过 API 主服务申请上传会话、资源读取 URL、资源删除等业务接口。

P3 API 文档当前也已经明确：`credential` 是后端内部资源凭据签发基础设施，不直接新增前端公开 API；前端仍通过 Resource API 申请上传会话，API 主服务在完成用户身份、业务权限、资源用途、bucket/key 审查后，内部调用 credential 签发短期资源访问凭据。

---

## 2. 当前 credential 分支修复后的真实状态

### 2.1 credential 模块当前职责

`credential` 现在是一个内部 Spring Service，不是 HTTP API。

它负责：

```text
1. 加载 credential RSA 私钥。
2. 支持未加密 PKCS#8 私钥。
3. 支持 passphrase 保护的加密 PKCS#8 私钥。
4. 管理签名 kid。
5. 在业务模块已经确认资源范围合法之后，签发短期 RS256 resource credential。
```

它不负责：

```text
1. 用户注册、登录、刷新、登出。
2. 替代 auth / JwtTokenProvider。
3. 判断用户是否有业务权限。
4. 判断某个 bucket/key/purpose 是否符合业务流程。
5. private read URL 签名。
6. 暴露 HTTP API。
```

credential 文档已经明确写明这些边界，并明确旧的 `tokenWrite/signRead` 通用签发入口已删除。

### 2.2 CredentialService 当前接口

当前内部接口是：

```kotlin
interface CredentialService {
    fun issueResourceCredential(
        request: IssueResourceCredentialRequest
    ): SignedCredentialResponse
}
```

当前 token claim 主要包括：

```json
{
  "iss": "meow-credential",
  "sub": "user:123",
  "jti": "uuid",
  "aud": "meow-oss",
  "action": "oss:PutObject",
  "bucket": "public",
  "key": "video/source.mp4",
  "purpose": "upload_source_video",
  "iat": 1760000000,
  "exp": 1760000900
}
```

当前 allowlist：

```text
action:
  oss:PutObject
  oss:DeleteObject

audience:
  meow-oss

purpose:
  upload_source_video
  upload_cover
  media_output_write
  e2e_oss_put
  e2e_oss_delete
```

`CredentialServiceImpl` 已经添加 `jti`，并对 action、audience、purpose 做 allowlist 校验。

---

## 3. 当前 OSS 模块边界

### 3.1 OSS 是 data plane

OSS 现在只负责对象存储数据面：

```text
1. 接收对象上传、下载、删除、分片上传、GC 请求。
2. 验证 X-Write-Token。
3. 验证 private read HMAC sign。
4. 检查 token/sign 是否匹配当前 bucket/key/action。
5. 执行本地文件系统和 storage 数据库操作。
```

OSS 不再负责：

```text
1. 签发 write token。
2. 签发 private read URL。
3. 调用 CredentialService。
4. 判断用户是否拥有某个业务资源。
5. 保存教程、评论、学习记录等业务语义。
```

OSS README 已经将其定义为 object-storage data plane，并明确不再提供 generic signing endpoint。

### 3.2 已删除的旧接口

以下接口已经删除：

```http
POST /file/{bucket}/{key}?tokenWrite=1
POST /file/{bucket}/{key}?signRead=1
```

也就是说，外部调用者不能再通过 OSS 指定任意 `bucket/key` 换取 token 或 read sign。

### 3.3 当前 OSS 数据面接口

当前 OSS 仍保留底层数据面接口：

```text
PUT    /file/{bucket}/{key}
POST   /file/{bucket}/{key}?uploads=1
PUT    /file/{bucket}/{key}?uploadId=...&partNumber=...
POST   /file/{bucket}/{key}?uploadId=...&complete=1
GET    /file/{bucket}/{key}?uploadId=...&parts=1
GET    /file/{bucket}/{key}
HEAD   /file/{bucket}/{key}
GET    /file/{bucket}/{key}?meta=1
DELETE /file/{bucket}/{key}
```

写操作要求：

```text
Authorization: Bearer <user access token>
X-Write-Token: <resource credential>
```

其中：

```text
PUT / multipart 相关写操作：
  expectedAction = oss:PutObject

DELETE:
  expectedAction = oss:DeleteObject
```

`OssWriteTokenVerifier` 当前会校验 issuer、audience、signature、expiration、action、bucket、key。它已经支持 expectedAction，因此 `oss:PutObject` 不能用于 DELETE，`oss:DeleteObject` 不能用于上传。

---

## 4. 当前 private read URL 机制

private read 不属于 credential。

当前机制是：

```text
GET /file/private/{key}?expires=<epochSecond>&sign=<hmac>
```

OSS 使用内部 `PrivateReadUrlSigner` 验证：

```text
payload = "r:{bucket}:{key}:{expires}"
sign = HMAC-SHA256(MEOW_STORAGE_TOKEN_SECRET, payload)
```

`PrivateReadUrlSigner` 是内部 Spring Bean，提供 `createSignature(...)` 和 `verifySignature(...)`，但没有 HTTP 签发入口。

未来 API 主服务应在完成业务授权后调用它生成 private read URL，而不是让前端直接请求 OSS 生成 sign。

---

## 5. 当前测试状态与测试思想

当前 e2e 测试路径是：

```text
Python HTTP 客户端
  -> 真实 Spring Boot 进程
  -> 真实 PostgreSQL
  -> 真实文件系统
```

e2e 已经不再调用 `tokenWrite` / `signRead` HTTP 入口，而是在脚本本地生成：

```text
1. HS256 用户 access token
2. RS256 write/delete resource credential
3. private read HMAC sign
```

e2e README 已经明确这一点。

当前相关测试覆盖：

```text
1. tokenWrite/signRead 旧入口不可用。
2. PutObject token 不能 Delete。
3. DeleteObject token 不能 Put。
4. wrong bucket/key/audience/issuer/expired token 会被拒绝。
5. JWKS force refresh。
6. JWKS TTL clamp。
7. private read sign 的 key/expires/sign 篡改检测。
8. GC、multipart、dedupe、persistence、stress。
```

---

## 6. 当前遗留限制

### 6.1 purpose allowlist 是硬编码的

现在 `CredentialServiceImpl` 里硬编码了：

```text
upload_source_video
upload_cover
media_output_write
e2e_oss_put
e2e_oss_delete
```

这符合“收窄 credential 能力”的目标。

但未来接 API 主服务 / Media 时，如果出现新用途，需要同步扩展，例如：

```text
tutorial_attachment_upload
avatar_upload
media_hls_output
media_subtitle_output
resource_delete
```

建议后续将 allowlist 从硬编码迁移到配置，或者用 enum 集中管理。

### 6.2 测试 helper 命名略误导

`StorageIntegrationTestSupport.createWriteToken(accessToken, ...)` 中的 `accessToken` 参数当前没有实际参与 credential 签发，只是历史测试辅助参数。

后续可重命名为：

```kotlin
createResourceCredential(bucket, key, action)
```

不影响当前功能。

### 6.3 GlobalExceptionHandler 当前将参数条件不满足映射为 404

现在 `UnsatisfiedServletRequestParameterException` 被全局映射成 404。这样旧 `?tokenWrite` / `?signRead` 表现为“不存在”。

短期可以接受。未来 API 主服务接口增多后，如果某些接口参数缺失更适合返回 400，可以进一步细化。

---

# 7. 为什么先修 credential/OSS 边界，再接 API 主服务

如果保留旧结构：

```text
前端 / 用户
  -> /file/{bucket}/{key}?tokenWrite
  -> OSS Controller
  -> CredentialService
  -> 获得 write token
```

那么未来 API 主服务接入时，还要废弃这条错误通路，而且其他模块可能已经依赖它。

现在修复后的结构是：

```text
前端 / 用户
  -> 不能直接向 OSS 申请 token/sign

未来：
前端
  -> /api/resources/upload-sessions
  -> API 主服务做用户身份、业务权限、资源用途、bucket/key 审查
  -> CredentialService 签发 token
  -> 前端携带 token 上传 OSS
```

这为 API 主服务接入提前铺好了正确边界。

当前 credential 分支合并后，系统处于合理过渡态：

```text
CredentialService：
  能签发资源凭据，但只作为内部 service。

OSS：
  只验 token/sign，只执行对象操作。

e2e：
  脚本直接生成测试 token/sign，验证 OSS 数据面。
```

---

# 8. API 主服务接入目标

未来 API 主服务要承担：

```text
1. 前端 HTTP 统一入口。
2. 用户 access token 校验。
3. 业务权限判断。
4. 业务资源表维护。
5. bucket/key 生成与限制。
6. upload session 创建与状态管理。
7. 调用 CredentialService 签发上传/删除凭据。
8. 调用 PrivateReadUrlSigner 生成 private read URL。
9. 对外隐藏 OSS bucket/key 权限细节。
```

前端最终主要使用：

```text
/api/resources/**
/api/videos/**
/api/tutorials/**
```

而不是直接依赖：

```text
/file/{bucket}/{key}
```

P3 API 文档已经约束“前端所有 HTTP 请求统一访问 `/api/**`”，API 主服务负责鉴权、参数校验、资源归属校验、业务记录创建与权限判断，并在资源上传场景中通过内部 `CredentialService` 签发短期资源访问凭据。

---

# 9. API 主服务接入推荐里程碑

## 里程碑 1：Resource API 最小闭环

目标：实现最小资源上传闭环，支持前端上传封面、小附件等 MVP-A 小文件。

新增或实现：

```http
POST /api/resources/upload-sessions
PUT  /api/resources/upload-sessions/{uploadSessionId}/content
GET  /api/resources/{resourceId}
GET  /api/resources/{resourceId}/content
```

### 9.1.1 创建上传会话

推荐请求：

```http
POST /api/resources/upload-sessions
Authorization: Bearer <accessToken>
Content-Type: application/json
```

```json
{
  "type": "IMAGE",
  "filename": "cover.png",
  "mimeType": "image/png",
  "size": 204800,
  "purpose": "upload_cover",
  "ownerType": "TUTORIAL",
  "ownerId": 1001
}
```

API 主服务需要做：

```text
1. 校验用户 access token。
2. 校验用户是否能给 ownerType/ownerId 上传资源。
3. 校验 type / mimeType / size / purpose。
4. 生成 resourceId。
5. 生成 bucket/key。
6. 创建 resource 记录。
7. 创建 upload session 记录。
8. 调 CredentialService 签发 oss:PutObject token。
9. 返回 uploadUrl、credential、expiresAt。
```

推荐响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "resourceId": 9001,
    "uploadSessionId": "us_abc",
    "bucket": "public",
    "objectKey": "resources/9001/original/cover.png",
    "uploadUrl": "/file/public/resources/9001/original/cover.png",
    "credential": "<rs256-resource-token>",
    "credentialExpiresAt": 1760000900,
    "method": "PUT"
  }
}
```

注意：

```text
bucket/objectKey 可以返回给前端用于直传，但不能让前端自由指定。
credential 必须由 API 主服务内部调用 CredentialService 签发。
```

---

## 里程碑 2：上传内容代理或直传

这里有两种实现方式。

### 方案 A：API 主服务代理上传

前端调用：

```http
PUT /api/resources/upload-sessions/{uploadSessionId}/content
Authorization: Bearer <accessToken>
Content-Type: image/png
```

API 主服务内部：

```text
1. 根据 uploadSessionId 查 upload session。
2. 校验 session 属于当前用户或当前业务上下文。
3. 校验 session 未过期、未完成。
4. 校验 Content-Length / Content-Type。
5. 生成或复用 oss:PutObject credential。
6. 内部调用 StorageService.putObject(...) 或转发到 OSS 数据面。
7. 更新 resource 状态为 AVAILABLE。
8. 返回 resource 元数据。
```

优点：

```text
前端不直接碰 /file/**
权限集中
MVP-A 联调简单
```

缺点：

```text
大文件会经过 API 主服务，占用带宽和线程/连接资源
```

### 方案 B：API 主服务签发，前端直传 OSS 数据面

前端先调用：

```http
POST /api/resources/upload-sessions
```

拿到：

```json
{
  "uploadUrl": "/file/public/resources/9001/original/cover.png",
  "credential": "<token>"
}
```

然后前端直传：

```http
PUT /file/public/resources/9001/original/cover.png
Authorization: Bearer <accessToken>
X-Write-Token: <credential>
Content-Type: image/png
```

优点：

```text
文件流不压 API 主服务
更接近未来 OSS 独立进程
```

缺点：

```text
前端会接触 /file/** 数据面 URL
需要明确：前端只能使用 API 主服务返回的 uploadUrl/credential，不能自由构造 bucket/key
```

现阶段建议：

```text
MVP-A：优先方案 A，统一 /api/**
MVP-B / P3：支持方案 B 或大文件直传优化
```

---

## 里程碑 3：资源元数据

实现：

```http
GET /api/resources/{resourceId}
```

API 主服务做：

```text
1. 校验用户是否能看这个 resource。
2. 查业务 resource 表。
3. 必要时查 OSS object meta。
4. 返回资源业务元数据。
```

响应示例：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 9001,
    "type": "IMAGE",
    "filename": "cover.png",
    "mimeType": "image/png",
    "size": 204800,
    "visibility": "PUBLIC",
    "status": "AVAILABLE",
    "ownerType": "TUTORIAL",
    "ownerId": 1001,
    "createdAt": "2026-05-16T12:00:00"
  }
}
```

注意：

```text
资源表是业务库的一部分。
OSS object_meta 是 storage 库的一部分。
不要让业务模块直接跨库乱 join。
如需复杂聚合，后续通过数据访问网关处理。
```

---

## 里程碑 4：资源内容读取

实现：

```http
GET /api/resources/{resourceId}/content
```

### public 小文件

API 主服务可以：

```text
1. 校验 resource 存在。
2. 校验 resource 是 PUBLIC 或当前用户有权限。
3. 内部读取 OSS。
4. 将流返回给前端。
```

### private 文件

API 主服务必须先做业务授权：

```text
1. 当前用户是否拥有资源。
2. 当前用户是否是教程作者。
3. 当前用户是否有学习/观看权限。
4. resource 是否处于 AVAILABLE。
```

然后有两种返回方式：

#### 方式 A：API 主服务代理流

```http
GET /api/resources/{resourceId}/content
```

直接返回文件流。

#### 方式 B：返回 signed URL

```http
POST /api/resources/{resourceId}/private-read-url
```

返回：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "url": "/file/private/resources/9001/original/source.mp4?expires=...&sign=...",
    "expiresAt": 1760000900
  }
}
```

内部调用：

```kotlin
privateReadUrlSigner.createSignature(bucket, key, expireSeconds)
```

注意：

```text
private read URL 不进入 credential。
它仍然是 OSS HMAC 机制。
但签发入口必须在 API 主服务授权之后。
```

---

## 里程碑 5：删除资源

实现：

```http
DELETE /api/resources/{resourceId}
```

API 主服务做：

```text
1. 校验当前用户是否有删除资源权限。
2. 将 resource 标记为 DELETED 或 PENDING_DELETE。
3. 删除 OSS 对象。
4. 更新 resource 状态。
```

### 同进程阶段推荐做法

当前 OSS 与 API 主服务大概率仍在同一个 Spring Boot 应用内，因此 API 主服务可以直接内部调用：

```kotlin
storageService.deleteObject(bucket, key)
```

这样不需要签 `oss:DeleteObject` token。

### OSS 独立进程阶段做法

如果未来 OSS 拆成独立进程，则 API 主服务需要：

```text
1. 调 CredentialService 签发 oss:DeleteObject token。
2. 调 OSS HTTP DELETE /file/{bucket}/{key}
3. 带 X-Write-Token。
```

也就是说，当前保留 `DELETE /file/** + oss:DeleteObject` 是为未来独立数据面保留能力。

---

## 里程碑 6：Media 接入

Media 需要的凭据类型可能包括：

```text
1. 读取源视频。
2. 写入转码输出。
3. 写入 HLS 分片。
4. 写入封面/缩略图。
5. 写入字幕或元数据。
```

当前 credential allowlist 已经有：

```text
media_output_write
```

但未来可能需要新增：

```text
media_source_read
media_hls_output
media_subtitle_output
media_thumbnail_output
```

注意：当前 credential 只支持：

```text
oss:PutObject
oss:DeleteObject
```

并不支持 `oss:GetObject`。

这是因为 private read 当前走 HMAC signed URL，而不是 credential JWT。如果 Media 作为后端内部模块需要读 private source，可以有三种方案：

```text
方案 A：Media 与 API 主服务同进程，内部直接调用 StorageService 读取。
方案 B：API 主服务给 Media 生成 private read signed URL。
方案 C：扩展 credential action，新增 oss:GetObject，并让 OSS GET 支持 resource credential。
```

当前建议：

```text
短期用 A 或 B。
不要急着引入 oss:GetObject。
等 OSS 独立进程或 Media 独立进程需求明确后再扩展。
```

---

# 10. 接入 API 主服务时需要注意的废弃接口与下沉服务

## 10.1 已废弃，不能恢复

```http
POST /file/{bucket}/{key}?tokenWrite=1
POST /file/{bucket}/{key}?signRead=1
```

这些不能为了前端联调方便而恢复。

正确做法是新增：

```http
POST /api/resources/upload-sessions
POST /api/resources/{resourceId}/private-read-url
```

## 10.2 下沉为内部服务的能力

### 写凭据签发

旧能力：

```text
OSS Controller -> createWriteToken
```

现在变成：

```text
API 主服务 / 业务模块 -> CredentialService.issueResourceCredential
```

### private read sign 签发

旧能力：

```text
OSS Controller -> createReadSignature
```

现在变成：

```text
API 主服务 / 业务模块 -> PrivateReadUrlSigner.createSignature
```

### 写 token 验证

现在属于：

```text
OSS data plane -> OssWriteTokenVerifier.verifyToken
```

API 主服务一般不需要自己验 OSS write token。

### 文件对象操作

当前仍属于：

```text
StorageService
```

API 主服务在同进程阶段可以直接调用 `StorageService`，未来 OSS 独立进程时再切到 `OssClient`。

---

# 11. 推荐数据模型

## 11.1 resources 表

建议业务库增加资源表：

```sql
resource (
  id bigint primary key,
  owner_type varchar,
  owner_id bigint,
  uploader_id bigint,
  type varchar,
  purpose varchar,
  visibility varchar,
  bucket_name varchar,
  object_key varchar,
  filename varchar,
  mime_type varchar,
  size bigint,
  file_hash varchar,
  status varchar,
  created_at timestamp,
  updated_at timestamp,
  deleted_at timestamp null
)
```

建议 status：

```text
PENDING_UPLOAD
UPLOADING
AVAILABLE
FAILED
DELETED
```

建议 visibility：

```text
PUBLIC
PRIVATE
```

## 11.2 upload_session 表

```sql
upload_session (
  id varchar primary key,
  resource_id bigint,
  user_id bigint,
  bucket_name varchar,
  object_key varchar,
  purpose varchar,
  expected_mime_type varchar,
  expected_size bigint,
  status varchar,
  expires_at timestamp,
  created_at timestamp,
  completed_at timestamp null
)
```

建议 status：

```text
CREATED
UPLOADING
COMPLETED
EXPIRED
CANCELLED
FAILED
```

---

# 12. API 主服务接入测试策略

## 12.1 单元测试

测试：

```text
ResourceService 生成 bucket/key 是否正确。
ResourceService 是否拒绝非法 purpose。
ResourceService 是否拒绝无权限 ownerId。
ResourceService 是否正确调用 CredentialService。
ResourceService 是否正确调用 PrivateReadUrlSigner。
```

使用 mock：

```text
CredentialService
StorageService / OssClient
PrivateReadUrlSigner
ResourceMapper
```

## 12.2 MockMvc / 集成测试

覆盖：

```text
1. 未登录不能创建 upload session。
2. 无权限不能给别人的 tutorial 上传资源。
3. 合法用户可以创建 upload session。
4. 返回的 credential 能用于 OSS PUT。
5. upload session 过期后不能上传或 complete。
6. private resource 未授权不能获取 content/private-read-url。
7. public resource 可以读取。
8. 删除资源需要权限。
```

## 12.3 OSS e2e 保持不变

OSS e2e 继续验证数据面：

```text
脚本本地生成 token/sign
真实 HTTP 调 /file/**
真实 PostgreSQL + 文件系统
```

不要把 API 主服务业务测试混进 OSS e2e。

## 12.4 新增 Resource API e2e

新增一套 API 主服务 e2e：

```text
登录/生成用户 token
创建 tutorial 或 seed tutorial
POST /api/resources/upload-sessions
PUT /api/resources/upload-sessions/{id}/content
GET /api/resources/{id}
GET /api/resources/{id}/content
DELETE /api/resources/{id}
```

如果选择前端直传 OSS，则 e2e 还要验证：

```text
API 返回的 credential 可以 PUT /file/**
用户自己伪造 bucket/key 的 token 不存在
用 credential 上传错误 key 会失败
```

---

# 13. API 主服务接入顺序建议

## Step 1：先定义 Resource 模块内部边界

新增：

```text
com.meow.resource.controller.ResourceController
com.meow.resource.service.ResourceService
com.meow.resource.mapper.ResourceMapper
com.meow.resource.mapper.UploadSessionMapper
com.meow.resource.dto.*
com.meow.resource.entity.Resource
com.meow.resource.entity.UploadSession
```

不要让 controller 直接调用 credential。

调用链：

```text
ResourceController
  -> ResourceService
  -> CredentialService / StorageService / PrivateReadUrlSigner / Mapper
```

## Step 2：实现 upload session 创建

先只支持：

```text
IMAGE
ATTACHMENT
```

不要一开始就做大视频和 multipart。

支持 purpose：

```text
upload_cover
upload_source_video
```

注意：如果新增 `tutorial_attachment_upload`，要先扩展 credential purpose allowlist。

## Step 3：实现 raw upload content

先做：

```text
PUT /api/resources/upload-sessions/{id}/content
```

内部调用 `StorageService.putObject(...)`，这样前端不直接碰 `/file/**`。

## Step 4：实现 resource meta

```text
GET /api/resources/{id}
```

返回业务资源信息。

## Step 5：实现 public content read

```text
GET /api/resources/{id}/content
```

MVP-A 可以先支持 public 小文件。

## Step 6：实现 private read URL

```text
POST /api/resources/{id}/private-read-url
```

内部调用 `PrivateReadUrlSigner.createSignature(...)`。

## Step 7：实现 delete

```text
DELETE /api/resources/{id}
```

同进程阶段直接调用 `StorageService.deleteObject(...)`。

## Step 8：再考虑大文件 / multipart / media

最后再接：

```text
视频源文件
Media 转码
HLS 输出
Range / 大文件代理
OSS 直传优化
```

---

# 14. 给下一次新对话的上下文摘要

可以直接复制下面这段作为新对话开头：

```text
项目：Meow 后端，Kotlin + Spring Boot + Maven + MyBatis + PostgreSQL。

当前状态：
1. auth/security 已有用户 JWT 登录体系，使用 JwtTokenProvider + HS256。
2. oss 模块已经实现本地对象存储，使用真实文件系统 + storage PostgreSQL，支持 PUT/GET/HEAD/meta/DELETE/multipart/manifest/GC/dedupe/range/e2e/stress。
3. credential 分支已经完成 resource credential 迁移：
   - credential 是内部 Spring Service，不暴露 HTTP API。
   - CredentialService 负责加载 passphrase-protected PKCS#8 RSA 私钥并签发 RS256 resource credential。
   - token 包含 iss/sub/jti/aud/action/bucket/key/purpose/iat/exp。
   - action allowlist: oss:PutObject, oss:DeleteObject。
   - audience allowlist: meow-oss。
   - purpose allowlist: upload_source_video, upload_cover, media_output_write, e2e_oss_put, e2e_oss_delete。
4. OSS 已经变成 data plane：
   - 不再提供 POST /file/**?tokenWrite。
   - 不再提供 POST /file/**?signRead。
   - 写操作只验证 X-Write-Token。
   - PUT/multipart 要求 oss:PutObject。
   - DELETE 要求 oss:DeleteObject。
   - private read 只验证 expires+sign。
5. PrivateReadUrlSigner 是 OSS 内部 HMAC signer/verifier，使用 MEOW_STORAGE_TOKEN_SECRET，不属于 credential，也不暴露 HTTP。
6. e2e 不再调用 tokenWrite/signRead，而是脚本本地生成 write/delete token 和 private read sign。
7. 当前还没有真正实现 API 主服务 / Resource API / Media 接入。

接下来的目标：
实现 API 主服务的 Resource API，让前端通过 /api/resources/** 申请上传会话、上传内容、读取资源、生成 private read URL、删除资源。API 主服务负责用户身份、业务权限、资源归属、bucket/key/purpose 审查，然后内部调用 CredentialService 或 PrivateReadUrlSigner。不要恢复 /file/**?tokenWrite 或 /file/**?signRead。
```

---

# 15. 给 Codex 的后续接入 prompt

后面开始做 API 主服务时，可以这样给 Codex：

```text
请在 Meow 后端基于当前 main/credential 合并后的状态，实现 Resource API 的第一阶段接入。

当前边界：
- credential 是内部服务，不暴露 HTTP。
- OSS 是 data plane，不签发 token/sign。
- 不允许恢复 /file/**?tokenWrite。
- 不允许恢复 /file/**?signRead。
- 前端应通过 /api/resources/** 与 API 主服务交互。

第一阶段目标：
1. 新增 resource 模块：
   - ResourceController
   - ResourceService
   - ResourceMapper
   - UploadSessionMapper
   - DTO/entity
2. 新增业务表：
   - resource
   - upload_session
3. 实现：
   - POST /api/resources/upload-sessions
   - PUT /api/resources/upload-sessions/{uploadSessionId}/content
   - GET /api/resources/{resourceId}
   - GET /api/resources/{resourceId}/content
4. 第一版只支持小文件 raw upload，不做 multipart。
5. 第一版支持 IMAGE/ATTACHMENT，视频源文件可保留接口但不承诺大文件能力。
6. 创建 upload session 时：
   - 校验用户登录。
   - 校验 purpose。
   - 生成 bucket/key。
   - 创建 resource 和 upload_session。
   - 调 CredentialService 签发 oss:PutObject token。
7. 上传 content 时：
   - 校验 uploadSession 属于当前用户。
   - 校验 session 未过期且未完成。
   - 校验 Content-Type / Content-Length。
   - 同进程阶段可以直接调用 StorageService.putObject。
   - 上传成功后更新 resource 状态为 AVAILABLE。
8. GET resource 返回业务元数据。
9. GET content 第一版只支持 public 小文件，private 可以先返回 501 或后续实现 private-read-url。
10. 不接 Media，不做 HLS，不做大文件 Range 代理。
11. 增加单元测试和 MockMvc 集成测试。
12. 保持原 OSS e2e 不变。

必须运行：
- ./mvnw test
- 可选：OSS e2e skip-stress，确认 OSS 数据面未被破坏。
```

---

# 16. 最终建议

下一步接 API 主服务时，最重要的是不要重新把“签发能力”放回 OSS Controller。

正确方向始终是：

```text
前端
  -> API 主服务：申请业务资源能力

API 主服务
  -> auth：确认用户是谁
  -> business/resource：确认用户能不能操作
  -> credential：签发短期 write/delete credential
  -> PrivateReadUrlSigner：生成 private read sign
  -> StorageService / OssClient：执行对象操作或返回可用 URL

OSS
  -> 只验证 token/sign
  -> 只执行对象存储
```

这样 credential、OSS、API 主服务三者的职责边界会比较干净，后续接 Media、拆独立 OSS 进程、做大文件直传都会更顺。
