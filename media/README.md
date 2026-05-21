# Media

Media 是 Meow 的独立 Go 服务，负责执行视频处理 pipeline。控制面通过 Unix Domain Socket + Protobuf Frame RPC 对外提供能力。完整请求/响应契约、字段语义和调用示例见 [docs/SocketApi.md](./docs/SocketApi.md)。

## 运行目录

默认运行目录位于仓库内 `.runtime`，核心路径如下：

- `.runtime/sockets/media.sock`
- `.runtime/state/media.db`
- `.runtime/inputs`
- `.runtime/workspaces`
- `.runtime/objects`

## 启动方式

在 `media` 目录执行：

```bash
go run ./cmd/media_service
```

可通过环境变量覆盖路径：

- `MEOW_MEDIA_HOME`: Media 运行根目录。
- `MEOW_MEDIA_SOCKET_PATH`: UDS socket 文件路径。
- `MEOW_MEDIA_STATE_PATH`: SQLite 状态库路径。

## Storage Backend

Media 支持 local 与 oss 两种 backend。

### local backend

- 输入目录：`MEOW_MEDIA_INPUTS_PATH`（默认 `.runtime/inputs`）
- 输出目录：`MEOW_MEDIA_OBJECTS_PATH`（默认 `.runtime/objects`）
- local 输入对象路径：`videos/{id}/raw/source.{ext}`
- local 输出对象前缀：`videos/{id}/`

### oss backend

- 原始输入对象：`private/videos/{id}/raw/source.{ext}`
- 发布输出对象前缀：`public/videos/{id}/`
- OSS internal token 需要完整配置：
  - `MEOW_OSS_INTERNAL_TOKEN_ISSUER`
  - `MEOW_OSS_INTERNAL_TOKEN_AUDIENCE`
  - `MEOW_OSS_INTERNAL_TOKEN_SECRET`
  - `MEOW_OSS_INTERNAL_TOKEN_EXPIRES_SECONDS`

## media_client 调试

在 `media` 目录执行：

```bash
go run ./cmd/media_client submit_pipeline 1111 private videos/1111/raw/source.mp4 public videos/1111/
go run ./cmd/media_client submit_local_hls 1111
go run ./cmd/media_client get_pipeline_status <pipeline_id>
go run ./cmd/media_client list_pipeline_events <pipeline_id>
go run ./cmd/media_client cancel_pipeline <pipeline_id>
```

`submit_pipeline` 是正式提交入口；提交成功返回 `PIPELINE_STATUS_QUEUED`，后续通过 `get_pipeline_status` 和 `list_pipeline_events` 观察执行结果。

## 默认 Pipeline

默认 pipeline stage 顺序（含依赖）由调用方在 `submit_pipeline` 中显式传入，正式阶段类型为：

- `prepare_workspace`
- `probe_source`
- `transcode_hls_720p`
- `extract_default_cover`
- `extract_timeline_frames`
- `verify_media_outputs`
- `publish_outputs`

## 字幕 Pipeline

当存在原始字幕输入时，在 `PipelinePlan.subtitle_inputs` 中传入字幕对象列表，并在 stage 中加入 `parse_subtitle`。解析后的 WebVTT 写入：

- workspace: `.runtime/workspaces/{pipeline_id}/output/subtitles/{lang}.vtt`
- publish: `public/videos/{id}/subtitles/{lang}.vtt`

## 测试

```bash
go test ./...
./scripts/media_smoke_test.sh
```
