# Meow Backend

## Credential / OSS 凭据迁移

Credential 模块说明：[src/main/kotlin/com/meow/credential/README.md](src/main/kotlin/com/meow/credential/README.md)

Credential 设计说明：[docs/credential.md](docs/credential.md)

迁移开发日志：[docs/devlog/2026-05-15-credential-resource-signing.md](docs/devlog/2026-05-15-credential-resource-signing.md)

Credential 是内部资源凭据签发模块，不是登录鉴权中心。它的运行机制是：业务模块先完成用户身份、业务权限、bucket/key/purpose 审查，然后调用 `CredentialService.issueResourceCredential(...)` 签发 RS256 JWT；OSS 写接口只接收 `X-Write-Token`，通过 JWKS 公钥验签，并检查 issuer、audience、signature、expiration、`action`、`bucket` 和 `key`。

使用约定：

1. 用户登录仍然使用 `auth` + `JwtTokenProvider`，算法是 HS256，密钥来自 `jwt.secret`。
2. OSS 写令牌的私钥签发已经迁移到 `credential`。
3. OSS 不再持有写令牌私钥，只通过 JWKS 公钥验签。
4. 私有读 URL 仍然由 OSS 使用 `MEOW_STORAGE_TOKEN_SECRET` 做 HMAC，不进入 credential。
5. 新签发配置使用 `MEOW_CREDENTIAL_*`。
6. 旧配置 `MEOW_OSS_WRITE_TOKEN_PRIVATE_KEY_PEM` / `MEOW_OSS_WRITE_TOKEN_KID` 仅作为兼容期回退，不推荐新部署使用。

本目录是 Meow 项目的后端服务（Spring Boot + Kotlin + MyBatis）。

## 1. 后端概览

后端当前提供两类核心能力：

1. 认证与用户基础能力（auth）
2. 对象存储能力（oss，本地文件系统 + 元数据数据库）

技术栈：

1. Spring Boot 3.3.x
2. Kotlin 2.2.x
3. MyBatis + PostgreSQL
4. 测试：JUnit 5 + MockMvc + H2(Test Profile)

## 2. 模块 README 索引

已存在的模块文档：

1. [OSS 模块说明](src/main/kotlin/com/meow/oss/README.md)
2. [Credential 模块说明](src/main/kotlin/com/meow/credential/README.md)
3. [Credential 设计说明](docs/credential.md)
4. [OSS 端到端测试说明](scripts/e2e/README.md)
5. [开发日志索引](docs/devlog.md)

当前尚未独立文档化的模块（建议后续补齐）：

1. `src/main/kotlin/com/meow/auth`
2. `src/main/kotlin/com/meow/security`
3. `src/main/kotlin/com/meow/common`

## 3. 前端需要知道的 API 与数据契约

以下内容面向前端联调，覆盖当前后端所有对外 API（auth/user/oss）。

### 3.1 通用响应结构

后端 JSON 响应统一为：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

约定：

1. `code = 0` 表示业务成功。
2. `code != 0` 表示业务失败，需结合 HTTP 状态码处理。

### 3.2 鉴权约定

1. 需要登录态的接口使用 `Authorization: Bearer <accessToken>`。
2. OSS 写操作额外需要 `X-Write-Token`。
3. OSS 私有读需要 `expires + sign` 查询参数。

### 3.3 Auth 模块 API 与数据契约

#### 3.3.1 注册

`POST /api/auth/register`

请求体：

```json
{
  "username": "demo_user",
  "nickname": "Demo",
  "email": "demo@example.com",
  "password": "123456"
}
```

字段约束：

1. `username`: 4-50
2. `nickname`: 2-50
3. `email`: 合法邮箱，最长 100
4. `password`: 6-20

成功响应：`data = null`

#### 3.3.2 登录

`POST /api/auth/login`

请求体：

```json
{
  "account": "demo_user",
  "password": "123456"
}
```

