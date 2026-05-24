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

### 自动启动 media_service

`real-media` 支持通过 `--start-media` 自动启动真实 Go `media_service`。未传 `--start-media` 时仍沿用手动 socket 模式，要求 `--media-socket` 已存在并可连接。

新增参数：

- `--start-media`：自动启动真实 `media_service`。
- `--media-command`：从 `media/` 目录执行的启动命令，默认 `go run ./cmd/media_service`。
- `--media-home`：`MEOW_MEDIA_HOME`，默认 `backend/target/media-e2e/media-home`。
- `--media-state-path`：`MEOW_MEDIA_STATE_PATH`，默认 `<media-home>/state/media.db`。
- `--media-storage-backend`：`MEOW_MEDIA_STORAGE_BACKEND`，默认 `oss`；只有 `oss` 可视为 real-media OSS 验收。
- `--keep-media`：测试后保留 media 进程。
- `--keep-env`：保留 backend/media 进程、storage、socket、logs 和运行目录。
- `--media-start-timeout-seconds`：等待 socket ready 的时间，默认 60。
- `--media-log-dir`：media 日志目录，默认 `backend/target/media-e2e-reports`。

自动启动会对齐：

- backend：`MEOW_MEDIA_ENABLED=true`、`MEOW_MEDIA_SYNC_ENABLED=true`、`MEOW_MEDIA_SOCKET_PATH=<media.sock>`。
- media：`MEOW_MEDIA_HOME`、`MEOW_MEDIA_SOCKET_PATH`、`MEOW_MEDIA_STATE_PATH`、`MEOW_MEDIA_STORAGE_BACKEND=oss`。
- OSS backend：`MEOW_MEDIA_OSS_ENDPOINT=<backend-url>`、`MEOW_MEDIA_OSS_INTERNAL_BASE_URL=<backend-url>/internal/file`。
- Resource writeToken：继续使用 e2e credential key。
- Media internal token：使用独立 e2e media key，issuer `meow-media-e2e`，audience `meow-oss-internal`，kid `e2e-media-internal-key-1`。
- backend `/internal/file/**` verifier：使用同一套 media internal JWKS。

自动启动命令示例：

