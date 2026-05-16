# 后端模块速查

本文供 LLM 辅助改后端代码时快速定位模块。详细用法以 `backend/docs/modules` 下的模块文档为准。

## 模块一览

| 模块 | 位置 | 用途 | 文档 |
| --- | --- | --- | --- |
| auth | `src/main/kotlin/com/meow/auth` | 注册、登录、刷新 token、登出、当前用户 | [Auth](../modules/Auth.md) |
| security | `src/main/kotlin/com/meow/security` | 用户 JWT、认证过滤器、401/403 | [Security](../modules/Security.md) |
| credential | `src/main/kotlin/com/meow/credential` | 内部 RS256 资源凭据签发 | [Credential](../modules/Credential.md) |
| oss | `src/main/kotlin/com/meow/oss` | 对象存储数据面和验签 | [Oss](../modules/Oss.md) |
| common | `src/main/kotlin/com/meow/common` | 响应、异常、错误码、工具 | [Common](../modules/Common.md) |
| config | `src/main/kotlin/com/meow/config` | Security/OpenAPI 配置 | [Config](../modules/Config.md) |
| e2e | `scripts/e2e` | 真实 HTTP 端到端测试 | [E2E](../modules/E2E.md) |

## 常用判断

新增用户登录相关能力：改 `auth` 和 `security`。

新增业务接口：放在业务所属模块，使用 `SecurityUtil` 获取用户，返回 `ApiResponse`。

签发 OSS 写凭据：业务模块先校验用户、资源、用途、路径，再调用 `CredentialService`。

上传、读取、删除对象：走 `oss` 数据面；写操作必须有匹配 action 的 `X-Write-Token`。

private 对象读取：业务模块生成 `expires + sign`，OSS 只验签。

## 禁区

1. 不要把用户 JWT 迁移到 credential。
2. 不要让 credential 暴露 HTTP API。
3. 不要恢复 `/file/**?tokenWrite`。
4. 不要恢复 `/file/**?signRead`。
5. 不要让 OSS 判断业务资源归属。
