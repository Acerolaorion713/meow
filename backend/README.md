# Meow 后端

Meow 后端是 Kotlin + Spring Boot + Maven + MyBatis 项目。当前实现包含用户认证、用户信息、对象存储、内部资源凭据签发、通用异常与安全配置。

后端文档已集中在 `backend/docs`，本文件只保留启动、测试和文档索引。

## 快速启动

前置要求：

1. JDK 17+，当前开发环境可使用 JDK 21。
2. PostgreSQL。
3. Windows 使用 `mvnw.cmd`，Linux/macOS 使用 `mvnw`。

常规启动：

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

默认服务：

```text
HTTP: http://localhost:8080
OpenAPI: http://localhost:8080/v3/api-docs
Swagger UI: http://localhost:8080/swagger-ui/index.html
```

常用配置文件：

```text
src/main/resources/application.yaml
src/main/resources/application-e2e.yaml
src/test/resources/application-test.yaml
```

本地开发需要准备主库和 OSS storage 库。具体连接信息以 `application.yaml` 和本地环境变量为准。

## 测试方式

默认测试使用 test profile，覆盖单元测试与常规集成测试：

```powershell
cd backend
.\mvnw.cmd test
```

压力测试 profile：

```powershell
cd backend
.\mvnw.cmd test -Pstress-tests
```

性能测试 profile：

```powershell
cd backend
.\mvnw.cmd test -Pperf-tests
```

OSS 真实端到端测试会启动 Spring Boot 进程，连接本地 PostgreSQL，并写入 `target/e2e-*` 目录：

```powershell
cd backend
python scripts/e2e/run-all.py --pg-user postgres --pg-password <password> --skip-stress --keep-env
python scripts/e2e/run-all.py --pg-user postgres --pg-password <password> --keep-env
```

Python 依赖：

```powershell
cd backend
python -m pip install -r scripts/e2e/requirements.txt
```

## 模块位置

| 模块       | 代码位置                              | 功能                                            |
| ---------- | ------------------------------------- | ----------------------------------------------- |
| auth       | `src/main/kotlin/com/meow/auth`       | 注册、登录、刷新 token、登出、当前用户信息      |
| security   | `src/main/kotlin/com/meow/security`   | 用户 JWT 解析、认证过滤器、401/403 处理         |
| credential | `src/main/kotlin/com/meow/credential` | 后端内部 RS256 资源凭据签发                     |
| oss        | `src/main/kotlin/com/meow/oss`        | 对象存储数据面、multipart、range read、GC、验签 |
| common     | `src/main/kotlin/com/meow/common`     | API 响应、业务异常、错误码、通用工具            |
| config     | `src/main/kotlin/com/meow/config`     | Spring Security 与 OpenAPI 配置                 |

## 模块文档索引

模块文档只描述用法、入口和边界，供 LLM 或开发者快速对齐实现。

1. [Auth 模块](docs/modules/Auth.md)
2. [Security 模块](docs/modules/Security.md)
3. [Credential 模块](docs/modules/Credential.md)
4. [OSS 模块](docs/modules/Oss.md)
5. [Common 模块](docs/modules/Common.md)
6. [Config 模块](docs/modules/Config.md)
7. [E2E 测试](docs/modules/E2E.md)

其他文档：

1. [开发日志索引](docs/Devlog.md)
2. [LLM 后端模块速查](docs/Archive/BackendModules.md)
3. [迁移里程碑](docs/Archive/Milestones.md)
4. [未来接入指南](docs/Archive/GuideForFuture.md)
5. [临时接入草稿](docs/Archive/GuideTmp.md)
6. [后端详细实现说明](docs/Archive/BackendDetailed.md)
7. [端侧详细说明](docs/Archive/E2eDetailed.md)
8. [oss模块详细实现说明](docs/Archive/OssDetailed.md)

## 边界提醒

1. 用户登录 JWT 属于 `auth/security`，不要迁移到 `credential`。
2. `credential` 是内部签名 service，不暴露 HTTP API。
3. OSS 只做数据面和验签，不签发 write token，也不提供通用 private read sign HTTP 入口。
4. 不要恢复 `/file/**?tokenWrite` 或 `/file/**?signRead`。
5. 新增业务 API 时，应先在业务模块完成用户、资源归属、用途和路径校验，再调用 `credential` 或 `oss` 内部能力。
