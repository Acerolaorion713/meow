# Media E2E 模块

代码位置：`backend/scripts/media-e2e`

`backend/scripts/media-e2e` 是 Media “上传到播放”闭环的 Python 黑盒 E2E。它和 `backend/scripts/e2e` 分开维护；后者仍然是 OSS 数据面 E2E，不迁移、不重命名、不削弱原有覆盖。

## 验收定位

当前 Media 功能验收主路径是 `real-media`：

- 启动真实 backend 进程。
- 启动真实 Go `media_service`。
- backend 使用真实 `SocketMediaClient` 连接真实 `media.sock`。
- media 通过 `/internal/file/**` 读取 private raw source/subtitle。
- media 写出 public HLS、poster、WebVTT。
- workspace 返回 playback/poster/vtt。
- public `/file/**` GET 可读取输出对象。

`fake-uds` 仅保留为 Linux/WSL UDS/protobuf diagnostic。它启动 Python UDS server，用于验证 4-byte big-endian protobuf frame 和 `SocketMediaClient` 合约，不作为 Media 功能验收。

生产代码不再提供 `FakeMediaClient` 或 `meow.media.fake.enabled`。Controller/Service/JUnit 测试仍可使用 `MockBean<MediaClient>` 或 test-only stub；这是单元/切片测试隔离，不是生产 fake media。

## 主链路

```text
POST /api/auth/login
POST /api/resources/upload-sessions
PUT  /file/**
POST /api/resources/upload-sessions/{uploadSessionId}/complete
POST /api/tutorials/{tutorialId}/review/approve
POST /api/media/pipelines/{pipelineId}/sync
GET  /api/tutorials/{tutorialId}/workspace
GET  /file/public/videos/{videoId}/...
```

负例覆盖：

- public workspace 携带无效 `Authorization` 返回 `401`。
- 非 owner 创建 upload session 返回 `403`。
- 非 admin review approve 返回 `403`。
- 非 admin media sync 返回 `403`。

## 运行方式

先安装 OSS E2E 也使用的 Python 依赖：

```bash
python3 -m venv backend/target/media-e2e-venv
backend/target/media-e2e-venv/bin/python -m pip install -r backend/scripts/e2e/requirements.txt grpcio-tools
```

real-media acceptance：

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

fake-uds diagnostic：

