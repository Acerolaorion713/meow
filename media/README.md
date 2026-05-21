# Media Module

Media 是 Meow 的独立本地媒体处理服务边界。当前模块负责本地 HLS pipeline、SQLite 状态持久化、Unix Domain Socket 上的 Protobuf Frame RPC，以及开发态 runtime 目录管理。Media 不是 backend 内部模块；后端未来应通过 RPC 调用它，而不是直接调用 FFmpeg。

## 目录结构

- `cmd/media_service`: 本地 Media RPC 服务入口，只监听 Unix Domain Socket。
- `cmd/media_client`: 开发用 RPC 客户端，只通过 UDS 调用 `media_service`。
- `cmd/media_dev`: 开发调试命令，可直接运行 mock pipeline 或真实本地 HLS pipeline。
- `internal/pipeline_model`: pipeline、stage、event 模型和状态机规则。
- `internal/pipeline_store`: SQLite 状态与事件持久化。
- `internal/pipeline_runner`: 同步 pipeline 执行器。
- `internal/stage_scheduler`: 基于依赖关系选择可运行 stage。
- `internal/stage_executor`: mock executor 与本地 HLS stage executor。
- `internal/ffmpeg_executor`: FFprobe / FFmpeg 命令封装。
- `internal/frame_rpc`: uint32 length-prefix frame 编码层。
- `internal/media_rpc`: Media RPC handler 与 operation 分发。
- `internal/media_storage`: `.runtime` 目录和本地产物路径约定。
- `proto/`: Protobuf RPC 定义。

## Runtime

默认开发态 runtime 根目录：

```text
media/.runtime/
```

程序启动时会初始化：

```text
.runtime/inputs
.runtime/workspaces
.runtime/objects
.runtime/state
.runtime/sockets
```

`.runtime` 不提交到 git。默认状态文件是 `.runtime/state/media.db`，默认 socket 是 `.runtime/sockets/media.sock`。

可用环境变量：

- `MEOW_MEDIA_HOME`: runtime 根目录，默认 `./.runtime`。
- `MEOW_MEDIA_SOCKET_PATH`: socket 路径，默认 `./.runtime/sockets/media.sock`。
- `MEOW_MEDIA_STATE_PATH`: SQLite 状态文件路径，默认 `./.runtime/state/media.db`。
- `MEOW_MEDIA_MAX_RUNNING_PIPELINES`: pipeline 并发上限，默认 `1`。
- `MEOW_MEDIA_MAX_FFMPEG_PROCESSES`: ffmpeg/ffprobe 并发上限，默认 `1`。

## 启动服务

```sh
cd media
go run ./cmd/media_service
```

## RPC 客户端

```sh
go run ./cmd/media_client recover_pipelines
go run ./cmd/media_client submit_local_hls video_001 v1
go run ./cmd/media_client submit_pipeline video_001 v1 local-inputs videos/video_001/source.mp4 local-objects videos/video_001/media/v1/
go run ./cmd/media_client get_pipeline_status <pipeline_id>
go run ./cmd/media_client list_pipeline_events <pipeline_id>
go run ./cmd/media_client cancel_pipeline <pipeline_id>
```

`submit_local_hls` 是 debug/dev helper，会构造本地 HLS 的标准 pipeline plan 并异步提交执行。

`submit_pipeline` 是正式接入入口，直接提交标准 PipelinePlan（含 `source_object` / `output_object` / `stages`）。

当前 submit 仍是异步提交：成功后立即返回 `PIPELINE_STATUS_QUEUED`，后台 dispatcher/worker 再执行 pipeline。

后续状态通过 `get_pipeline_status` 和 `list_pipeline_events` 观察。

`cancel_pipeline` 支持取消 `QUEUED`/`RUNNING`；终态（`SUCCEEDED`/`FAILED`/`CANCELED`）不可取消。

当前仍不包含 OSS 接入、backend 接入、`resume_pipeline` 和重启后 queued 自动重放。

## P4 Storage Boundary

- P4 引入 `MediaStorage` 抽象，当前唯一实现是 `LocalMediaStorage`。
- `LocalStageExecutor` 只负责 stage 生命周期和 ffprobe/ffmpeg 调用；workspace 准备、输出校验、产物发布由 `LocalMediaStorage` 负责。
- `source_object` / `output_object` 仍是正式协议字段；P4 不实现 OSS，仍使用本地 `.runtime/inputs`、`.runtime/workspaces`、`.runtime/objects`。
- `probe_source` 产出的 `probe.json` 是后续 `transcode_hls_720p` 的持久化输入，不再依赖 executor 内存态。
- submit/cancel/dispatcher 行为在 P4 保持不变；P5 才接入 OSS 输入输出实现。

## 开发命令

```sh
go run ./cmd/media_dev run_mock_pipeline
go run ./cmd/media_dev run_local_hls_pipeline video_001 v1
go run ./cmd/media_dev recover_pipelines
```

`run_local_hls_pipeline` 同样会真实调用 FFmpeg。

## 输入与输出

真实 HLS pipeline 的输入文件：

```text
.runtime/inputs/videos/{video_id}/source.mp4
```

发布产物：

```text
.runtime/objects/videos/{video_id}/media/{media_version}/hls/master.m3u8
.runtime/objects/videos/{video_id}/media/{media_version}/hls/segment_000.ts
```

## 常见失败排查

- `ffmpeg` / `ffprobe` 不存在：安装 FFmpeg，或确认二进制在 `PATH` 中。
- 输入文件不存在：确认 `.runtime/inputs/videos/{video_id}/source.mp4` 已准备好。
- socket 文件残留：`media_service` 启动前会删除旧 socket；如果删除失败，检查文件权限或是否有旧进程占用。
- pipeline 停留 `PIPELINE_STATUS_RUNNING`：运行 `go run ./cmd/media_client recover_pipelines` 标记中断任务失败。
- 真实视频 pipeline 耗时较长：默认验收只跑 `recover_pipelines`，不要把真实 HLS 放进轻量 smoke test。

更多细节见：

- `docs/rpc_protocol.md`
- `docs/artifact_layout.md`
- `docs/examples.md`

## P5 OSS Integration

- Standard HLS stage order is now `prepare_workspace -> probe_source -> transcode_hls_720p -> verify_media_outputs -> publish_media_version`.
- `prepare_workspace` owns source materialization. `probe_source` no longer downloads source.
- Default backend remains `local` (`MEOW_MEDIA_STORAGE_BACKEND=local`).
- `oss` backend is enabled only by explicit config (`MEOW_MEDIA_STORAGE_BACKEND=oss`) and uses `OssMediaStorage`.
- Media RPC remains UDS + Protobuf frame. No HTTP/TCP media RPC is added.
- Media accesses OSS internal object endpoint with RS256 internal token (minimal scope by `action/bucket/key`).
- P5 does not connect backend `MediaRpcClient`, does not switch `active_media_version`, does not generate playback URL, does not implement `resume_pipeline`, and does not replay queued pipelines after restart.

## P6 Artifact Stages

- 新增 stage：`extract_default_cover`、`extract_timeline_frames`、`parse_subtitle`（可选）。
- 默认 local HLS plan 现在生成 `hls + poster + frames`，字幕 stage 仅在显式传入时执行。
- `LocalMediaStorage` 与 `OssMediaStorage` 都支持校验/发布新增产物（字幕存在时才发布字幕）。
- P6 仍不接 backend `MediaRpcClient`，不切换 `active_media_version`，不生成播放 URL，不实现 `resume_pipeline`，不实现服务重启后的 queued 自动重放。
