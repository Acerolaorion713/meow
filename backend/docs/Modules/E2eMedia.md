# Media E2E 模块

代码位置：`backend/scripts/media-e2e`

`backend/scripts/media-e2e` 是 Media “上传到播放”闭环的 Python 黑盒 E2E。它和 `backend/scripts/e2e` 分开维护；后者仍然是 OSS 数据面 E2E，不迁移、不重命名、不削弱原有覆盖。

## 覆盖范围

支持三种模式：

- `fake`：适合 Windows 和 CI。脚本启动真实 backend 进程，调用真实 HTTP API，backend 内部使用 `FakeMediaClient`。该模式验证 Resource upload session、后端签发 writeToken、真实 `/file/**` PUT、complete、review approve、media sync、workspace 播放 DTO。fake media 只登记数据库输出，不写真实 public HLS/poster 对象。
- `fake-uds`：仅 Linux/WSL。脚本启动 Python Unix Domain Socket fake media server，backend 使用真实 `SocketMediaClient` 走 protobuf frame 通信。
- `real-media`：仅 Linux/WSL。使用真实 `media_service`、真实 `media.sock`、真实 `/internal/file/**` media internal token 链路，并验证 public 播放对象可读取。

主链路：

```text
POST /api/auth/login
POST /api/resources/upload-sessions
PUT  /file/**
POST /api/resources/upload-sessions/{uploadSessionId}/complete
POST /api/tutorials/{tutorialId}/review/approve
POST /api/media/pipelines/{pipelineId}/sync
GET  /api/tutorials/{tutorialId}/workspace
```

负例覆盖：

- public workspace 携带无效 `Authorization` 返回 `401`。
- 非 owner 创建 upload session 返回 `403`。
- 非 admin review approve 返回 `403`。
- 非 admin media sync 返回 `403`。

## 运行方式

先安装 OSS E2E 也使用的 Python 依赖：

```bash
python -m pip install -r backend/scripts/e2e/requirements.txt
```

Windows fake：

```powershell
python backend/scripts/media-e2e/run_e2e.py --mode fake --platform windows --start-db --start-backend --pg-user postgres --pg-password <password>
```

WSL/Linux fake UDS：

```bash
python backend/scripts/media-e2e/run_e2e.py --mode fake-uds --platform linux --start-db --start-backend --pg-user postgres --pg-password "$PGPASSWORD"
```

WSL/Linux real media：

```bash
python backend/scripts/media-e2e/fixtures/generate_tiny_video.py backend/scripts/media-e2e/fixtures/tiny.mp4
python backend/scripts/media-e2e/run_e2e.py --mode real-media --platform linux --start-db --start-backend --media-socket /tmp/meow-media.sock --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 --pg-user postgres --pg-password "$PGPASSWORD"
```

脚本目录下也提供封装入口：

- `scripts/run_windows_fake.ps1`
- `scripts/run_linux_fake_uds.sh`
- `scripts/run_linux_real_media.sh`

## 参数

`run_e2e.py` 支持：

- `--mode fake|fake-uds|real-media`
- `--platform auto|windows|linux`
- `--backend-url`，默认 `http://localhost:18080`
- `--start-db`，重建并初始化 e2e PostgreSQL 数据库
- `--start-backend`，从 `backend/` 启动 Spring Boot
- `--skip-build`，跳过 `mvnw -DskipTests package`
- `--media-socket`，`real-media` 必填，`fake-uds` 可选
- `--fixture-video`，`real-media` 必填
- `--fixture-subtitle`，默认 `fixtures/zh.srt`
- `--keep-running`，测试结束后保留 backend 进程
- `--verbose`
- `--timeout-seconds`，默认 `180`
- `--profile`，默认 `e2e`
- `--pg-host`、`--pg-port`、`--pg-user`、`--pg-password`

## 数据库

仓库当前没有 docker compose 文件。`--start-db` 沿用现有 OSS E2E 的方式：PostgreSQL 服务必须已经启动，并且 `psql` 能连接；脚本负责重建数据库和应用 schema。

脚本会重建：

- `meow_e2e`：identity schema
- `meow_content_e2e`：content/media/resource schema 和 PostgreSQL partial indexes
- `meow_record_e2e`：record schema
- `meow_storage_e2e`：OSS storage schema

backend 会通过 `MEOW_E2E_*_DB_URL` 等环境变量连接这些库。OSS 本地文件写入：

