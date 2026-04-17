# Meow OSS 模块说明

本文档面向后端开发者与前端开发者，覆盖对象存储模块（OSS）的完整设计、实现、接口契约与扩展流程。

## 0. 理念、架构与功能概览

### 0.1 设计理念

1. 业务分层清晰：Controller 只处理 HTTP 语义，Service 只处理存储业务，Mapper 只处理持久化。
2. 小文件与大文件并行支持：既支持一次性上传，也支持分片上传。
3. 前端可直连播放：对象读取接口支持 `Range`，满足视频拖拽和断点读取。
4. 安全和可观测：写操作默认受 JWT 保护，读取接口按业务放行；错误码有统一语义。
5. 可演进：`StorageService` 作为抽象接口，后续可扩展到 MinIO、S3 等实现。

### 0.2 模块架构

请求主链路：

`HTTP Request -> StorageController -> StorageService(LocalStorageServiceImpl) -> Mapper(MyBatis) -> DB + Local FS`

模块边界：

1. 控制层：`/api/storage/**`，负责参数接收、响应封装、HTTP 头处理。
2. 服务层：核心对象存储逻辑（写盘、合并、哈希、清理、状态流转）。
3. 持久层：记录对象元数据与分片任务状态。
4. 配置层：读取存储目录配置。
5. 联动模块：统一异常处理、安全放行、数据库 schema、测试基建。

### 0.3 当前已实现功能

1. 对象上传（multipart/raw bytes）。
2. 对象读取（支持全量与 Range 分段读取）。
3. 对象删除。
4. 对象元数据查询（GET/HEAD）。
5. 分片上传全流程（初始化、上传分片、完成合并）。
6. 分片级 SHA-256 完整性校验。
7. 本地存储目录隔离（正式环境与测试环境）。

### 0.4 对前端暴露接口总览

| 分类         | Method | Path                                                | 鉴权 | 说明                   |
| ------------ | ------ | --------------------------------------------------- | ---- | ---------------------- |
| 小文件上传   | POST   | /api/storage/objects                                | 需要 | 上传对象，返回 key/url |
| 读取对象     | GET    | /api/storage/objects/{key}                          | 公开 | 返回文件流，支持 Range |
| 删除对象     | DELETE | /api/storage/objects/{key}                          | 需要 | 删除文件和元数据       |
| 查询元数据   | GET    | /api/storage/meta/{key}                             | 需要 | 返回 size/hash/mime 等 |
| 查询元数据头 | HEAD   | /api/storage/meta/{key}                             | 需要 | 返回 header 元信息     |
| 初始化分片   | POST   | /api/storage/multipart                              | 需要 | 创建 uploadId          |
| 上传分片     | PUT    | /api/storage/multipart/{uploadId}/part/{partNumber} | 需要 | 上传单个分片           |
| 完成分片     | POST   | /api/storage/multipart/{uploadId}/complete          | 需要 | 合并分片并返回 key/url |

### 0.5 前端最简使用方式

1. 小文件：直接 `POST /api/storage/objects`，拿到 `key` 后保存业务数据中的引用。
2. 视频大文件：`initiate -> uploadPart(n) -> complete` 三段式。
3. 播放视频：`<video src="/api/storage/objects/{key}">`，浏览器会自动发起 Range 请求。

## 1. 文件与接口详细定义

本节列出当前 OSS 相关实现文件及作用。

### 1.1 OSS 模块内文件

1. [server/src/main/kotlin/com/meow/oss/config/StorageProperties.kt](server/src/main/kotlin/com/meow/oss/config/StorageProperties.kt)
   作用：读取 `meow.storage.local.base-path` 与 `temp-path`。

2. [server/src/main/kotlin/com/meow/oss/controller/StorageController.kt](server/src/main/kotlin/com/meow/oss/controller/StorageController.kt)
   作用：对外 REST 接口入口，处理上传参数解析、Range 响应头、返回 `ApiResponse`。

3. [server/src/main/kotlin/com/meow/oss/service/StorageService.kt](server/src/main/kotlin/com/meow/oss/service/StorageService.kt)
   作用：存储能力抽象接口，定义 put/get/meta/delete 与 multipart 流程。

