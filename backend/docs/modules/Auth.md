# Auth 模块

代码位置：`src/main/kotlin/com/meow/auth`

用途：处理用户注册、登录、刷新 token、登出、当前用户信息，以及用户、认证记录、会话记录的数据访问。

## HTTP API

| 方法 | 路径 | 登录态 | 用途 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 否 | 注册用户 |
| POST | `/api/auth/login` | 否 | 用户名或邮箱登录 |
| POST | `/api/auth/refresh` | 否 | 使用 refresh token 换取新的 access token |
| POST | `/api/auth/logout` | 是 | 登出并使 refresh token 失效 |
| GET | `/api/users/me` | 是 | 获取当前登录用户 |

## 请求与响应

注册：

```json
{
  "username": "demo_user",
  "nickname": "Demo",
  "email": "demo@example.com",
  "password": "123456"
}
```

登录：

```json
{
  "account": "demo_user",
  "password": "123456"
}
```

登录响应 `data`：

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
    "createdAt": "2026-05-16T12:00:00"
  }
}
```

刷新 token：

```json
{
  "refreshToken": "..."
}
```

刷新响应 `data`：

```json
{
  "accessToken": "...",
  "tokenType": "Bearer",
  "expiresIn": 1800
}
```

登出：

```json
{
  "refreshToken": "..."
}
```

## 内部 Service

```kotlin
AuthService.register(request)
AuthService.login(request)
AuthService.refreshToken(request)
AuthService.logout(request)

UserService.findById(userId)
UserService.findByUsername(username)
UserService.findByEmail(email)
UserService.findByAccount(account)
UserService.getCurrentUserInfo()
```

## 数据与工具

主要实体：

```text
User
Auth
Session
```

主要 Mapper：

```text
UserMapper
AuthMapper
SessionMapper
```

密码使用 `PasswordUtil` / `PasswordEncoder` 处理。refresh token 按 hash 存储，相关工具是 `TokenHashUtil`。

## 使用边界

1. 需要当前用户信息时优先通过 `SecurityUtil` 或 `UserService.getCurrentUserInfo()` 获取。
2. `auth` 只负责用户身份和会话，不负责 OSS 对象权限。
3. 不要把 `credential` 资源凭据当作用户登录 JWT。
4. 新增需要登录的接口时，不要在 controller 手写 JWT 解析，应复用 security 模块。
