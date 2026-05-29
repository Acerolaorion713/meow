# E2E 测试

代码位置：`scripts/e2e`

用途：通过真实 HTTP、真实 Spring Boot 进程、真实 PostgreSQL、真实文件系统验证 OSS 行为。

## 覆盖范围

功能场景包括：

```text
public-small-file
private-sign-read
write-token-scope
signing-endpoints-disabled
delete-action-scope
multipart-flow
delete
admin-gc-auth
gc-expired-multipart-cleanup
gc-orphan-manifest-cleanup
gc-preserve-live-object-parts
key-validation
dedupe-basic
object-key-encoding
metadata-and-headers
negative-auth-and-token
range-invalid
multipart-negative
delete-physical-cleanup
```

stress workload 包括：

```text
small-object-mixed
same-key-race
same-key-put-delete-race
dedupe-race
multipart-heavy
multipart-concurrent-parts
range-read-heavy
private-read-sign-heavy
gc-with-residue-cleanup
```

## 运行方式

安装依赖：

```powershell
cd backend
python -m pip install -r scripts/e2e/requirements.txt
```

只跑功能 e2e：

```powershell
cd backend
python scripts/e2e/run-all.py --pg-user postgres --pg-password <password> --skip-stress --keep-env
```

跑功能 e2e + stress：

```powershell
cd backend
python scripts/e2e/run-all.py --pg-user postgres --pg-password <password> --keep-env
```

## 运行依赖

1. JDK。
2. Python 3。
3. PostgreSQL 服务，默认 `localhost:5432`。
4. PostgreSQL 客户端 `psql`。
5. Maven wrapper。
6. `src/main/resources/sql/schema-identity.sql`。
7. `src/main/resources/sql/schema-content.sql`。
8. `src/main/resources/sql/schema-content-postgresql.sql`。
9. `src/main/resources/sql/schema-record.sql`。
10. `src/main/resources/sql/schema-storage.sql`。

## run-all.py 行为

`run-all.py` 会执行：

1. 检查依赖。
2. 清理 e2e 文件系统。
3. 重建 `meow_e2e`、`meow_content_e2e`、`meow_record_e2e` 和 `meow_storage_e2e`。
4. 按顺序应用拆分 schema：
   - `schema-identity.sql` -> `meow_e2e`
   - `schema-content.sql` -> `meow_content_e2e`
   - `schema-content-postgresql.sql` -> `meow_content_e2e`
   - `schema-record.sql` -> `meow_record_e2e`
   - `schema-storage.sql` -> `meow_storage_e2e`
5. 确保 e2e OSS/credential key 存在。
6. 使用 `application-e2e.yaml` 启动 Spring Boot。
7. 运行功能场景。
8. 可选运行 stress workload。
9. 停止 Spring Boot。

`--keep-env` 会保留数据库、文件和日志，方便排查。

## Token 与签名

e2e 不调用生产登录接口生成登录态，也不调用 OSS 通用签发入口。

脚本本地生成：

1. HS256 用户 access token。
2. RS256 OSS write token。
3. RS256 OSS delete token。
4. private read HMAC sign。

相关文件：

```text
scripts/e2e/e2e_token.py
scripts/e2e/oss_e2e.py
scripts/e2e/oss_stress.py
scripts/e2e/oss_persistence.py
scripts/e2e/oss_integrity.py
```

write token 使用：

```text
action=oss:PutObject
purpose=e2e_oss_put
aud=meow-oss
```

delete token 使用：

```text
action=oss:DeleteObject
purpose=e2e_oss_delete
aud=meow-oss
```

## 产物

常见产物目录：

```text
target/e2e-storage
target/e2e-temp
target/e2e-downloads
target/e2e-reports
target/e2e-server.log
```

这些目录和文件不应提交。

## 使用边界

1. 新增 OSS 数据面能力时，应补 `oss_e2e.py` 功能场景。
2. 新增并发、GC、multipart、range read 风险时，应补 stress workload。
3. 不要在 e2e 中恢复 `tokenWrite` 或 `signRead` HTTP 调用。
4. e2e key、私钥、passphrase、日志、报告、target 产物都不要提交。
