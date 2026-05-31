# 管理员启动引导

## 目的

管理员启动引导会在后端启动期间创建初始管理员账号，用于需要 `ADMIN` 权限的审核和管理流程。

该功能是幂等的，并且不会暴露用于创建管理员的 HTTP API。

## 环境变量

```bash
MEOW_BOOTSTRAP_ADMIN_ENABLED=true
MEOW_BOOTSTRAP_ADMIN_USERNAME=admin
MEOW_BOOTSTRAP_ADMIN_EMAIL=admin@example.com
MEOW_BOOTSTRAP_ADMIN_NICKNAME=Admin
MEOW_BOOTSTRAP_ADMIN_PASSWORD=change-me
```

启用启动引导时必须设置 `MEOW_BOOTSTRAP_ADMIN_PASSWORD`。密码长度需要与登录/注册密码保持同一契约：6-20 个字符。

## 加载 `.env`

Spring Boot 会从环境变量或 Spring properties 绑定这些值。`.env` 文件需要由运行环境加载，例如：

- Docker Compose `env_file`
- Linux/WSL shell：`set -a && source .env && set +a`
- IDE 运行配置中的环境变量

不要提交真实的 `.env` 文件。

## 安全规则

- 不记录密码或密码哈希。
- 已存在且状态为 `ACTIVE` 的 `ADMIN` 用户会先校验为同一组 username/email，然后将密码同步为 `MEOW_BOOTSTRAP_ADMIN_PASSWORD`。
- 如果当前密码已匹配环境变量密码，则不更新。
- 如果当前密码不同，则重置密码、清除登录失败锁定状态，并撤销该用户已有 refresh sessions。
- 如果启动引导用户名已属于非 `ADMIN` 用户，启动失败。
- 如果启动引导用户名已属于非 `ACTIVE` 管理员，启动失败。
- 如果 email 被其他用户占用，启动失败。
- 已存在启动引导用户名但邮箱不匹配时启动失败。
- 已签发 access token 可能在过期前仍有效；refresh session 会被撤销。
- 不提供用于创建管理员的公开 HTTP API。

## 测试命令

```bash
./mvnw -Dtest=AdminBootstrapServiceTest,AdminBootstrapIntegrationTest test
./mvnw -Dtest=AuthControllerTest,AuthServiceTest test
./mvnw -Dtest=TutorialReviewApproveTest,TutorialAuthoringApiTest test
./mvnw test
```

启动引导集成测试会验证创建出的管理员可以登录、可以审批待审核教程，并验证普通用户会收到禁止访问响应。
