# Security 模块

代码位置：`src/main/kotlin/com/meow/security`、`src/main/kotlin/com/meow/config/SecurityConfig.kt`

用途：处理用户 JWT 认证、Spring Security 访问控制、401/403 响应。

## 主要组件

```text
SecurityConfig
JwtAuthenticationFilter
JwtTokenProvider
JwtProperties
LoginUser
AuthenticationEntryPointImpl
AccessDeniedHandlerImpl
```

## 用户 JWT

用户登录 JWT 由 `JwtTokenProvider` 处理，配置前缀是 `jwt`：

```yaml
jwt:
  issuer: ...
  secret: ...
  access-token-expire-seconds: ...
  refresh-token-expire-seconds: ...
```

行为：

1. access token 使用 `Authorization: Bearer <token>` 传递。
2. filter 从请求头解析 token，验证后写入 Spring Security 上下文。
3. 当前登录主体类型是 `LoginUser`。

## 放行规则

当前 `SecurityConfig` 放行：

```text
POST /api/auth/register
POST /api/auth/login
POST /api/auth/refresh
GET  /file/**
HEAD /file/**
/v3/api-docs/**
/swagger-ui/**
/swagger-ui.html
/error
```

其他请求默认需要登录。

## 错误处理

| 场景 | 处理 |
| --- | --- |
| 未登录或 token 无效 | `AuthenticationEntryPointImpl` 返回 401 |
| 已登录但权限不足 | `AccessDeniedHandlerImpl` 返回 403 |
| 业务异常 | `GlobalExceptionHandler` 返回对应 `ErrorCode` |

## 使用边界

1. 不要在业务 controller 中重复解析 JWT。
2. 不要把用户 JWT 迁移到 `credential`。
3. OSS write token 是资源凭据，不是登录凭据；它只由 OSS 数据面验签。
4. 新增公开接口时，必须显式更新 `SecurityConfig` 放行规则。
