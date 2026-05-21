# Media Local Examples

## Lightweight Smoke Test

不跑真实视频，不依赖 FFmpeg 或输入视频。

终端 1：

```sh
cd media
go test ./...
go run ./cmd/media_service
```

终端 2：

```sh
cd media
go run ./cmd/media_client recover_pipelines
```

`recover_pipelines` 是轻量 RPC 验收，用来确认 UDS、frame RPC、protobuf 编解码、handler 和 SQLite store 可以连通。

也可以直接运行脚本：

```sh
cd media
bash scripts/media_smoke_test.sh
```

## Mock Pipeline

```sh
cd media
go run ./cmd/media_dev run_mock_pipeline
```

该命令验证 SQLite store、`PipelineRunner`、`StageScheduler`、`MockStageExecutor` 和 `ProgressReporter`，不调用 FFmpeg。

## Real Local HLS Pipeline

重型命令：会真实调用 FFprobe / FFmpeg，可能耗时较长，不应放入默认 smoke test。

先准备输入视频：

```sh
cd media
mkdir -p .runtime/inputs/videos/video_001
cp /path/to/test.mp4 .runtime/inputs/videos/video_001/source.mp4
```

启动服务后提交：

```sh
go run ./cmd/media_client submit_local_hls video_001 v1
go run ./cmd/media_client get_pipeline_status <pipeline_id>
go run ./cmd/media_client list_pipeline_events <pipeline_id>
```

`submit_local_hls` / `submit_pipeline` 在 P2 都是异步提交：先返回 `PIPELINE_STATUS_QUEUED`，再由后台 worker 执行。

取消示例：

```sh
go run ./cmd/media_client cancel_pipeline <pipeline_id>
```

也可以显式运行脚本的重型验收开关：

```sh
bash scripts/media_smoke_test.sh --run-hls video_001 v1
```

只有传入 `--run-hls` 时脚本才会执行真实 HLS。

## P5 Storage Backend Notes

- Default backend: `local`.
- Enable OSS backend explicitly:

```bash
export MEOW_MEDIA_STORAGE_BACKEND=oss
export MEOW_MEDIA_OSS_ENDPOINT=https://oss.example
export MEOW_MEDIA_OSS_INTERNAL_BASE_URL=https://oss.example
export MEOW_MEDIA_OSS_TOKEN_ISSUER=meow-media
export MEOW_MEDIA_OSS_TOKEN_AUDIENCE=meow-oss-internal
export MEOW_MEDIA_OSS_PRIVATE_KEY_FILE=/path/to/private.pem
export MEOW_MEDIA_OSS_KEY_ID=media-kid-1
export MEOW_MEDIA_OSS_TOKEN_TTL_SECONDS=900
```

- `submit_pipeline` stays async QUEUED in both backends.
- `submit_local_hls_pipeline` is for local backend debug path only.

## P6 Pipeline Example

默认 submit pipeline 示例 stage（不含字幕）：

```text
prepare_workspace
probe_source
transcode_hls_720p
extract_default_cover
extract_timeline_frames
verify_media_outputs
publish_media_version
```

可选字幕 stage：

```text
parse_subtitle (config: subtitle_source_path, subtitle_language)
```

如果没有字幕输入，可不提交 `parse_subtitle`，不会影响 HLS/cover/frames 发布。
