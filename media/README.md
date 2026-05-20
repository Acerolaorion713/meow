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
