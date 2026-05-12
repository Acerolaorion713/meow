# OSS-only E2E

目标：真实 HTTP -> 真实 Spring Boot 端口 -> 真实 PostgreSQL -> 真实文件系统。  
不调用 `/api/auth/register`、`/api/auth/login`；但保留 Bearer + `X-Write-Token` + private `expires/sign` 鉴权路径。

## 前置条件
- JDK 17+
- PowerShell
- PostgreSQL Server
- `psql` 在 PATH
- 本地 `18080` 端口未占用

## 一键运行
```powershell
cd backend
./scripts/e2e/run-all.ps1 -PgUser postgres -PgPassword "xxx" -SkipStress
```

## 完整运行
```powershell
./scripts/e2e/run-all.ps1 -PgUser postgres -PgPassword "xxx"
```

## 保留环境排查
```powershell
./scripts/e2e/run-all.ps1 -PgUser postgres -PgPassword "xxx" -KeepEnv
```

## 手动流程
1. `./scripts/e2e/check-env.ps1`
2. `./scripts/e2e/init-db.ps1`
3. `./scripts/e2e/prepare-keys.ps1`
4. `./scripts/e2e/start-server.ps1`
5. `./scripts/e2e/run-oss-e2e.ps1`
6. `./scripts/e2e/stop-server.ps1`

## 数据库
- `meow_e2e`
- `meow_storage_e2e`
- 初始化执行 `schema.sql` 与 `schema-storage.sql`
- 默认结束后 `drop-db`

## 文件系统
- `target/e2e-storage`
- `target/e2e-temp`
- `target/e2e-downloads`
- `target/e2e-reports`
- 不删除 `data/storage` / `data/temp`

## 密钥
- `e2e/keys/oss-private.pem`
- `e2e/keys/oss-jwks.json`
- 仅用于 e2e，严禁生产使用

## Stress 参数
- `Workload`
- `Concurrency`
- `RequestsPerWorker`
- `FileSizeKb`
- `MultipartFileSizeMb`
- `DurationSeconds`

## 常见问题
- `psql` 不在 PATH：安装 PostgreSQL Client 并重启终端
- PostgreSQL 密码错误：检查 `-PgUser/-PgPassword`
- `18080` 被占用：停止占用进程或改 `-ServerPort`
- `WITH (FORCE)` 不支持：脚本已 fallback 到普通 DROP
- 私钥/JWKS kid 不匹配：检查 `e2e-key-1` 与配置一致
- PowerShell 执行策略限制：`Set-ExecutionPolicy -Scope Process Bypass`
