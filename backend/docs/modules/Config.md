# Config 模块

代码位置：`src/main/kotlin/com/meow/config`

用途：保存应用级 Spring 配置。

## 当前配置类

```text
SecurityConfig
OpenApiConfig
```

## SecurityConfig

职责：

1. 关闭 CSRF、formLogin、httpBasic。
2. 使用 stateless session。
3. 配置 401/403 handler。
4. 配置公开接口和登录态接口。
5. 注册 `JwtAuthenticationFilter`。
6. 提供 `PasswordEncoder`。
7. 配置 `StrictHttpFirewall` 允许 encoded percent。

常见改动：

```text
新增公开 HTTP API -> 更新 requestMatchers(...).permitAll()
新增需要角色/权限的 API -> 使用 Spring Security 方法级权限或集中配置
修改 JWT 行为 -> 优先修改 security/jwt，不要在 config 中写业务逻辑
```

## OpenApiConfig

用于 OpenAPI/Swagger 配置。接口文档入口：

```text
/v3/api-docs
/swagger-ui/index.html
```

## 使用边界

1. config 只放框架配置，不放业务授权规则细节。
2. 不要在 `SecurityConfig` 中直接调用业务 Service。
3. 模块自己的配置属性类应放在所属模块，例如 `oss/config`、`credential/config`。
