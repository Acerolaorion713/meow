# Media RPC Protocol

Media RPC 使用 UDS + Protobuf Frame，不使用 HTTP/gRPC/TCP。

## Frame
- 4 bytes big-endian length
- protobuf payload bytes

## Protobuf
协议文件：`media/proto/media_service.proto`

### SubmitLocalHlsPipelineRequest
- `video_id`

### PipelinePlan
- `pipeline_id`
- `video_id`
- `source_object` (`bucket`,`key`)
- `output_object` (`bucket`,`prefix`)
- `stages`
- `subtitle_inputs` (可选)

### ObjectRef
- `bucket`
- `key`
- `prefix`

### SubtitleInput
- `language`
- `bucket`
- `key`
- `format`

## 示例
`source_object`:
- `bucket = private`
- `key = videos/1111/raw/source.mp4`

说明：当前首期只支持 `source.mp4` 作为视频输入对象名。

`output_object`:
- `bucket = public`
- `prefix = videos/1111/`

`subtitle_inputs` 示例：
- `language = zh`
- `bucket = private`
- `key = videos/1111/raw/subtitles/zh.srt`
- `format = srt`

说明：正式协议中的字幕输入必须是对象存储对象，不接受调用方传入任意本地文件路径。
