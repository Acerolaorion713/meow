# OSS 端到端测试说明

本目录维护 OSS 模块的真实端到端测试。测试路径是：

```text
Python HTTP client -> real Spring Boot process -> real PostgreSQL -> real filesystem
```

它不是 MockMvc，不使用 H2，也不绕过鉴权。测试会启动 `e2e` profile 的真实 Spring Boot 服务，连接本机 PostgreSQL，写入本地 `target/e2e-*` 目录，并通过真实 HTTP 请求验证 OSS 行为。

## 1. 目录结构

```text
scripts/e2e/
  requirements.txt   Python 依赖
  run-all.py         总控入口，负责环境检查、DB、文件系统、服务生命周期和报告
  run-all.ps1        Windows PowerShell 薄包装，只转发参数给 run-all.py
  run-all.sh         Linux/macOS 薄包装，只调用 python3 run-all.py
  e2e_db.py          PostgreSQL drop/create/schema/query 工具
  e2e_server.py      Maven/Spring Boot 子进程启动、ready 检查、日志和停止
  e2e_token.py       e2e 专用 access token、OSS write token、private read sign 和 RSA/JWKS
  oss_e2e.py         功能场景
  oss_stress.py      压力 workload
  legacy/            已废弃的旧 PowerShell 核心脚本，仅保留对照
```

旧 PowerShell 核心脚本已经被 Python 版本替代。日常只使用 `run-all.py`、`run-all.ps1` 或 `run-all.sh`。

## 2. 环境要求

必须可用：

1. JDK：`java`、`javac`
2. Python 3
3. PostgreSQL 客户端：`psql`
4. PostgreSQL 服务：默认 `localhost:5432`
5. Maven wrapper：
   - Windows：`mvnw.cmd`
   - Linux/macOS：`mvnw`，且需要执行权限
6. Schema 文件：
   - `src/main/resources/sql/schema.sql`
   - `src/main/resources/sql/schema-storage.sql`

Python 依赖：

```text
requests>=2.31
PyJWT>=2.8
cryptography>=42
```

Windows 如果 `python` 不可用，可以尝试 `py -3`。如果 `python` 打开 Microsoft Store 占位符，请安装 python.org 官方 Python，或使用 Python Launcher。

Linux/macOS 如果 wrapper 没有执行权限：

```sh
chmod +x mvnw scripts/e2e/run-all.sh
```

## 3. 安装依赖

Windows：

```powershell
cd backend
python -m pip install -r scripts/e2e/requirements.txt
```

也可以使用虚拟环境：

```powershell
cd backend
python -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r scripts/e2e/requirements.txt
```

Linux/macOS：

```sh
cd backend
python3 -m pip install -r scripts/e2e/requirements.txt
```

## 4. 常用命令

### 4.1 Windows 功能 e2e

```powershell
cd backend
.\scripts\e2e\run-all.ps1 -PgUser postgres -PgPassword "你的数据库密码" -SkipStress -KeepEnv
```

等价 Python 命令：

```powershell
python scripts\e2e\run-all.py --pg-user postgres --pg-password 你的数据库密码 --skip-stress --keep-env
```

### 4.2 Windows 功能 + stress

```powershell
cd backend
.\scripts\e2e\run-all.ps1 -PgUser postgres -PgPassword "你的数据库密码" -KeepEnv
```

等价 Python 命令：

```powershell
python scripts\e2e\run-all.py --pg-user postgres --pg-password 你的数据库密码 --keep-env
```

### 4.3 Linux/macOS 功能 e2e

```sh
cd backend
./scripts/e2e/run-all.sh --pg-user postgres --pg-password 你的数据库密码 --skip-stress --keep-env
```

### 4.4 Linux/macOS 功能 + stress

```sh
cd backend
./scripts/e2e/run-all.sh --pg-user postgres --pg-password 你的数据库密码 --keep-env
```

## 5. run-all.py 参数

| 参数            | 默认值      | 说明                                  |
| --------------- | ----------- | ------------------------------------- |
| `--pg-host`     | `localhost` | PostgreSQL 地址                       |
| `--pg-port`     | `5432`      | PostgreSQL 端口                       |
| `--pg-user`     | `postgres`  | PostgreSQL 用户                       |
| `--pg-password` | 空字符串    | PostgreSQL 密码，不会打印到日志       |
| `--server-port` | `18080`     | e2e Spring Boot 服务端口              |
| `--skip-stress` | false       | 只跑功能场景，跳过 stress             |
| `--keep-env`    | false       | 保留 e2e DB、运行文件和报告，便于诊断 |

PowerShell wrapper 参数名是 PowerShell 风格：

