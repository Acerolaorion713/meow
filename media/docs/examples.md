# Media Examples

## 提交本地默认 Pipeline
```bash
go run ./cmd/media_client submit_local_hls 1111
```

## 提交正式 Pipeline（private 输入，public 输出）
```bash
go run ./cmd/media_client submit_pipeline 1111 private videos/1111/raw/source.mp4 public videos/1111/
```

## 查询状态与事件
```bash
go run ./cmd/media_client get_pipeline_status <pipeline_id>
go run ./cmd/media_client list_pipeline_events <pipeline_id>
```

## 对象路径示例
- private 输入视频：`private/videos/1111/raw/source.mp4`
- private 输入字幕：`private/videos/1111/raw/subtitles/zh.srt`
- public 输出播放清单：`public/videos/1111/hls/master.m3u8`

## Media internal JWT 调用 OSS internal 数据面示例
```http
GET /internal/file/private/videos/1111/raw/source.mp4 HTTP/1.1
Authorization: Bearer <media-internal-jwt>
```

```http
PUT /internal/file/public/videos/1111/hls/master.m3u8 HTTP/1.1
Authorization: Bearer <media-internal-jwt>
Content-Type: application/vnd.apple.mpegurl
```

说明：Media 不调用 `/file/**` 执行内部读写，不调用 `tokenWrite=1`，不调用 `signRead=1`。