4. [server/src/main/kotlin/com/meow/oss/service/impl/LocalStorageServiceImpl.kt](server/src/main/kotlin/com/meow/oss/service/impl/LocalStorageServiceImpl.kt)
   作用：本地文件系统实现。
   关键职责：
5. 写盘并计算文件哈希。
6. 生成对象 key（UUID + 安全扩展名）。
7. 分片落地与分片哈希文件生成。
8. 合并前逐分片校验 `.sha256`。
9. 合并成功后持久化元数据并更新任务状态。
10. 清理临时目录。

11. [server/src/main/kotlin/com/meow/oss/mapper/ObjectMetaDataMapper.kt](server/src/main/kotlin/com/meow/oss/mapper/ObjectMetaDataMapper.kt)
    作用：`object_meta` 表 CRUD。

12. [server/src/main/kotlin/com/meow/oss/mapper/MultipartUploadMapper.kt](server/src/main/kotlin/com/meow/oss/mapper/MultipartUploadMapper.kt)
    作用：`multipart_upload` 表 CRUD 与状态更新。

13. [server/src/main/kotlin/com/meow/oss/entity/ObjectMetaData.kt](server/src/main/kotlin/com/meow/oss/entity/ObjectMetaData.kt)
    作用：对象元数据实体。

14. [server/src/main/kotlin/com/meow/oss/entity/MultipartUpload.kt](server/src/main/kotlin/com/meow/oss/entity/MultipartUpload.kt)
    作用：分片上传任务实体。

15. [server/src/main/kotlin/com/meow/oss/dto/request/InitiateMultipartRequest.kt](server/src/main/kotlin/com/meow/oss/dto/request/InitiateMultipartRequest.kt)
    作用：初始化分片请求 DTO，含 Bean Validation 约束。

16. [server/src/main/kotlin/com/meow/oss/dto/response/StorageUploadResponse.kt](server/src/main/kotlin/com/meow/oss/dto/response/StorageUploadResponse.kt)
    作用：上传/完成分片响应，返回 `key` 和 `url`。

17. [server/src/main/kotlin/com/meow/oss/dto/response/InitiateMultipartResponse.kt](server/src/main/kotlin/com/meow/oss/dto/response/InitiateMultipartResponse.kt)
    作用：初始化分片响应，返回 `uploadId`。

18. [server/src/main/kotlin/com/meow/oss/dto/response/ObjectMetaResponse.kt](server/src/main/kotlin/com/meow/oss/dto/response/ObjectMetaResponse.kt)
    作用：元数据响应 DTO，返回大小、哈希、MIME、创建时间等。

19. [server/src/main/kotlin/com/meow/oss/docs/devlog.md](server/src/main/kotlin/com/meow/oss/docs/devlog.md)
    作用：开发过程记录与历史变更说明。

### 1.2 与 OSS 联动的后端文件

1. [server/src/main/kotlin/com/meow/MeowApplication.kt](server/src/main/kotlin/com/meow/MeowApplication.kt)
   作用：`@MapperScan` 纳入 `com.meow.oss.mapper`，确保 Mapper 注入生效。

2. [server/src/main/kotlin/com/meow/config/SecurityConfig.kt](server/src/main/kotlin/com/meow/config/SecurityConfig.kt)
   作用：放行 `GET /api/storage/objects/**`，保证浏览器直连多媒体资源。

3. [server/src/main/kotlin/com/meow/common/exception/ErrorCode.kt](server/src/main/kotlin/com/meow/common/exception/ErrorCode.kt)
   作用：定义 OSS 业务错误码（2001~2500）。

4. [server/src/main/kotlin/com/meow/common/exception/GlobalExceptionHandler.kt](server/src/main/kotlin/com/meow/common/exception/GlobalExceptionHandler.kt)
   作用：将 OSS 业务码映射到 HTTP 状态码（404/400/500）。

5. [server/src/main/resources/application.yaml](server/src/main/resources/application.yaml)
   作用：正式环境上传大小限制与存储路径配置。

6. [server/src/main/resources/sql/schema.sql](server/src/main/resources/sql/schema.sql)
   作用：定义 `object_meta` 与 `multipart_upload` 表。