| PowerShell 参数 | Python 参数     |
| --------------- | --------------- |
| `-PgHost`       | `--pg-host`     |
| `-PgPort`       | `--pg-port`     |
| `-PgUser`       | `--pg-user`     |
| `-PgPassword`   | `--pg-password` |
| `-ServerPort`   | `--server-port` |
| `-SkipStress`   | `--skip-stress` |
| `-KeepEnv`      | `--keep-env`    |

## 6. run-all.py 执行流程

1. 定位 backend 目录。可以从 `backend/` 或仓库根目录启动。
2. 检查前置命令和文件：
   - `java`
   - `javac`
   - `python` 或当前 Python 解释器
   - `psql`
   - 当前平台对应的 Maven wrapper
   - 主库和 storage 库 schema 文件
3. 检查 `server-port` 是否被占用。
4. 使用 `psql` 执行 `SELECT 1;`，提前验证 PostgreSQL 地址、用户和密码。
5. 清理启动态文件：
   - `target/e2e-storage`
   - `target/e2e-temp`
   - `target/e2e-downloads`
   - `target/e2e-reports`
6. 重建数据库：
   - `meow_e2e`
   - `meow_storage_e2e`
7. 执行 schema：
   - `schema.sql` -> `meow_e2e`
   - `schema-storage.sql` -> `meow_storage_e2e`
8. 确保本地 e2e OSS 密钥存在：
   - `e2e/keys/oss-private.pem`
   - `e2e/keys/oss-jwks.json`
9. 用 Maven wrapper 启动真实 Spring Boot：
   - Windows：`mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=e2e`
   - Linux/macOS：`./mvnw spring-boot:run -Dspring-boot.run.profiles=e2e`
10. 等待 `GET http://localhost:{server_port}/v3/api-docs` 返回 200。
11. 运行 `oss_e2e.py` 功能场景。
12. 如果没有 `--skip-stress`，运行 `oss_stress.py` stress workload。
13. `finally` 中停止 Spring Boot 子进程及其子进程。
14. 如果没有 `--keep-env`，删除 e2e 数据库并清理 storage/temp/downloads。报告会保留。

## 7. e2e profile 与环境变量

`e2e_server.py` 会设置以下环境变量，再启动 Spring Boot：

| 环境变量                                   | 作用                          |
| ------------------------------------------ | ----------------------------- |
| `SPRING_PROFILES_ACTIVE=e2e`               | 激活 e2e profile              |
| `MEOW_E2E_SERVER_PORT`                     | 覆盖服务端口                  |
| `MEOW_E2E_DB_URL`                          | 主业务库 JDBC URL             |
| `MEOW_E2E_DB_USERNAME`                     | 主业务库用户                  |
| `MEOW_E2E_DB_PASSWORD`                     | 主业务库密码                  |
| `MEOW_E2E_STORAGE_DB_URL`                  | OSS storage 库 JDBC URL       |
| `MEOW_E2E_STORAGE_DB_USERNAME`             | OSS storage 库用户            |
| `MEOW_E2E_STORAGE_DB_PASSWORD`             | OSS storage 库密码            |
| `MEOW_E2E_STORAGE_BASE_PATH`               | OSS 物理存储目录              |
| `MEOW_E2E_STORAGE_TEMP_PATH`               | OSS 临时目录                  |
| `MEOW_E2E_JWT_ISSUER`                      | HS256 access token issuer     |
| `MEOW_E2E_JWT_SECRET`                      | HS256 access token secret     |
| `MEOW_E2E_STORAGE_TOKEN_SECRET`            | private read sign HMAC secret |
| `MEOW_E2E_OSS_WRITE_TOKEN_ISSUER`          | RS256 OSS write token issuer  |
| `MEOW_E2E_OSS_WRITE_TOKEN_KID`             | JWKS key id                   |
| `MEOW_E2E_OSS_WRITE_TOKEN_PRIVATE_KEY_PEM` | e2e private key file URI      |
| `MEOW_E2E_OSS_WRITE_TOKEN_JWKS_URL`        | e2e JWKS file URI             |

私钥和 JWKS 使用标准 `file:///...` URI，便于 Spring `DefaultResourceLoader` 解析。

## 8. 鉴权模型

e2e 不调用：

1. `/api/auth/register`
2. `/api/auth/login`

所有 token 都由 `e2e_token.py` 本地生成，目的是让 OSS e2e 聚焦 OSS 鉴权与存储链路，而不是依赖用户注册登录流程。

### 8.1 HS256 accessToken

用于普通业务鉴权：

```text
iss=meow-server-e2e
sub=userId
userId
username
role
type=ACCESS
iat
exp
```