- `backend/target/media-e2e-storage`
- `backend/target/media-e2e-temp`

backend 日志写入：

- `backend/target/media-e2e-reports/backend.out.log`
- `backend/target/media-e2e-reports/backend.err.log`

## 鉴权与凭据

Media E2E 主链路不手写用户 JWT，也不手写 OSS writeToken。

- 用户通过 `POST /api/auth/register` 创建。
- accessToken 通过 `POST /api/auth/login` 获取。
- 测试用户密码固定为 `123456`。
- 默认用户名每次运行都会带唯一后缀，前缀为 `media_author_`、`media_admin_`、`media_other_`。
- admin 用户先通过 Auth API 注册，再由 seed SQL 提升为 `ADMIN`，然后重新登录，确保 accessToken 中包含 admin role。
- Resource writeToken 只来自 `POST /api/resources/upload-sessions`。
- `/file/**` PUT 使用 Resource API 返回的 `Authorization: Bearer <writeToken>`。
- `real-media` 中 `/internal/file/**` 由真实 `media_service` 访问；Python 主链路不替 media_service 访问 `/internal/file/**`。

e2e profile 使用本地测试 RSA credential key，路径为 `backend/e2e/keys`。如果缺失，脚本会生成：

- `credential-private-encrypted.pem`
- `credential-jwks.json`

该测试私钥只用于本地/e2e。生产私钥不能提交。e2e issuer、audience、purpose、action 会配置为让 `CredentialService` 签发的 RS256 writeToken 被 OSS verifier 接受。

现有 OSS E2E 脚本仍可以构造底层 token，因为它们直接测试 OSS verifier。Media E2E 不复用这种模式。

## Fake UDS

`fake-uds` 会从 `media/proto/media_service.proto` 生成 Python protobuf 到：

```text
backend/target/media-e2e-python-proto
```

该模式需要 `grpcio-tools` 或 `protoc`。

frame 协议：

```text
4-byte big-endian length + protobuf MediaRpcRequest/MediaRpcResponse bytes
```

fake UDS server 支持：

- `submit_pipeline` -> `QUEUED`
- `get_pipeline_status` -> `SUCCEEDED`
- `list_pipeline_events`
- `cancel_pipeline`

## Real Media

`real-media` 会在 socket 或 fixture video 缺失时直接失败，不静默跳过。

运行前需要准备：

- WSL/Linux
- 已启动的真实 `media_service`
- 可访问的 `media.sock`
- backend 配置 `MEOW_MEDIA_ENABLED=true`
- backend 配置 `MEOW_MEDIA_SYNC_ENABLED=true`
- backend 配置 `MEOW_MEDIA_SOCKET_PATH=<media.sock>`
- 可用的 `/internal/file/**` media internal token 配置
- backend 和 media_service 都能读写本地 OSS storage
- 真实可转码的 tiny MP4 fixture

该模式会验证 workspace 返回的播放 URL，并尝试通过 public `/file/**` GET 读取 playback、poster、subtitle 输出对象。

## 常见问题

- `psql` 不存在或连接失败：先启动 PostgreSQL，并传入正确的 `--pg-*` 参数。
- backend 未 ready：查看 `target/media-e2e-reports/backend.out.log` 和 `backend.err.log`。
- Auth 失败：确认 e2e schema 已重建，backend 使用 `e2e` profile。
- complete upload HEAD 失败：确认 `/file/**` PUT 使用的是 Resource API 返回的 writeToken，并且 PUT 返回 200。
- invalid token 401：public workspace 带无效 `Authorization` 时应返回 401，这是预期行为。
- `media.sock` 缺失：`real-media` 必须提供；`fake-uds` 的 socket 由脚本创建。
- protobuf 生成失败：安装 `grpcio-tools` 或 `protoc`。
- media internal token invalid：真实 `media_service` 与 backend 的 internal-auth JWKS、issuer、audience 必须匹配。
- workspace 没有 playbackUrl：检查 media pipeline 状态和 backend 日志。

## 与 JUnit 的关系

JUnit 覆盖 service、DataGateway、MockMvc 和 fake service-level 行为。Python Media E2E 覆盖真实 backend 进程、真实 HTTP、真实 `/file/**` PUT。`real-media` 是显式 opt-in，不进入普通 `mvnw test`。
