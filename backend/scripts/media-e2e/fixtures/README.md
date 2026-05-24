# Media E2E Fixtures

`zh.srt` is the default subtitle fixture used by fake-UDS diagnostic and real-media acceptance runs.

`tiny.mp4` is intentionally not committed. For real-media mode, generate it locally:

```bash
python backend/scripts/media-e2e/fixtures/generate_tiny_video.py backend/scripts/media-e2e/fixtures/tiny.mp4
```

The generator requires `ffmpeg`. Real-media acceptance requires a real video fixture. Fake-UDS diagnostic can still use the small in-memory byte payload when `--fixture-video` is omitted.
