# SocketApi

## 1. Socket 连接

Media 通过 Unix Domain Socket 提供 RPC，默认路径为：

- `.runtime/sockets/media.sock`

可通过 `MEOW_MEDIA_SOCKET_PATH` 覆盖 socket 路径。

调用方连接方式：

- 网络类型：`unix`
- 地址：`MEOW_MEDIA_SOCKET_PATH` 或默认路径
- 连接建立后，按 request/response 顺序通信
- 一次请求对应一次响应
- 请求与响应均为 Protobuf Frame RPC

## 2. Frame RPC 编码

Frame 格式：

1. 4 bytes big-endian unsigned length
2. protobuf payload bytes

约束：

- 最大 frame size: `8 MiB`（`8388608` bytes）
- 读写顺序：先写长度，再写 payload；读取时先读长度，再读 payload
- request payload 类型：`MediaRpcRequest`
- response payload 类型：`MediaRpcResponse`

## 3. MediaRpcRequest

字段语义：

- `request_id`: 调用方请求 ID，响应会原样回传。
- `operation`: 操作名。
- payload 字段：与 `operation` 一一对应。

operation 与 request body 对应关系：

- `submit_pipeline` -> `submit_pipeline`
- `submit_local_hls_pipeline` -> `submit_local_hls_pipeline`
- `get_pipeline_status` -> `get_pipeline_status`
- `list_pipeline_events` -> `list_pipeline_events`
- `cancel_pipeline` -> `cancel_pipeline`

每次调用仅设置当前 operation 对应的 request body。

## 4. MediaRpcResponse

字段语义：

- `request_id`: 回传请求的 `request_id`。
- `ok`: 调用结果标记。
- `error_message`: 错误消息；`ok=true` 时通常为空。

响应读取规则：

- `ok=true`：读取与 operation 对应的 response body。
- `ok=false`：读取 `error_message` 作为失败原因。

错误响应格式：

- `request_id`: 与请求一致
- `ok=false`
- `error_message`: 非空
- 其他 response body 为空

## 5. operation 详细说明

### 5.1 submit_pipeline

用途：提交正式媒体处理 pipeline。

- request message: `SubmitPipelineRequest`
- response message: `SubmitPipelineResponse`
- 必填字段：`plan.pipeline_id`、`plan.video_id`、`plan.source_object`、`plan.output_object`、`plan.stages`
- 成功状态：`ok=true` 且 `status=PIPELINE_STATUS_QUEUED`
- 错误场景：缺少必填字段、plan 非法、pipeline_id 冲突

调用示例：

```text
operation = submit_pipeline
submit_pipeline.plan.pipeline_id = pipeline-20260521-0001
submit_pipeline.plan.video_id = 1111
```

### 5.2 submit_local_hls_pipeline

用途：提交 local backend 调试 pipeline。

- request message: `SubmitLocalHlsPipelineRequest`
- response message: `SubmitLocalHlsPipelineResponse`
- 必填字段：`video_id`
- 成功状态：`ok=true` 且 `status=PIPELINE_STATUS_QUEUED`
- 错误场景：`video_id` 为空；backend 非 local

调用示例：

```text
operation = submit_local_hls_pipeline
submit_local_hls_pipeline.video_id = 1111
```

### 5.3 get_pipeline_status

用途：查询 pipeline 与 stage 当前状态。

- request message: `GetPipelineStatusRequest`
- response message: `GetPipelineStatusResponse`
- 必填字段：`pipeline_id`
- 成功状态：`ok=true`
- 错误场景：pipeline_id 为空；pipeline 不可查询

调用示例：

```text
operation = get_pipeline_status
get_pipeline_status.pipeline_id = pipeline-20260521-0001
```

### 5.4 list_pipeline_events

用途：查询 pipeline 事件流。

- request message: `ListPipelineEventsRequest`
- response message: `ListPipelineEventsResponse`
- 必填字段：`pipeline_id`
- 成功状态：`ok=true`
- 错误场景：pipeline_id 为空；pipeline 不可查询

调用示例：

```text
operation = list_pipeline_events
list_pipeline_events.pipeline_id = pipeline-20260521-0001
```

### 5.5 cancel_pipeline

用途：取消已提交任务。

- request message: `CancelPipelineRequest`
- response message: `CancelPipelineResponse`
- 必填字段：`pipeline_id`
- 成功状态：`ok=true`
- 错误场景：pipeline 不可取消；未知 `pipeline_id` 返回 `ok=false`

调用示例：

```text
operation = cancel_pipeline
cancel_pipeline.pipeline_id = pipeline-20260521-0001
```

