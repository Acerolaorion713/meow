# Media Artifact Layout

## Private 输入路径
- `videos/{id}/raw/source.{ext}`
- `videos/{id}/raw/subtitles/{lang}.{ext}`

示例：
- `videos/1111/raw/source.mp4`
- `videos/1111/raw/subtitles/zh.srt`

## Workspace 临时路径
- `.runtime/workspaces/{pipeline_id}/source.{ext}`
- `.runtime/workspaces/{pipeline_id}/probe.json`
- `.runtime/workspaces/{pipeline_id}/output/hls/master.m3u8`
- `.runtime/workspaces/{pipeline_id}/output/hls/segment_000001.ts`
- `.runtime/workspaces/{pipeline_id}/output/poster/cover.jpg`
- `.runtime/workspaces/{pipeline_id}/output/frames/frame_000001.jpg`
- `.runtime/workspaces/{pipeline_id}/output/subtitles/{lang}.vtt`

## Public 发布路径
- `videos/{id}/hls/master.m3u8`
- `videos/{id}/hls/segment_000001.ts`
- `videos/{id}/poster/cover.jpg`
- `videos/{id}/frames/frame_000001.jpg`
- `videos/{id}/subtitles/{lang}.vtt`

## 明确不存在
- 不存在旧版 `videos/{id}` 下的中间层目录发布模型。
- 不存在带版本号子目录的发布模型。
- 不存在 OSS 临时发布目录。
- 不存在“活动版本”字段切换模型。