响应 `data`：

```json
{
  "accessToken": "...",
  "refreshToken": "...",
  "tokenType": "Bearer",
  "expiresIn": 1800,
  "user": {
    "id": 1,
    "username": "demo_user",
    "nickname": "Demo",
    "email": "demo@example.com",
    "avatarUrl": null,
    "role": "USER",
    "status": "ACTIVE",
    "level": 1,
    "createdAt": "2026-04-25T15:00:00"
  }
}
```

#### 3.3.3 刷新 token

`POST /api/auth/refresh`

请求体：

```json
{
  "refreshToken": "..."
}
```

响应 `data`：

```json
{
  "accessToken": "...",
  "tokenType": "Bearer",
  "expiresIn": 1800
}
```

#### 3.3.4 登出

`POST /api/auth/logout`

请求体：

```json
{
  "refreshToken": "..."
}
```

成功响应：`data = null`

### 3.4 User 模块 API 与数据契约

#### 3.4.1 当前用户信息

`GET /api/users/me`

请求头：

1. `Authorization: Bearer <accessToken>`

响应 `data`：

```json
{
  "id": 1,
  "username": "demo_user",
  "nickname": "Demo",
  "email": "demo@example.com",
  "avatarUrl": null,
  "role": "USER",
  "status": "ACTIVE",
  "level": 1,
  "createdAt": "2026-04-25T15:00:00"
}
```

### 3.5 OSS 模块 API 与数据契约

详细行为见 [OSS 模块说明](src/main/kotlin/com/meow/oss/README.md)。

高频接口：

1. `PUT /file/{bucket}/{key}`：上传对象
2. `GET /file/{bucket}/{key}`：下载对象（支持 Range）
3. `GET /file/{bucket}/{key}?meta=1`：对象元数据
4. `POST /file/{bucket}/{key}?uploads=1`：初始化分片
5. `PUT /file/{bucket}/{key}?uploadId=...&partNumber=...`：上传分片
6. `POST /file/{bucket}/{key}?uploadId=...&complete=1`：完成分片
7. `GET /file/{bucket}/{key}?uploadId=...&parts=1`：查询已上传分片（断点续传）
8. `POST /api/storage/admin/gc`：清理过期上传与孤儿数据（管理员）

初始化分片必传参数：

1. `totalSize`（总字节数）
2. `fileHash`（SHA-256 hex）

补充说明：

1. 完成分片不会合并大文件，而是写入清单（manifest）并校验总大小与最终哈希；manifest 先写临时文件，再优先 `ATOMIC_MOVE` 发布，不支持时回退为替换移动。
2. Range 读会按清单流式拼接输出，不依赖单一大文件。
3. 写令牌由 `credential` 内部模块使用 RS256 私钥签发；OSS 只持有 JWKS 公钥并验签，同时校验 issuer、audience、expiration 和资源范围。验签失败时会强制刷新 JWKS 并重试一次，即使缓存 TTL 未过期也会重新拉取。
4. PUT、multipart complete、DELETE 对同一 bucket/key 使用对象级事务锁串行化。
5. `uploadPart` 不声称文件系统与 DB 在单个事务中严格原子；当前依赖 partHash、complete 校验、GC 和 integrity e2e 做最终一致性补偿。
6. Controller 拦截 raw encoded key 中的危险编码，Service 校验 decoded path 段，拒绝空段、`.`、`..`、反斜杠等危险路径。
7. GC 会清理过期 multipart upload、`multipart_upload_part` 行、临时 upload 目录、无引用 part 文件、无引用 manifest 和 `object_part` 行。

写令牌/读签名接口：

1. `POST /file/{bucket}/{key}?tokenWrite=1` 已删除。
2. `POST /file/{bucket}/{key}?signRead=1` 已删除。

签名返回结构：

```json
{
  "sign": "...",
  "expires": 1760000000,
  "url": "http://localhost:8080/file/private/a/b.txt?expires=1760000000&sign=..."
}
```