```bash
backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py \
  --mode fake-uds \
  --platform linux \
  --start-db \
  --start-backend \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

脚本目录下仍提供封装入口：

- `scripts/run_linux_fake_uds.sh`
- `scripts/run_linux_real_media.sh`

## 参数

`run_e2e.py` 支持：

- `--mode fake-uds|real-media`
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

real-media auto-start 额外支持：

- `--start-media`
- `--media-command`，默认 `go run ./cmd/media_service`
- `--media-home`，默认 `backend/target/media-e2e/media-home`
- `--media-state-path`，默认 `<media-home>/state/media.db`
- `--media-storage-backend`，默认 `oss`；只有 `oss` 可视为 real-media OSS 验收
- `--keep-media`，保留 auto-start 的 `media_service` 进程及其 `media_home`/socket
- `--keep-env`，保留 backend/media 进程、storage、socket、logs 与运行目录
- `--media-start-timeout-seconds`，默认 60
- `--media-log-dir`

## 数据库与凭据

`--start-db` 会重建：

- `meow_e2e`：identity schema
- `meow_content_e2e`：content/media/resource schema 和 PostgreSQL partial indexes
- `meow_record_e2e`：record schema
- `meow_storage_e2e`：OSS storage schema

Media E2E 主链路不手写用户 JWT，也不手写 OSS writeToken：

- 用户通过 `POST /api/auth/register` 创建。
- accessToken 通过 `POST /api/auth/login` 获取。
- Resource writeToken 只来自 `POST /api/resources/upload-sessions`。
- `/file/**` PUT 使用 Resource API 返回的 `Authorization: Bearer <writeToken>`。
- `real-media` 中 `/internal/file/**` 由真实 `media_service` 访问；Python 主链路不替 media_service 访问 `/internal/file/**`。

e2e profile 使用本地测试 RSA credential key，路径为 `backend/e2e/keys`。如果缺失，脚本会生成 credential key 和独立 media internal-token key。测试私钥只用于本地/e2e，生产私钥不能提交。

## Real Media Auto Start

`--start-media` 自动启动真实 Go `media_service`。未传 `--start-media` 时仍沿用手动 socket 模式，要求 `--media-socket` 已存在并可连接。

自动启动会对齐：

- backend：`MEOW_MEDIA_ENABLED=true`、`MEOW_MEDIA_SYNC_ENABLED=true`、`MEOW_MEDIA_SOCKET_PATH=<media.sock>`。
- media：`MEOW_MEDIA_HOME`、`MEOW_MEDIA_SOCKET_PATH`、`MEOW_MEDIA_STATE_PATH`、`MEOW_MEDIA_STORAGE_BACKEND=oss`。
- OSS backend：`MEOW_MEDIA_OSS_ENDPOINT=<backend-url>`、`MEOW_MEDIA_OSS_INTERNAL_BASE_URL=<backend-url>/internal/file`。
- Resource writeToken：继续使用 e2e credential key。
- Media internal token：使用独立 e2e media key，issuer `meow-media-e2e`，audience `meow-oss-internal`，kid `e2e-media-internal-key-1`。
- backend `/internal/file/**` verifier：使用同一套 media internal JWKS。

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
- fixture 缺失或不是有效视频；generator 会生成 8 秒 320x180 H.264/AAC MP4，以保证封面抽取和 HLS 生成稳定。
- pipeline FAILED。
- public output missing 或 `/file/**` GET 失败。

## Fake UDS Diagnostic

`fake-uds` 会从 `media/proto/media_service.proto` 生成 Python protobuf 到：

```text
backend/target/media-e2e-python-proto
```

frame 协议：

```text
4-byte big-endian length + protobuf MediaRpcRequest/MediaRpcResponse bytes
```

fake UDS server 支持：

- `submit_pipeline` -> `QUEUED`
- `get_pipeline_status` -> `SUCCEEDED`
- `list_pipeline_events`
- `cancel_pipeline`

该模式只证明 backend 能通过真实 `SocketMediaClient` 与 UDS/protobuf endpoint 通信。它不写真实 public HLS/poster/VTT，不作为 Media 功能验收。

## 与 JUnit 的关系

JUnit 覆盖 service、DataGateway、MockMvc 和 test-only stub 行为。MockMvc/MockBean 仍用于 Controller/Service 层快速回归。Python `real-media` 覆盖真实 backend 进程、真实 HTTP、真实 `/file/**` PUT、真实 media worker 和真实 public 输出读取。

## 2026-05-24 WSL 验证记录

### Clean Test

WSL/Linux 下 `SocketMediaClientContractTest` 应运行 Unix Domain Socket 合约测试，因此 skipped 数量比 Windows 少 1 是正常现象：

- Windows clean test：231 tests，skipped 3。
- WSL/Linux clean test：`SocketMediaClientContractTest` 运行，`SchemaConstraintsIntegrationTest` skipped 2。
- 本轮 WSL/Linux `./mvnw clean test`：237 tests，failures 0，errors 0，skipped 2。

`MediaDataGatewayQueryTest.activeMediaPipelineQueryShouldFilterSortAndClampLimit` 已修正测试夹具：

- 不再使用固定 `pipeline_id`，每个 pipeline id 带本轮唯一后缀。
- 不再在同一个 video 下构造 `CREATED`、`QUEUED`、`RUNNING` 多个 active pipeline。
- 每个 pipeline 使用不同 video，测试状态与 PostgreSQL `uk_media_pipelines_video_active` 生产约束一致。
- 断言继续覆盖 active 状态过滤、terminal 状态排除、`updated_at` 排序、limit clamp。

### Python Media E2E

环境：WSL/Linux，真实 PostgreSQL，真实 backend 进程，真实 Auth API。主链路通过 Resource API 获取 writeToken，使用 writeToken PUT `/file/**`，随后 complete、approve、sync。

fake-uds diagnostic：

```bash
backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py --mode fake-uds --platform linux --start-db --start-backend --pg-user postgres --pg-password "$PGPASSWORD" --verbose
```

结果：PASS。脚本通过 `grpcio-tools` 生成 Python protobuf，启动 fake UDS server，创建 `backend/target/media-e2e/media.sock`，backend 使用 `MEOW_MEDIA_ENABLED=true` 和真实 `SocketMediaClient` 连接 fake socket。`submit_pipeline`、`get_pipeline_status`、`cancel_pipeline` 的 4-byte big-endian frame 通信正常，sync 后 DB 为 READY，workspace playable。该结果是 diagnostic，不是 Media 功能验收。

real-media auto-start acceptance：

```bash
env PATH=/usr/local/go/bin:/usr/bin:/bin:/usr/sbin:/sbin backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py --mode real-media --platform linux --start-db --start-backend --start-media --media-socket "$(pwd)/backend/target/media-e2e/media.sock" --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 --pg-user postgres --pg-password "$PGPASSWORD" --verbose
```

结果：PASS。

该运行启动真实 backend 与真实 Go `media_service`，创建并连接 `media.sock`，通过真实 `SocketMediaClient` submit pipeline，media 通过 `/internal/file/**` 读取 private source/subtitle，写出 public HLS/poster/WebVTT，sync 后 DB 为 READY，workspace 返回 playback/poster/vtt，且 public `/file/**` GET playback、poster、subtitle 均返回 200。

## P0 行为约定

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
