# Media RPC Protocol

Media RPC 使用 Unix Domain Socket 传输 Protobuf frame，不使用 HTTP、gRPC 或 TCP。

## Transport

默认 socket 路径：

```text
.runtime/sockets/media.sock
```

客户端连接该 UDS 后，可以在单个连接内连续发送多个 request frame，并按顺序读取 response frame。

## Frame

每个 frame 的格式：

```text
uint32 big-endian length
protobuf bytes
```

最大 frame size：

```text
4 MiB
```

长度字段只描述后续 protobuf bytes 的大小。

## Protobuf

Protobuf 定义：

```text
media/proto/media_service.proto
```

生成后的 Go 文件：

```text
media/internal/media_proto/media_service.pb.go
```

统一 envelope：

- `MediaRpcRequest`
- `MediaRpcResponse`

## Operations

当前支持：

- `submit_local_hls_pipeline`
- `submit_pipeline`
- `get_pipeline_status`
- `list_pipeline_events`
- `recover_pipelines`
- `cancel_pipeline`

当前不支持：

- HTTP
- gRPC
- TCP

## Error Semantics

RPC 层错误使用：

```text
ok=false
error_message=<non-empty message>
```

例如未知 operation、请求 body 缺失、pipeline 不存在、store 查询失败或 protobuf 解码失败。

业务层 pipeline 失败不等同于 RPC 失败。RPC 成功处理请求但 pipeline 执行失败时：

```text
ok=true
status=PIPELINE_STATUS_FAILED
```

失败原因保存在 pipeline 或 stage 的 `error_message` 中。

## Submission Entrypoints

- `submit_pipeline`：正式接入入口，请求体携带标准 `PipelinePlan`（`pipeline_id`、`video_id`、`media_version`、`source_object`、`output_object`、`stages`、stage config 扩展字段）。
- `submit_local_hls_pipeline`：仅用于 debug/dev，本地构造标准 `PipelinePlan` 后提交。
- 两个入口共享同一条内部提交流程，状态写入与事件记录逻辑一致，因此 `get_pipeline_status` / `list_pipeline_events` 对两者行为一致。
- 两个 submit 入口成功时都会立即返回 `PIPELINE_STATUS_QUEUED`，不会等待 FFprobe/FFmpeg 完成。

## P2 Scope

- P2 使用单机内存队列和单 worker 异步执行。
- P2 不包含 `cancel_pipeline`、OSS 接入、backend 接入。
- P2 仍不引入 HTTP/gRPC/TCP 或外部消息中间件。

## P3 Scope

- 新增 `cancel_pipeline`，支持取消 `QUEUED` / `RUNNING` pipeline。
- `RUNNING` 取消先进入 `PIPELINE_STATUS_CANCELING`，最终进入 `PIPELINE_STATUS_CANCELED`。
- `context` 取消按取消语义处理：stage/pipeline 进入 `CANCELED`，不会记录为 `FAILED`。
- 默认并发限制：`max_running_pipelines=1`，`max_ffmpeg_processes=1`。
- 仍不包含 OSS 接入、backend 接入、`resume_pipeline`、服务重启后的 queued 自动重放。

## P4 Scope

- 引入 `MediaStorage` 抽象，当前唯一实现是 `LocalMediaStorage`。
- `source_object` / `output_object` 继续作为正式协议字段，但 P4 仍只使用本地 `.runtime` 输入、workspace、objects。
- `probe_source` 产出的 `probe.json` 会被后续 transcode stage 读取，避免依赖单个 executor 实例内存。
- submit/cancel/dispatcher 语义保持不变。
- P4 不包含 OSS 实现、backend 接入、`resume_pipeline`、重启后 queued 自动重放。

## Future Backend Integration

后端未来只需要实现 UDS client：按 frame 格式发送 `MediaRpcRequest`，读取 `MediaRpcResponse`。后端不应直接调用 FFmpeg，也不应直接读写 Media 的 SQLite 状态库。

## P5 Update

- `submit_pipeline` can run on `local` or `oss` storage backend.
- `submit_local_hls_pipeline` remains debug/dev entry; under `oss` backend it returns a clear error requiring local backend.
- Standard stage order is `prepare_workspace -> probe_source -> transcode_hls_720p -> verify_media_outputs -> publish_media_version`.
- OSS access is through backend OSS internal HTTP object endpoints with RS256 internal token (`iss/aud/sub/action/bucket/key/iat/exp`, `kid` in header).
- Token scope is minimal per request: exact `action/bucket/key`.
- P5 still excludes backend `MediaRpcClient`, `resume_pipeline`, active media version switch, playback URL generation, and queued auto-replay after restart.

## P6 Update

标准 media pipeline stage 顺序更新为：

```text
prepare_workspace -> probe_source -> transcode_hls_720p
-> extract_default_cover -> extract_timeline_frames
-> [optional parse_subtitle] -> verify_media_outputs -> publish_media_version
```

`parse_subtitle` 是可选 stage，由调用方显式传入；未传时不影响主链路。

`submit_pipeline` / `submit_local_hls_pipeline` / `cancel_pipeline` / dispatcher / worker 的语义保持不变。P6 仍不引入 HTTP/TCP Media RPC，不引入 Redis/外部消息队列。