### 3.6 常见错误码（前端需适配）

1. `1007 TOKEN_INVALID`
2. `1008 TOKEN_EXPIRED`
3. `2001 STORAGE_OBJECT_NOT_FOUND`
4. `2003 STORAGE_UPLOAD_NOT_FOUND`
5. `2004 STORAGE_PART_INVALID`
6. `2005 STORAGE_MULTIPART_INCOMPLETE`
7. `2006 STORAGE_SIZE_MISMATCH`
8. `2007 STORAGE_HASH_MISMATCH`
9. `2008 STORAGE_PART_TOO_SMALL`
10. `2500 STORAGE_IO_ERROR`

## 4. 本地启动指南

### 4.1 环境准备

1. JDK 17+（当前运行环境常用 JDK 21 也可）
2. PostgreSQL（至少准备两个库）：
   1. `meow`
   2. `meow_storage`
3. 在后端目录准备 `.env`（可从 `.env.example` 复制）

### 4.2 启动命令

Windows PowerShell：

```powershell
./mvnw.cmd spring-boot:run
```

启动成功标志：

1. 日志出现 `Tomcat started on port 8080`
2. 日志出现 `HikariPool-1 - Start completed`

## 5. 测试运行指南

当前测试分为三层：

1. CI 集成测试（默认）
2. OSS 真实端到端测试（Python e2e）
3. 压力测试（stress）
4. 性能测试（perf）

### 5.1 默认测试（CI）

```powershell
./mvnw.cmd clean test
```

说明：默认会排除 `stress` 与 `perf` 标签。

数据库说明：测试 profile 使用 [src/test/resources/application-test.yaml](src/test/resources/application-test.yaml) 配置的 H2 内存库，通常不需要启动外部 PostgreSQL。
OSS storage MyBatis 会按数据库厂商选择 SQL：PostgreSQL 路径使用 `ON CONFLICT` 和 advisory lock，H2 test profile 使用兼容的 `MERGE ... KEY(...)` 和 no-op lock。因此涉及 OSS SQL 方言或并发写入的修改，必须同时跑默认测试和 OSS e2e。
如需用 PostgreSQL 跑测试，可以通过命令行覆盖数据源配置（或另建自定义 profile）。示例：

```powershell
./mvnw.cmd test -Dspring.datasource.url=jdbc:postgresql://localhost:5432/meow \
	-Dspring.datasource.username=postgres \
	-Dspring.datasource.password=... \
	-Dmeow.storage.datasource.url=jdbc:postgresql://localhost:5432/meow_storage \
	-Dmeow.storage.datasource.username=postgres \
	-Dmeow.storage.datasource.password=...
```

### 5.2 OSS 真实端到端测试

详细说明见 [OSS 端到端测试说明](scripts/e2e/README.md)。

功能 e2e：

```powershell
cd backend
python -m pip install -r scripts/e2e/requirements.txt
python scripts/e2e/run-all.py --pg-user postgres --pg-password 你的数据库密码 --skip-stress --keep-env
```

功能 + stress：

```powershell
cd backend
python scripts/e2e/run-all.py --pg-user postgres --pg-password 你的数据库密码 --keep-env
```

说明：

1. e2e 会启动真实 Spring Boot 进程，使用 `application-e2e.yaml`。
2. e2e 使用真实 PostgreSQL 数据库 `meow_e2e` 和 `meow_storage_e2e`。
3. e2e 使用真实文件系统目录 `target/e2e-storage`、`target/e2e-temp`、`target/e2e-downloads`。
4. e2e 不调用 `/api/auth/register` 或 `/api/auth/login`，而是由脚本生成 HS256 访问令牌、本地 RS256 write/delete token 和本地 private read HMAC sign；不会调用 `tokenWrite` 或 `signRead` HTTP 入口。
5. 报告写入 `target/e2e-reports`。

