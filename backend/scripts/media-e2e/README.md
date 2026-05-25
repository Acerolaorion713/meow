# Media E2E

本目录包含 Media 的 Python 黑盒 E2E 套件：

```text
backend/scripts/media-e2e
```

旧的 OSS 数据面 E2E 仍位于 `backend/scripts/e2e`。

## 模式

- `real-media`：Media 功能验收路径。它会运行真实 backend 进程、真实 Go `media_service`、真实 `media.sock`、真实 `/internal/file/**` 访问，并通过公开 `/file/**` 读取输出文件。
- `fake-uds`：Linux/WSL 下的 UDS/protobuf framing 诊断路径。它会启动 Python UDS server，并强制 backend 仍然走 `SocketMediaClient`；它不是 Media 功能验收路径。

生产代码不再提供 `FakeMediaClient` 或 `meow.media.fake.enabled`。Controller/service 测试仍可使用 `MockBean<MediaClient>` 或 test-only stub；这不会重新引入生产 fake 路径。

## 推荐命令

real media 验收：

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

UDS/protobuf 诊断：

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

## 依赖

安装已有 OSS E2E 的 Python 依赖：

```bash
python3 -m venv backend/target/media-e2e-venv
backend/target/media-e2e-venv/bin/python -m pip install -r backend/scripts/e2e/requirements.txt grpcio-tools
```

real media 验收还需要：

- Linux/WSL。
- Go 工具链，用于默认命令 `go run ./cmd/media_service`。
- 可通过 `psql` 访问的 PostgreSQL。
- `tiny.mp4` fixture，或者安装 `ffmpeg` 以便脚本自动生成。
- backend e2e credential key，用于 Resource writeToken 签名。
- 独立的 Media internal-token key，并且 media signer 与 backend `/internal/file/**` verifier 配置一致。
- `media_service` 可以访问的 backend URL。
- `MEOW_MEDIA_STORAGE_BACKEND=oss`，用于真正验证 `/internal/file/**` 链路。

## Real Media 自动启动

`--start-media` 会从仓库的 `media/` 目录启动 Go `media_service`。手动 socket 模式仍然可用：如果不传 `--start-media`，`real-media` 要求 `--media-socket` 已存在且可连接。

real media 参数：

- `--start-media`：自动启动真实 `media_service`。
- `--media-command`：从 `media/` 目录运行的命令；默认是 `go run ./cmd/media_service`。
- `--media-home`：`MEOW_MEDIA_HOME`；默认是 `backend/target/media-e2e/media-home`。
- `--media-state-path`：`MEOW_MEDIA_STATE_PATH`；默认是 `<media-home>/state/media.db`。
- `--media-storage-backend`：`MEOW_MEDIA_STORAGE_BACKEND`；默认是 `oss`。只有 `oss` 可视为 real-media OSS 验收。
- `--keep-media`：保留自动启动的 media 进程，并保留它的 `media_home` 和 socket。
- `--keep-env`：保留 backend/media 进程、storage、socket、logs 和运行目录，便于调试。
- `--media-start-timeout-seconds`：等待 `media.sock` 可连接的时间；默认是 60。
- `--media-log-dir`：可选日志目录；默认是 `backend/target/media-e2e-reports`。

自动启动时的环境对齐：

- backend 会收到 `MEOW_MEDIA_ENABLED=true`、`MEOW_MEDIA_SYNC_ENABLED=true` 和 `MEOW_MEDIA_SOCKET_PATH=<media.sock>`。
- media 会收到 `MEOW_MEDIA_HOME`、`MEOW_MEDIA_SOCKET_PATH`、`MEOW_MEDIA_STATE_PATH` 和 `MEOW_MEDIA_STORAGE_BACKEND=oss`。
- media 会收到 `MEOW_MEDIA_OSS_ENDPOINT=<backend-url>` 和 `MEOW_MEDIA_OSS_INTERNAL_BASE_URL=<backend-url>/internal/file`。
- Resource writeToken 签名使用 e2e credential key。
- Media internal token 签名使用独立的 e2e media key：issuer `meow-media-e2e`，audience `meow-oss-internal`，kid `e2e-media-internal-key-1`。
- backend 使用匹配的 media internal JWKS 校验 `/internal/file/**`。

通过标准：

- `media.sock` 存在，并接受 Unix Domain Socket 连接。
- backend 使用 `SocketMediaClient`。
- `submit_pipeline` 成功提交到真实 media。
- media 通过 `/internal/file/**` 读取 private raw source。
- media 写出公开 HLS、poster 和 WebVTT 输出。
- sync 将 DB 中的视频状态更新为 READY。
- workspace 返回 playback、poster 和 subtitle URL。
- playback、poster 和 subtitle 输出都可以通过公开 `/file/**` GET 成功读取。

失败诊断：

- `go executable was not found`：安装 Go，或传入可工作的 `--media-command`。
- `media socket did not become connectable`：检查 `media.out.log` 和 `media.err.log`。
- internal token invalid：检查 issuer、audience、kid、private key 和 backend media JWKS。
- storage mismatch：确认 media 使用 `oss`，backend URL 可访问，并且 `/internal/file/**` 指向同一个 backend。
- fixture invalid or missing：提供 `tiny.mp4` 或安装 `ffmpeg`；生成器会创建一个 8 秒、320x180、H.264/AAC 的 MP4，使封面提取和 HLS 生成保持稳定。
- pipeline failed 或 output missing：检查 backend logs、media logs、workspace response 和公开输出 URL。

## 2026-05-24 状态

WSL/Linux real-media auto-start 已在 PATH 中包含 Go 和 ffmpeg 的环境下执行：

```bash
env PATH=/usr/local/go/bin:/usr/bin:/bin:/usr/sbin:/sbin backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py --mode real-media --platform linux --start-db --start-backend --start-media --media-socket "$(pwd)/backend/target/media-e2e/media.sock" --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 --pg-user postgres --pg-password "$PGPASSWORD" --verbose
```

结果：PASS。

该运行启动了真实 backend 和真实 Go `media_service`，创建了可连接的 `media.sock`，提交了真实 pipeline，通过 `/internal/file/**` 读取 private source/subtitle 输入，生成了公开 HLS/poster/WebVTT 输出，将 DB 同步为 READY，验证了 workspace playback URL，并成功通过公开 `/file/**` 拉取 playback、poster 和 subtitle 输出。