7. [server/src/test/resources/application-test.yaml](server/src/test/resources/application-test.yaml)
   作用：测试环境独立存储目录，避免污染开发数据。

8. [server/src/test/resources/sql/schema-test.sql](server/src/test/resources/sql/schema-test.sql)
   作用：测试环境 schema。

9. [server/src/test/resources/sql/cleanup.sql](server/src/test/resources/sql/cleanup.sql)
   作用：测试前后数据清理。

10. [server/src/test/kotlin/com/meow/oss/integration/StorageIntegrationTest.kt](server/src/test/kotlin/com/meow/oss/integration/StorageIntegrationTest.kt)
    作用：端到端集成测试（上传、Range、分片、校验失败）。

11. [server/src/test/kotlin/com/meow/oss/controller/StorageControllerTest.kt](server/src/test/kotlin/com/meow/oss/controller/StorageControllerTest.kt)
    作用：控制器契约测试（参数校验、响应结构、状态码）。

## 2. 前端必须掌握的接口与数据契约

### 2.1 通用响应模型

所有 JSON 接口统一返回 `ApiResponse<T>`：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

语义：

1. `code = 0` 代表成功。
2. `code != 0` 代表业务失败，具体见错误码表。
3. HTTP 状态码与 `code` 双层表达：先看 HTTP，再看业务 `code`。

### 2.2 鉴权规则（前端必须知道）

1. 公开访问：`GET /api/storage/objects/{key}`。
2. 其余 OSS 接口默认需要 `Authorization: Bearer <accessToken>`。

### 2.3 接口契约详情

#### A. POST /api/storage/objects

用途：上传小文件。

请求方式：

1. `multipart/form-data`：字段名 `file`。
2. `raw bytes`：请求体为二进制，必须附带查询参数 `originalFilename`。

成功响应 `data`：

```json
{
  "key": "<uuid>.<ext>",
  "url": "http://host/api/storage/objects/<key>"
}
```

#### B. GET /api/storage/objects/{key}

用途：下载/播放对象。

行为：

1. 无 `Range`：200 + 全量文件流。
2. 有 `Range`：206 + 分段流。
3. 始终返回 `Accept-Ranges: bytes`。

关键响应头：

1. `Content-Type`：根据元数据或探测值返回。
2. `Content-Range`：分段时返回。

#### C. DELETE /api/storage/objects/{key}

用途：删除对象（物理文件 + 元数据）。

#### D. GET /api/storage/meta/{key}

用途：获取元数据。

成功响应 `data`：

```json
{
  "key": "...",
  "size": 12345,
  "mimeType": "video/mp4",
  "fileHash": "sha256...",
  "createdAt": "2026-04-17T17:00:00",
  "url": "http://host/api/storage/objects/..."
}
```

#### E. HEAD /api/storage/meta/{key}

用途：仅取元信息头，不取 body。

自定义响应头：

1. `X-Object-Key`
2. `X-Object-Hash`
3. `X-Object-Created-At`

#### F. POST /api/storage/multipart

用途：初始化分片任务。

请求体：

```json
{
  "originalFilename": "demo-video.mp4",
  "contentType": "video/mp4"
}
```

响应：

```json
{
  "uploadId": "123"
}
```

注意：`uploadId` 当前为数据库自增 ID 的字符串形式。

#### G. PUT /api/storage/multipart/{uploadId}/part/{partNumber}

用途：上传单个分片。

请求：

1. 推荐 `multipart/form-data` 字段 `file`。
2. 也支持 raw bytes。
3. `partNumber` 必须大于 0。

#### H. POST /api/storage/multipart/{uploadId}/complete

用途：完成分片上传并合并。

行为：

1. 按 `partNumber` 顺序合并。
2. 合并前逐片校验 `.sha256`。
3. 失败返回 `STORAGE_MULTIPART_INCOMPLETE`（HTTP 400）。
4. 成功后返回 `StorageUploadResponse`。

### 2.4 OSS 相关错误码契约

