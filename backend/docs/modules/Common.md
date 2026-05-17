# Common 模块

代码位置：`src/main/kotlin/com/meow/common`

用途：提供跨模块共享的响应结构、异常、错误码、MyBatis 类型处理器和小型工具。

## API 响应

JSON API 使用统一响应：

```kotlin
ApiResponse<T>(
    code = 0,
    message = "success",
    data = value,
)
```

成功：

```kotlin
ApiResponse.success(data)
ApiResponse.success("message")
```

失败通常通过抛出 `BusinessException` 交给全局异常处理器转换。

## 异常与错误码

主要类型：

```text
BusinessException
ErrorCode
GlobalExceptionHandler
```

常用错误码：

| 错误码 | 含义 |
| --- | --- |
| `BAD_REQUEST` | 请求参数错误 |
| `UNAUTHORIZED` | 未登录或认证失败 |
| `FORBIDDEN` | 无权限 |
| `TOKEN_INVALID` | token 无效 |
| `TOKEN_EXPIRED` | token 过期 |
| `STORAGE_OBJECT_NOT_FOUND` | OSS 对象不存在 |
| `STORAGE_UPLOAD_NOT_FOUND` | multipart upload 不存在 |
| `STORAGE_SIZE_MISMATCH` | 文件大小校验失败 |
| `STORAGE_HASH_MISMATCH` | 文件 hash 校验失败 |
| `STORAGE_IO_ERROR` | 存储读写异常 |

## 工具

```text
PasswordUtil    密码 hash/校验辅助
SecurityUtil    当前登录用户读取
TokenHashUtil   refresh token hash
UUIDTypeHandler MyBatis UUID 类型处理
```

## 使用边界

1. 新增业务失败类型时优先补 `ErrorCode`，不要散落魔法数字。
2. `GlobalExceptionHandler` 只处理通用异常转换，不写业务流程。
3. common 工具应保持轻量，不反向依赖业务模块。