### 5.3 CI/CD（GitLab CI）

当前 GitLab CI 将后端流水线拆成三类任务：

1. `backend:test`：MR/PR 或 main 分支后端变更时自动跑后端单测。
2. `backend:package`：MR/PR 或 main 分支后端变更时自动打包 jar，并上传 `target/*.jar` 产物。
3. `backend:oss-e2e`：出现在流水线中但需手动触发（跳过 stress），并上传 `target/e2e-reports`、`target/e2e-downloads`。

说明：个人分支 push 不触发后端流水线，stress/perf 不进入当前流水线。

### 5.4 压力测试

```powershell
./mvnw.cmd test -Pstress-tests
```

说明：默认跳过大文件流式测试，如需执行请使用 `-Doss.largeFileGibs=...` 开关。

### 5.5 性能测试

```powershell
./mvnw.cmd test -Pperf-tests
```

说明：默认跳过大文件流式测试，如需执行请使用 `-Doss.largeFileGibs=...` 开关。

### 5.6 单类快速运行

```powershell
./mvnw.cmd test -Pstress-tests -Dtest=StorageSoakStressTest
./mvnw.cmd test -Pperf-tests -Dtest=StorageUploadPerformanceTest
```

### 5.7 大文件/流式压测（stress/perf）

以下测试会使用流式读取本地临时文件，避免在 JVM 内存中构造超大 byte[]。

启用开关（任选其一）：

- `-Doss.largeFileGibs=1` 或 `-Doss.largeFileGibs=1,5,10`
- 环境变量 `OSS_LARGE_FILE_GIBS=1` 或 `OSS_LARGE_FILE_GIBS=1,5,10`

示例：运行 1GiB 流式压力测试：

```powershell
./mvnw.cmd -Pstress-tests -Dtest=StorageLargeFileStreamingStressTest -Doss.largeFileGibs=1 test
```

示例：运行 1GiB 流式性能测试：

```powershell
./mvnw.cmd -Pperf-tests -Dtest=StorageLargeFileStreamingPerformanceTest -Doss.largeFileGibs=1 test
```

### 5.8 未来计划：接入 Testcontainers

如果选择方案 B（前提是你的电脑上运行着 Docker），可以按以下步骤接入：

第一步：在 pom.xml 引入依赖

```xml
<dependency>
	<groupId>org.testcontainers</groupId>
	<artifactId>postgresql</artifactId>
	<scope>test</scope>
</dependency>
<dependency>
	<groupId>org.testcontainers</groupId>
	<artifactId>junit-jupiter</artifactId>
	<scope>test</scope>
</dependency>
```

第二步：编写集成测试基类

利用 `@DynamicPropertySource` 把容器启动后随机生成的端口、账号密码动态注入给 Spring，彻底取代 .env 的作用。

```kotlin
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers

@SpringBootTest
@Testcontainers
class BaseIntegrationTest {

	companion object {
		// Declare a shared PostgreSQL container for tests.
		@Container
		val postgres = PostgreSQLContainer<Nothing>("postgres:16").apply {
			withDatabaseName("meow_test")
			withUsername("test_user")
			withPassword("test_pass")
		}

		// Dynamically override datasource properties.
		@JvmStatic
		@DynamicPropertySource
		fun properties(registry: DynamicPropertyRegistry) {
			// Primary database.
			registry.add("spring.datasource.url", postgres::getJdbcUrl)
			registry.add("spring.datasource.username", postgres::getUsername)
			registry.add("spring.datasource.password", postgres::getPassword)

			// Storage database (can point to the same test instance).
			registry.add("meow.storage.datasource.url", postgres::getJdbcUrl)
			registry.add("meow.storage.datasource.username", postgres::getUsername)
			registry.add("meow.storage.datasource.password", postgres::getPassword)
		}
	}
}
```

以后所有测试类只需要继承 `BaseIntegrationTest`，在 Docker 可用的机器上即可一键运行。
