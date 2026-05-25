# Media E2E 测试夹具

`zh.srt` 是默认字幕夹具，供 fake-UDS 诊断和真实媒体验收运行使用。

`tiny.mp4` 有意不提交到仓库。在真实媒体模式下，请在本地生成：

```bash
python backend/scripts/media-e2e/fixtures/generate_tiny_video.py backend/scripts/media-e2e/fixtures/tiny.mp4
```

生成器依赖 `ffmpeg`。真实媒体验收需要真实的视频夹具。fake-UDS 诊断在省略 `--fixture-video` 时，仍可使用内存中的小字节负载。