```bash
backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py \
  --mode real-media \
  --platform linux \
  --start-db \
  --start-backend \
  --start-media \
  --media-socket "$(pwd)/backend/target/media-e2e/media.sock" \
  --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

通过标准：

- `media.sock` 存在且可连接。
- backend 使用真实 `SocketMediaClient`。
- `submit_pipeline` 成功。
- media 通过 `/internal/file/**` 读取 private raw source。
- media 写出 public HLS、poster、WebVTT。
- sync 后 DB video 为 READY。
- workspace 返回 playback/poster/vtt。
- playback/poster/vtt 均可通过 public `/file/**` GET。

失败诊断重点：

- Go toolchain 缺失。
- media service build/start failed。
- socket 未创建或不可连接。
- internal token issuer/audience/kid/JWKS/private key 不匹配。
- storage backend 不是 `oss` 或 backend URL 不可达。
- fixture 缺失或不是有效视频；当前 generator 会生成 8 秒 320x180 H.264/AAC MP4，以保证封面抽取和 HLS 生成稳定。
- pipeline FAILED。
- public output missing 或 `/file/**` GET 失败。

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

## 2026-05-24 WSL 验证记录

### Clean Test 基线

WSL/Linux 下 `SocketMediaClientContractTest` 应运行 Unix Domain Socket 合约测试，因此 skipped 数量比 Windows 少 1 是正常现象：

- Windows clean test：231 tests，skipped 3。
- WSL/Linux clean test：`SocketMediaClientContractTest` 运行，`SchemaConstraintsIntegrationTest` skipped 2。
- 本轮最终 WSL/Linux `./mvnw clean test`：237 tests，failures 0，errors 0，skipped 2。

`MediaDataGatewayQueryTest.activeMediaPipelineQueryShouldFilterSortAndClampLimit` 已修正测试夹具：

- 不再使用固定 `pipeline_id`，每个 pipeline id 带本轮唯一后缀。
- 不再在同一个 video 下构造 `CREATED`、`QUEUED`、`RUNNING` 多个 active pipeline。
- 每个 pipeline 使用不同 video，测试状态与 PostgreSQL `uk_media_pipelines_video_active` 生产约束一致。
- 断言继续覆盖 active 状态过滤、terminal 状态排除、`updated_at` 排序、`limit=2`、`limit=0` clamp 到 1、`limit=999` clamp 到最大值。

### Python Media E2E 实测结果

环境：WSL/Linux，真实 PostgreSQL，真实 backend 进程，真实 Auth API。主链路通过 Resource API 获取 writeToken，使用 writeToken PUT `/file/**`，随后 complete、approve、sync，并验证 workspace playable。

fake mode：

```bash
python3 backend/scripts/media-e2e/run_e2e.py --mode fake --platform linux --start-db --start-backend --pg-user postgres --pg-password funare --verbose
```

结果：PASS。该模式使用 backend `FakeMediaClient`，fake media 只登记数据库输出；public output GET 不作为 fake mode 的通过条件。

fake-uds mode：

```bash
python3 -m venv backend/target/media-e2e-venv
backend/target/media-e2e-venv/bin/python -m pip install -r backend/scripts/e2e/requirements.txt grpcio-tools
backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py --mode fake-uds --platform linux --start-db --start-backend --pg-user postgres --pg-password funare --verbose
```

结果：PASS。脚本通过 `grpcio-tools` 生成 Python protobuf，启动 fake UDS server，创建 `backend/target/media-e2e/media.sock`，backend 使用 `MEOW_MEDIA_ENABLED=true` 和真实 `SocketMediaClient` 连接 fake socket。`submit_pipeline`、`get_pipeline_status`、`cancel_pipeline` 的 4-byte big-endian frame 通信正常，sync 后 DB 为 READY，workspace playable。

real-media manual socket entry check：

```bash
backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py --mode real-media --platform linux --start-db --start-backend --media-socket /tmp/meow-media.sock --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 --pg-user postgres --pg-password funare --verbose
```

结果：该手动 socket 入口按预期失败，原因是 `/tmp/meow-media.sock` 不存在。该记录只说明未提供现成 socket 时脚本会严格失败；真实验收结果以后续 `--start-media` auto-start PASS 记录为准。

### P0 行为约定

`MediaClientException` 不返回 500。全局异常处理兜底映射为 HTTP 409、API code `40937`；`TutorialMediaService.approveReview` 在 review approve 事务提交后调用 media submit，若 submit 失败也转换为 `40937`。审核 `APPROVED` 是已经落库的业务事实，media submit 失败由后续 retry/admin repair 处理；当前不把外部 Media RPC 放进 review DB transaction。

active pipeline 并发保护分两层：

- 应用层 `countActiveByVideoId` 是快速预检查。
- PostgreSQL partial unique index `uk_media_pipelines_video_active` 是最终并发保护。
- `MediaTxExecutor.createMediaPipeline` 会把 active video unique conflict 转为 `ActivePipelineExists`，把 `pipeline_id` unique conflict 转为 `AlreadyExists`，上层按业务冲突返回 409，不让 DB duplicate conflict 冒泡成 500。
- `DataGatewayMediaPipelinePort.create` 不再把 `AlreadyExists` 当成成功；duplicate `pipeline_id` 会和 active pipeline conflict 一样转为业务冲突，approve review 返回 `40937`，不会继续静默调用 media submit。

Resource upload session DTO 增加基础 Jakarta Validation：

- `resourceType`、`ownerType`、`purpose`、`fileName` 必填且非空。
- `ownerId` 必须为正数。
- `fileName`、`contentType` 最大长度 255。
- `sizeBytes` 必须大于等于 0。
- `sha256` 必须为 64 位十六进制字符串。
- `metadata` 仍允许为空，source video 最小请求不需要 metadata。

Service 层继续负责 purpose、owner、subtitle language/format 等语义校验；DTO 层只做基础形状校验。

### 2026-05-24 real-media auto-start 记录

本轮执行：

```bash
env PATH=/usr/local/go/bin:/usr/bin:/bin:/usr/sbin:/sbin backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py --mode real-media --platform linux --start-db --start-backend --start-media --media-socket /home/funare/Meow/backend/target/media-e2e/media.sock --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 --pg-user postgres --pg-password funare --verbose
```

结果：PASS。

该运行启动真实 backend 与真实 Go `media_service`，创建并连接 `media.sock`，通过真实 `SocketMediaClient` submit pipeline，media 通过 `/internal/file/**` 读取 private source/subtitle，写出 public HLS/poster/WebVTT，sync 后 DB 为 READY，workspace 返回 playback/poster/vtt，且 public `/file/**` GET playback、poster、subtitle 均返回 200。

脚本也从单次 sync 改为 real-media 下轮询 sync，避免真实 pipeline 尚处于 `RUNNING` 时误判失败。
