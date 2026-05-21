# Media

Media 是 Meow 的独立 Go 服务，负责执行视频处理 Pipeline。

## 定位
- API 主服务通过 UDS + Protobuf Frame RPC 向 Media 提交 Pipeline Plan。
- Media 从 OSS `private` bucket 下载原始输入（视频、可选字幕）。
- Media 仅在本地 workspace 生成临时产物。
- `verify_media_outputs` 仅校验本地产物。
- `publish_outputs` 仅上传校验通过的正式产物到 OSS `public` bucket。
- 当前首期视频输入对象名固定为 `videos/{id}/raw/source.mp4`。

## 约束
- Media 不监听 TCP，仅使用 UDS。
- Media 不使用用户 JWT。
- Media 不使用 `X-Write-Token`。
- Media 不使用 private read sign。
- Media 访问 OSS 仅走 `/internal/file/**`，并携带 `Authorization: Bearer <media-internal-jwt>`。
- Media 不写 OSS 临时目录。
- 当前不做多版本切换。
- 当前不使用“活动版本字段”。

## RPC 命令
```bash
go run ./cmd/media_client submit_local_hls 1111
go run ./cmd/media_client submit_pipeline 1111 private videos/1111/raw/source.mp4 public videos/1111/
go run ./cmd/media_client get_pipeline_status <pipeline_id>
go run ./cmd/media_client list_pipeline_events <pipeline_id>
go run ./cmd/media_client cancel_pipeline <pipeline_id>
```

## 代码结构
- `cmd/media_service`: Media 服务进程。
- `cmd/media_client`: RPC 调试客户端。
- `internal/media_rpc`: RPC handler 与 pipeline 提交流程。
- `internal/media_storage`: 存储边界（local/oss）与 key builder。
- `internal/oss_auth`: media-internal-jwt 自签名。
- `internal/oss_client`: OSS internal 数据面客户端。
- `proto/media_service.proto`: RPC 协议定义。