## 6. submit_pipeline 详细契约

- `submit_pipeline` 是正式提交入口。
- submit 成功后返回 `PIPELINE_STATUS_QUEUED`。
- submit 成功表示任务入队，不表示处理完成。
- 调用方后续通过 `get_pipeline_status` 与 `list_pipeline_events` 观察结果。
- `PipelinePlan.pipeline_id` 由调用方生成。
- `PipelinePlan.video_id` 使用业务视频 ID。
- `source_object` 使用 private bucket。
- `output_object` 使用 public bucket。
- `stages` 按目标 DAG 完整传入。
- `subtitle_inputs` 在存在原始字幕输入时传入。

## 7. PipelinePlan 字段说明

| 字段 | 说明 |
| --- | --- |
| `pipeline_id` | 全局唯一 pipeline 标识，调用方生成。 |
| `video_id` | 业务视频 ID。 |
| `source_object` | 原始视频对象位置。 |
| `output_object` | 发布输出对象前缀。 |
| `subtitle_inputs` | 原始字幕输入对象列表。 |
| `stages` | Pipeline DAG 的 stage 计划列表。 |

## 8. ObjectRef 字段说明

`source_object`:

- `bucket = private`
- `key = videos/{id}/raw/source.{ext}`

`output_object`:

- `bucket = public`
- `prefix = videos/{id}/`

## 9. SubtitleInput 字段说明

字段：

- `language`: 字幕语言标识（如 `zh`、`en`）
- `bucket`: 对象桶
- `key`: 对象 key
- `format`: 原始字幕格式（如 `srt`）

路径契约：

- `bucket = private`
- `key = videos/{id}/raw/subtitles/{lang}.{ext}`

## 10. PipelineStagePlan 字段说明

- `stage_id`: stage 唯一 ID。
- `stage_type`: stage 类型。
- `depends_on`: 依赖 stage_id 列表。
- `config`: stage 配置。

## 11. StageConfig 字段说明

- `fields`: `map<string, string>`，按 stage 类型传递参数。
- `parse_subtitle` 使用 `subtitle_language` 指定当前字幕语言。

## 12. 当前正式 Stage 类型

- `prepare_workspace`
- `probe_source`
- `transcode_hls_720p`
- `extract_default_cover`
- `extract_timeline_frames`
- `parse_subtitle`
- `verify_media_outputs`
- `publish_outputs`

## 13. 默认 Pipeline DAG

```text
prepare_workspace
  -> probe_source
  -> transcode_hls_720p
  -> verify_media_outputs
  -> publish_outputs

probe_source
  -> extract_default_cover
  -> verify_media_outputs

probe_source
  -> extract_timeline_frames
  -> verify_media_outputs
```

如果存在字幕：

```text
prepare_workspace
  -> parse_subtitle
  -> verify_media_outputs
```

## 14. 路径契约

输入对象：

- `private/videos/{id}/raw/source.{ext}`
- `private/videos/{id}/raw/subtitles/{lang}.{ext}`

workspace 输出：

- `.runtime/workspaces/{pipeline_id}/source.mp4`
- `.runtime/workspaces/{pipeline_id}/probe.json`
- `.runtime/workspaces/{pipeline_id}/subtitles_raw/{lang}.{ext}`
- `.runtime/workspaces/{pipeline_id}/output/hls/master.m3u8`
- `.runtime/workspaces/{pipeline_id}/output/hls/segment_000001.ts`
- `.runtime/workspaces/{pipeline_id}/output/poster/cover.jpg`
- `.runtime/workspaces/{pipeline_id}/output/frames/frame_000001.jpg`
- `.runtime/workspaces/{pipeline_id}/output/subtitles/{lang}.vtt`

发布对象：

- `public/videos/{id}/hls/master.m3u8`
- `public/videos/{id}/hls/segment_000001.ts`
- `public/videos/{id}/poster/cover.jpg`
- `public/videos/{id}/frames/frame_000001.jpg`
- `public/videos/{id}/subtitles/{lang}.vtt`

## 15. 状态枚举

pipeline status：

- `PIPELINE_STATUS_CREATED`
- `PIPELINE_STATUS_QUEUED`
- `PIPELINE_STATUS_RUNNING`
- `PIPELINE_STATUS_CANCELING`
- `PIPELINE_STATUS_CANCELED`
- `PIPELINE_STATUS_SUCCEEDED`
- `PIPELINE_STATUS_FAILED`

stage status：

- `STAGE_STATUS_PENDING`
- `STAGE_STATUS_RUNNING`
- `STAGE_STATUS_SUCCEEDED`
- `STAGE_STATUS_FAILED`
- `STAGE_STATUS_SKIPPED`
- `STAGE_STATUS_CANCELED`

