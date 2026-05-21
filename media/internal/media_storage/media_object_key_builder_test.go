package media_storage

import "testing"

func TestMediaObjectKeyBuilder(t *testing.T) {
	builder := NewMediaObjectKeyBuilder()
	videoID := "1111"

	if got := builder.buildSourceKey(videoID, "mp4"); got != "videos/1111/raw/source.mp4" {
		t.Fatalf("buildSourceKey=%q", got)
	}
	if got := builder.buildHlsKey(videoID); got != "videos/1111/hls/master.m3u8" {
		t.Fatalf("buildHlsKey=%q", got)
	}
	if got := builder.buildPosterKey(videoID); got != "videos/1111/poster/cover.jpg" {
		t.Fatalf("buildPosterKey=%q", got)
	}
	if got := builder.buildFrameKey(videoID, 1); got != "videos/1111/frames/frame_000001.jpg" {
		t.Fatalf("buildFrameKey=%q", got)
	}
	if got := builder.buildSubtitleKey(videoID, "zh"); got != "videos/1111/subtitles/zh.vtt" {
		t.Fatalf("buildSubtitleKey=%q", got)
	}
}
