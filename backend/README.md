# Meow Backend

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
2. [OSS Devlog 索引](src/main/kotlin/com/meow/oss/docs/devlog.md)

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

写令牌/读签名接口（两套风格，兼容共存）：

1. 旧接口（保留）：
	1. `POST /api/storage/token/write`
	2. `POST /api/storage/sign/read`
2. 类 S3 风格新接口（推荐）：
	1. `POST /file/{bucket}/{key}?tokenWrite=1&expireSeconds=300`
	2. `POST /file/{bucket}/{key}?signRead=1&expireSeconds=300`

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
7. `2500 STORAGE_IO_ERROR`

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
2. 压力测试（stress）
3. 性能测试（perf）

### 5.1 默认测试（CI）

```powershell
./mvnw.cmd clean test
```

说明：默认会排除 `stress` 与 `perf` 标签。

### 5.2 压力测试

```powershell
./mvnw.cmd test -Pstress-tests
```

### 5.3 性能测试

```powershell
./mvnw.cmd test -Pperf-tests
```

### 5.4 单类快速运行

```powershell
./mvnw.cmd test -Pstress-tests -Dtest=StorageSoakStressTest
./mvnw.cmd test -Pperf-tests -Dtest=StorageUploadPerformanceTest
```