### 8.2 RS256 OSS writeToken

用于 OSS 写操作：

```text
iss=meow-oss-e2e
sub=oss-write-token
action=oss:PutObject
bucket
key
iat
exp
header.kid=e2e-key-1
```

`PUT`、`POST`、`DELETE /file/**` 必须同时携带：

```text
Authorization: Bearer <accessToken>
X-Write-Token: <writeToken>
```

### 8.3 private read sign

私有桶 `GET`、`HEAD`、`GET ?meta=1` 必须携带：

```text
expires=<epoch-second>
sign=<base64url-hmac>
```

签名载荷固定为：

```text
r:{bucket}:{key}:{expires}
```

算法是 `HMAC-SHA256`，输出是 base64url 且无 padding。

## 9. 功能场景

`oss_e2e.py` 当前按顺序运行功能场景。每个场景都会输出 `PASS` 或 `FAIL`，任何失败都会让脚本 exit code = 1。

| 场景                            | 覆盖内容                                                                               |
| ------------------------------- | -------------------------------------------------------------------------------------- |
| `public-small-file`             | public 小文件上传、meta、全量 GET、Range GET、HEAD                                     |
| `private-sign-read`             | private 上传、无签名拒绝、签名 GET/HEAD/meta、篡改 key/expires 拒绝                    |
| `write-token-scope`             | write token 绑定 bucket/key，错误 key 或 bucket 返回 401                               |
| `multipart-flow`                | 初始化分片、上传 3 个 part、complete、parts 查询、跨分片 Range、完整下载哈希           |
| `delete`                        | 删除对象后 GET/meta 返回 404                                                           |
| `admin-gc-auth`                 | USER 调 GC 返回 403，ADMIN 调 GC 返回 200 且业务 code=0                                |
| `gc-expired-multipart-cleanup`  | 构造过期 multipart upload，验证 upload/part 行、临时目录和 part 文件被 GC 清理         |
| `gc-orphan-manifest-cleanup`    | 制造 orphan manifest，验证 manifest 文件、`object_part` 行和无引用 part 文件被 GC 清理 |
| `gc-preserve-live-object-parts` | GC 清理过期 residue 时验证 live multipart object 仍可 GET，manifest/part 保留          |
| `key-validation`                | 非法 bucket、路径穿越、空白 key、危险 raw encoded key 返回 400，且 DB 不写危险 key     |
| `dedupe-basic`                  | 相同内容两个 key 复用同一 `file_hash` 和 `physical_path`，通过 DB 校验                 |

说明：

1. `401`、`403`、`404` 是普通 HTTP 响应，脚本会按场景断言处理，不会因为 `requests` 异常而崩溃。
2. e2e 不把“任意非 500”视为成功；每个错误路径都有明确期望状态码。
3. `multipart-flow` 是真实分片上传，不会退化为普通小文件上传。
4. `dedupe-basic` 必须查询 `meow_storage_e2e.object_meta` 验证去重结果。

## 10. Stress workload

`run-all.py` 默认在功能场景通过后运行 `workload=all`。当前参数：

```text
concurrency=10
requests_per_worker=20
file_size_kb=64
multipart_file_size_mb=32
part_size_mb=1
duration_seconds=30
```

workload 列表：

| workload                     | 覆盖内容                                                                                           |
| ---------------------------- | -------------------------------------------------------------------------------------------------- |
| `small-object-mixed`         | 并发小对象 PUT、meta、Range、GET、DELETE                                                           |
| `same-key-race`              | 多 worker 并发覆盖同一个 key，验证服务不出现 500                                                   |
| `same-key-put-delete-race`   | 多 worker 并发 PUT/DELETE 同一个 key，验证无 500，最终存在或不存在状态均自洽，且无普通 hash orphan |
| `dedupe-race`                | 多 worker 上传相同 payload 到不同 key，并验证 DB 中 distinct `file_hash` 和 `physical_path` 都为 1 |
| `multipart-heavy`            | 单对象大分片上传、complete、Range 和完整下载                                                       |
| `multipart-concurrent-parts` | 同一 uploadId 的多个 part 并发上传                                                                 |
| `range-read-heavy`           | 并发 Range 读取                                                                                    |
| `private-read-sign-heavy`    | 并发 private signed read，包含预期 401 reject                                                      |
| `gc-with-residue`            | 构造过期 multipart upload 后调用 ADMIN GC                                                          |

stress 报告中的关键字段：