## 16. cancel_pipeline 语义

- `QUEUED` 任务取消后进入 `CANCELED`。
- `RUNNING` 任务取消后先进入 `CANCELING`，最终进入 `CANCELED`。
- 取消流程不会把 stage 记录为 `FAILED`。
- 终态任务调用 cancel 返回 `accepted=false`。
- 未知 `pipeline_id` 返回 `ok=false`。

## 17. 示例

### 17.1 submit_pipeline（无字幕）

```json
{
  "request_id": "req-001",
  "operation": "submit_pipeline",
  "submit_pipeline": {
    "plan": {
      "pipeline_id": "pipeline-20260521-0001",
      "video_id": "1111",
      "source_object": {
        "bucket": "private",
        "key": "videos/1111/raw/source.mp4"
      },
      "output_object": {
        "bucket": "public",
        "prefix": "videos/1111/"
      },
      "stages": [
        {"stage_id": "pipeline-20260521-0001-prepare_workspace", "stage_type": "prepare_workspace", "depends_on": [], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0001-probe_source", "stage_type": "probe_source", "depends_on": ["pipeline-20260521-0001-prepare_workspace"], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0001-transcode_hls_720p", "stage_type": "transcode_hls_720p", "depends_on": ["pipeline-20260521-0001-probe_source"], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0001-extract_default_cover", "stage_type": "extract_default_cover", "depends_on": ["pipeline-20260521-0001-probe_source"], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0001-extract_timeline_frames", "stage_type": "extract_timeline_frames", "depends_on": ["pipeline-20260521-0001-probe_source"], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0001-verify_media_outputs", "stage_type": "verify_media_outputs", "depends_on": ["pipeline-20260521-0001-transcode_hls_720p", "pipeline-20260521-0001-extract_default_cover", "pipeline-20260521-0001-extract_timeline_frames"], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0001-publish_outputs", "stage_type": "publish_outputs", "depends_on": ["pipeline-20260521-0001-verify_media_outputs"], "config": {"fields": {}}}
      ]
    }
  }
}
```

### 17.2 submit_pipeline（有字幕）

```json
{
  "request_id": "req-002",
  "operation": "submit_pipeline",
  "submit_pipeline": {
    "plan": {
      "pipeline_id": "pipeline-20260521-0002",
      "video_id": "1111",
      "source_object": {
        "bucket": "private",
        "key": "videos/1111/raw/source.mp4"
      },
      "output_object": {
        "bucket": "public",
        "prefix": "videos/1111/"
      },
      "subtitle_inputs": [
        {
          "language": "zh",
          "bucket": "private",
          "key": "videos/1111/raw/subtitles/zh.srt",
          "format": "srt"
        }
      ],
      "stages": [
        {"stage_id": "pipeline-20260521-0002-prepare_workspace", "stage_type": "prepare_workspace", "depends_on": [], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0002-probe_source", "stage_type": "probe_source", "depends_on": ["pipeline-20260521-0002-prepare_workspace"], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0002-transcode_hls_720p", "stage_type": "transcode_hls_720p", "depends_on": ["pipeline-20260521-0002-probe_source"], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0002-extract_default_cover", "stage_type": "extract_default_cover", "depends_on": ["pipeline-20260521-0002-probe_source"], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0002-extract_timeline_frames", "stage_type": "extract_timeline_frames", "depends_on": ["pipeline-20260521-0002-probe_source"], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0002-parse_subtitle-zh", "stage_type": "parse_subtitle", "depends_on": ["pipeline-20260521-0002-prepare_workspace"], "config": {"fields": {"subtitle_language": "zh"}}},
        {"stage_id": "pipeline-20260521-0002-verify_media_outputs", "stage_type": "verify_media_outputs", "depends_on": ["pipeline-20260521-0002-transcode_hls_720p", "pipeline-20260521-0002-extract_default_cover", "pipeline-20260521-0002-extract_timeline_frames", "pipeline-20260521-0002-parse_subtitle-zh"], "config": {"fields": {}}},
        {"stage_id": "pipeline-20260521-0002-publish_outputs", "stage_type": "publish_outputs", "depends_on": ["pipeline-20260521-0002-verify_media_outputs"], "config": {"fields": {}}}
      ]
    }
  }
}
```

### 17.3 后续查询 status 与 events

```text
operation = get_pipeline_status
get_pipeline_status.pipeline_id = pipeline-20260521-0001

operation = list_pipeline_events
list_pipeline_events.pipeline_id = pipeline-20260521-0001
```
