# OSS Module

## Internal Media Access

1. `/internal/file/{bucket}/**` 是 OSS 内部数据面入口，复用现有 `StorageController` 与 `StorageService`。
2. internal 路径不签发 write token。
3. internal 路径不签发 private read sign。
4. internal 路径不使用用户登录 JWT。
5. internal 路径使用 `Authorization: Bearer <media-internal-jwt>`。
6. Media internal JWT 必须由 Media 专用私钥签发，OSS 通过 Media JWKS（`meow.storage.internal-auth.jwks-url`）验签。
7. `/file/**` 公开数据面逻辑保持不变：写入需 `Authorization: Bearer <writeToken>`，private 读取仍需 `expires + sign`。
8. 后续可在该模型上扩展 UDS 传输层；当前仅实现 internal token 访问模型。