| 字段                     | 含义                                                                                       |
| ------------------------ | ------------------------------------------------------------------------------------------ |
| `totalRequests`          | 总请求数                                                                                   |
| `success`                | 2xx/3xx 请求数                                                                             |
| `failed`                 | 非 2xx/3xx 请求数                                                                          |
| `expectedRejects`        | 明确预期的拒绝，例如 private sign 篡改产生的 401，或 PUT/DELETE 竞争中对象不存在产生的 404 |
| `unexpectedFailed`       | 非预期失败数，必须为 0 才算通过                                                            |
| `validationFailures`     | workload 级 DB/文件校验失败数                                                              |
| `statusCodeDistribution` | HTTP 状态码分布                                                                            |
| `validations`            | 额外校验结果，例如 `dedupe-race`                                                           |

## 11. 报告与诊断

报告目录：

```text
target/e2e-reports/
```

文件：

| 文件                 | 内容                            |
| -------------------- | ------------------------------- |
| `server.out.log`     | Spring Boot stdout              |
| `server.err.log`     | Spring Boot stderr              |
| `server.pid`         | e2e server PID                  |
| `e2e-report.json`    | 功能场景结构化报告              |
| `e2e-report.txt`     | 功能场景摘要                    |
| `stress-report.json` | stress 结构化报告，包含 metrics |
| `stress-report.txt`  | stress 摘要                     |

失败时建议先看：

1. `target/e2e-reports/e2e-report.txt`
2. `target/e2e-reports/e2e-report.json`
3. `target/e2e-reports/stress-report.txt`
4. `target/e2e-reports/stress-report.json`
5. `target/e2e-reports/server.out.log`
6. `target/e2e-reports/server.err.log`

服务启动超时或失败时，`e2e_server.py` 会自动输出 `server.out.log` 和 `server.err.log` 的 tail。

## 12. 清理策略

每次启动前都会清理：

```text
target/e2e-storage
target/e2e-temp
target/e2e-downloads
target/e2e-reports
```

如果没有 `--keep-env`：

1. 结束后 drop `meow_e2e` 和 `meow_storage_e2e`
2. 清理 `target/e2e-storage`
3. 清理 `target/e2e-temp`
4. 清理 `target/e2e-downloads`
5. 保留 `target/e2e-reports`

如果有 `--keep-env`：

1. 保留 e2e 数据库
2. 保留 storage/temp/downloads
3. 保留 reports

`--keep-env` 适合失败诊断。诊断后可以不带 `--keep-env` 再跑一次，或手动删除 e2e 数据库和 `target/e2e-*`。

## 13. 数据库与文件路径

数据库：

```text
meow_e2e
meow_storage_e2e
```

文件路径：

```text
target/e2e-storage      OSS base path
target/e2e-temp         OSS temp path
target/e2e-downloads    e2e 下载校验文件
target/e2e-reports      e2e 报告
e2e/keys                e2e OSS RS256 key/JWKS
```

生成的密钥：

```text
e2e/keys/oss-private.pem
e2e/keys/oss-jwks.json
```

这些是本地运行产物，不允许提交。仓库只保留：

```text
e2e/keys/.gitkeep
```

## 14. 常见问题

### 14.1 缺 Python 依赖

报错示例：

```text
Missing Python dependency. Run: pip install -r scripts/e2e/requirements.txt
```

处理：

```powershell
python -m pip install -r scripts/e2e/requirements.txt
```

### 14.2 PostgreSQL 密码错误

`run-all.py` 会在启动前执行 `SELECT 1;`。如果密码错误，会在前置检查阶段失败，并提示检查 `--pg-host`、`--pg-port`、`--pg-user`、`--pg-password`。

脚本不会打印数据库密码。

### 14.3 端口 18080 被占用

处理方式：

1. 检查是否有上一轮残留 Java/Maven/Spring Boot 进程。
2. 清理残留进程。
3. 或换端口：

```powershell
python scripts\e2e\run-all.py --pg-user postgres --pg-password 你的数据库密码 --server-port 18081 --skip-stress --keep-env
```

### 14.4 Windows Maven wrapper 启动失败

当前 `mvnw.cmd` 已修复普通 `.m2` 目录下 `.Target` 为 `$null` 的情况。若仍失败，优先查看：

```text
target/e2e-reports/server.err.log
```

### 14.5 Linux/macOS wrapper 无执行权限

```sh
chmod +x mvnw scripts/e2e/run-all.sh
```

### 14.6 private read 签名 401

检查：

1. `expires` 是否是 epoch seconds。
2. 签名载荷是否是 `r:{bucket}:{key}:{expires}`。
3. HMAC secret 是否与 `MEOW_E2E_STORAGE_TOKEN_SECRET` 一致。
4. URL 编码是否没有破坏 `sign`。

### 14.7 write token 401

检查：

