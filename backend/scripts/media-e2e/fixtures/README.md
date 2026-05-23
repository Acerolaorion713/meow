# Media E2E Fixtures

`zh.srt` is the default subtitle fixture used by fake, fake-UDS, and real-media runs.

`tiny.mp4` is intentionally not committed. For real-media mode, generate it locally:

```bash
python backend/scripts/media-e2e/fixtures/generate_tiny_video.py backend/scripts/media-e2e/fixtures/tiny.mp4
```

The generator requires `ffmpeg`. Fake mode does not require a real video file and uses a small byte payload when `--fixture-video` is omitted.
