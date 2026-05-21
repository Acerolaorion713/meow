# Media Artifact Layout

Media 默认使用 `media/.runtime/` 作为开发态根目录。该目录不提交到 git，由程序初始化。

## Input

真实本地 HLS pipeline 的输入视频路径：

```text
.runtime/inputs/videos/{video_id}/source.mp4
```

`video_id` 由调用方传入。

## Workspace

每次 pipeline 使用独立 workspace：

```text
.runtime/workspaces/{pipeline_id}/source.mp4
.runtime/workspaces/{pipeline_id}/probe.json
.runtime/workspaces/{pipeline_id}/output/hls/master.m3u8
.runtime/workspaces/{pipeline_id}/output/hls/segment_000.ts
```

`workspace/source.mp4` 是指向输入视频的绝对软链接。`probe.json` 是 FFprobe 输出，`output/hls/` 是 FFmpeg HLS 转码结果。

P4 起，`probe.json` 同时作为后续 `transcode_hls_720p` 的持久化输入，stage 不再依赖 executor 实例内存中的 probe 元数据。

## Published Artifacts

当前本地发布产物路径：

```text
.runtime/objects/videos/{video_id}/media/{media_version}/hls/master.m3u8
.runtime/objects/videos/{video_id}/media/{media_version}/hls/segment_000.ts
```

发布阶段会把 workspace 中的 HLS 文件复制到 objects 目录。

P4 起，这些 workspace 准备、校验、发布动作由 `MediaStorage` 边界负责；当前唯一实现为 `LocalMediaStorage`。

## media_version

`media_version` 当前由调用方传入。Media 本地发布阶段使用它组织版本目录：

```text
.runtime/objects/videos/{video_id}/media/{media_version}/
```

后续 backend 接入时，可以由业务层决定 `media_version` 的生成规则。

## publish_media_version

当前 `publish_media_version` 是本地复制：把 workspace HLS 输出复制到本地 objects 目录。

后续接入 OSS 时，应新增 `MediaStorage` 的 OSS 实现，而不是改动 `PipelineRunner` / `StageScheduler` / `StageExecutor` 的主结构。P4 不包含 OSS 接入。

## P5 Notes

- `OssMediaStorage` is introduced for formal `submit_pipeline` source/download and output publish.
- FFmpeg still reads and writes local workspace files only; OSS is only for source materialization and publish.
- P5 does not implement active version switch or playback URL generation.

## P6 Update

P6 新增产物目录：

```text
.runtime/workspaces/{pipeline_id}/output/poster/cover.jpg
.runtime/workspaces/{pipeline_id}/output/frames/frame_000001.jpg
.runtime/workspaces/{pipeline_id}/output/subtitles/zh.vtt
```

发布目录扩展为：

```text
.runtime/objects/videos/{video_id}/media/{media_version}/hls/*
.runtime/objects/videos/{video_id}/media/{media_version}/poster/cover.jpg
.runtime/objects/videos/{video_id}/media/{media_version}/frames/frame_*.jpg
.runtime/objects/videos/{video_id}/media/{media_version}/subtitles/zh.vtt
```

默认 pipeline 生成 `hls + poster + frames`。`parse_subtitle` 为显式可选 stage；未提供字幕输入不影响 HLS 主链路。

P6 不包含 backend `MediaRpcClient`、`active_media_version` 切换、播放 URL 生成、`resume_pipeline`、服务重启后的 queued 自动重放。