1. `iss=meow-oss-e2e`
2. `kid=e2e-key-1`
3. `action=oss:PutObject`
4. `bucket` 和 `key` 是否与请求路径完全一致。
5. `application-e2e.yaml` 与 `e2e_server.py` 注入的环境变量是否一致。

## 15. 与普通测试的关系

普通集成测试：

```powershell
.\mvnw.cmd test
```

使用 H2 test profile，速度快，适合作为默认回归。

OSS e2e：

```powershell
python scripts\e2e\run-all.py --pg-user postgres --pg-password 你的数据库密码 --keep-env
```

使用真实 PostgreSQL、真实 Spring Boot 进程和真实文件系统，覆盖普通测试不容易覆盖的进程启动、配置装配、跨平台脚本、token 文件资源、HTTP 状态码、并发压力和诊断报告。

两者都需要通过。e2e/stress 通过不等于 H2/MockMvc 测试必然通过；涉及 SQL 方言时必须同时跑 `.\mvnw.cmd test` 验证。

## 16. 未来计划

1. 增加 soak 测试

新增参数：

--duration-seconds 300
--workload small-object-mixed

目标：

持续 5-10 分钟混合读写删
观察 unexpectedFailed
观察 target/e2e-storage orphan
观察 DB 行数 2. 增加 orphan validation 到 stress report

你已经手动做了 orphan 核查。建议自动化：

ordinary object hash files count
distinct object_meta file_hash count
orphan_object_files count

写入 stress-report.json。

3. 增加大文件等级参数

例如：

multipart_file_size_mb = 128 / 512 / 1024

默认不跑，手动启用。

4. 增加 DB 指标采样

压测前后记录：

SELECT COUNT(_) FROM object_meta;
SELECT COUNT(_) FROM multipart*upload;
SELECT COUNT(*) FROM multipart*upload_part;
SELECT COUNT(*) FROM object_part;

用于确认是否有残留。

## 17. 新增持久化与完整性验收命令（2026-05-13）

以下命令均在 `backend` 目录执行，仍然使用真实 Spring Boot、真实 PostgreSQL 和真实文件系统。

### 17.1 功能 e2e

```powershell
python scripts/e2e/run-all.py --pg-user postgres --pg-password 你的数据库密码 --skip-stress --keep-env
```

### 17.2 功能 + integrity

```powershell
python scripts/e2e/run-all.py --pg-user postgres --pg-password 你的数据库密码 --skip-stress --include-integrity --keep-env
```

### 17.3 功能 + 持久化

```powershell
python scripts/e2e/run-all.py --pg-user postgres --pg-password 你的数据库密码 --skip-stress --include-persistence --keep-env
```

### 17.4 功能 + 持久化 + integrity + stress

```powershell
python scripts/e2e/run-all.py --pg-user postgres --pg-password 你的数据库密码 --include-persistence --include-integrity --keep-env
```

### 17.5 PostgreSQL 服务重启测试

Windows 示例：

```powershell
python scripts/e2e/run-all.py --pg-user postgres --pg-password 你的数据库密码 --skip-stress --include-persistence --keep-env --pg-stop-command "net stop postgresql-x64-16" --pg-start-command "net start postgresql-x64-16"
```

Linux 示例：

```sh
python scripts/e2e/run-all.py --pg-user postgres --pg-password 你的数据库密码 --skip-stress --include-persistence --keep-env --pg-stop-command "sudo systemctl stop postgresql" --pg-start-command "sudo systemctl start postgresql"
```

注意事项：

1. `--pg-stop-command` 和 `--pg-start-command` 不会默认执行，只有显式同时传入时才会执行。
2. 只有明确知道本机 PostgreSQL 服务名时才使用数据库重启测试。
3. 不要在共享数据库或生产数据库上运行 e2e。
4. `--persistence-only` 会先 clean/recreate/schema/keys/start server，再只运行持久化 seed 和重启验证，不跑普通功能 e2e/stress。

### 17.6 新报告

新增报告仍写入 `target/e2e-reports/`：

| 文件                                                     | 内容                                                                                       |
| -------------------------------------------------------- | ------------------------------------------------------------------------------------------ |
| `integrity-report-*.json` / `integrity-report-*.txt`     | DB 与物理文件一致性、hash/size、路径逃逸、orphan 文件检查                                  |
| `persistence-manifest.json`                              | 持久化 seed 阶段记录的对象指纹、DB 元数据和物理路径                                        |
| `persistence-report-*.json` / `persistence-report-*.txt` | Spring Boot / PostgreSQL 重启后的对象可访问性、Range、HEAD、private sign 与 DB/FS 指纹验证 |