| code | name                         | HTTP | 含义                     |
| ---- | ---------------------------- | ---- | ------------------------ |
| 2001 | STORAGE_OBJECT_NOT_FOUND     | 404  | 对象不存在               |
| 2002 | STORAGE_UPLOAD_INIT_FAILED   | 500  | 分片任务初始化失败       |
| 2003 | STORAGE_UPLOAD_NOT_FOUND     | 404  | 上传任务不存在或状态异常 |
| 2004 | STORAGE_PART_INVALID         | 400  | 分片编号非法             |
| 2005 | STORAGE_MULTIPART_INCOMPLETE | 400  | 分片缺失/校验失败        |
| 2500 | STORAGE_IO_ERROR             | 500  | 本地 IO 异常             |

### 2.5 前端接入建议

1. 上传分片建议固定大小（例如 5MB）并严格递增 `partNumber`。
2. 播放用 `url` 或 `key` 拼接的对象地址即可，浏览器自动处理 Range。
3. 对于失败请求，优先按 `code` 做业务分支，而不是只看 `message`。

## 3. 未来扩展时必须遵守的流程与约定

### 3.1 开发流程（必走）

1. 先定义契约：先写 DTO 与错误码，再写 Controller。
2. 再写业务：先补 `StorageService` 接口，再补实现类。
3. 再补持久化：新增实体、Mapper、schema。
4. 再补联动：安全白名单、异常映射、配置项。
5. 最后补测试：先 Controller 契约测试，再 Integration 全流程测试。

### 3.2 接口演进约定

1. 不随意变更已有字段名（`key/url/uploadId`）。
2. 新字段优先“向后兼容追加”，避免删除旧字段。
3. 业务语义变化必须同步更新本 README 的契约章节。

### 3.3 错误码约定

1. OSS 领域错误码保持在 2xxx 区间。
2. 新增错误码必须同步：
   1. `ErrorCode.kt`
   2. `GlobalExceptionHandler.resolveHttpStatus`
   3. 本文档错误码表

### 3.4 存储实现约定

1. `StorageService` 不泄漏 HTTP 对象（如 `HttpServletRequest`）。
2. 所有写盘逻辑必须保证异常时可回滚（至少清理临时文件）。
3. 分片完整性校验不可绕过；若策略调整必须有明确替代机制。
4. 对象 key 生成必须保持安全扩展名过滤。

### 3.5 安全约定

1. 默认只有读取对象可公开，新增公开接口必须有明确业务理由。
2. 新增写操作接口默认要求认证。

### 3.6 数据库与迁移约定

1. 新增/修改表结构时，必须同时更新：
   1. `schema.sql`
   2. `schema-test.sql`
   3. `cleanup.sql`（若新增表有测试数据）

### 3.7 测试约定

1. 控制器测试：验证参数校验、状态码、返回体结构。
2. 集成测试：验证文件系统 + DB + 安全 + 异常链路。
3. 涉及文件系统测试必须使用测试目录并在前后清理。

### 3.8 提交流程建议

1. 提交拆分：测试与实现分开提交。
2. 提交信息：使用 `feat/fix/test/build/docs` 前缀，正文写清影响范围。
3. 提交前至少执行：
   1. `-Dtest=StorageControllerTest test`
   2. `-Dtest=StorageIntegrationTest test`

## 4. 快速自测示例（curl）

### 4.1 简单上传

```bash
curl -X POST "http://localhost:8080/api/storage/objects" \
	-H "Authorization: Bearer <accessToken>" \
	-F "file=@./demo.txt"
```

### 4.2 初始化分片

```bash
curl -X POST "http://localhost:8080/api/storage/multipart" \
	-H "Authorization: Bearer <accessToken>" \
	-H "Content-Type: application/json" \
	-d '{"originalFilename":"demo.mp4","contentType":"video/mp4"}'
```

### 4.3 上传分片

```bash
curl -X PUT "http://localhost:8080/api/storage/multipart/<uploadId>/part/1" \
	-H "Authorization: Bearer <accessToken>" \
	-F "file=@./part-1.bin"
```

### 4.4 完成分片

```bash
curl -X POST "http://localhost:8080/api/storage/multipart/<uploadId>/complete" \
	-H "Authorization: Bearer <accessToken>"
```

### 4.5 Range 读取

```bash
curl -H "Range: bytes=0-1023" "http://localhost:8080/api/storage/objects/<key>"
```
