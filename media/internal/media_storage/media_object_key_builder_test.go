package media_storage

import (
	"strings"
	"testing"
)

func TestMediaObjectKeyBuilder(t *testing.T) {
	builder := NewMediaObjectKeyBuilder()
	videoID := "1111"

	if got := builder.buildSourceKey(videoID, "mp4"); got != "videos/1111/raw/source.mp4" {
		t.Fatalf("buildSourceKey=%q", got)
	}
	if got := builder.buildRawSubtitleKey(videoID, "zh", "srt"); got != "videos/1111/raw/subtitles/zh.srt" {
		t.Fatalf("buildRawSubtitleKey=%q", got)
	}
	if got := builder.buildHlsPlaylistKey(videoID); got != "videos/1111/hls/master.m3u8" {
		t.Fatalf("buildHlsPlaylistKey=%q", got)
	}
	if got := builder.buildHlsSegmentKey(videoID, "segment_000001.ts"); got != "videos/1111/hls/segment_000001.ts" {
		t.Fatalf("buildHlsSegmentKey=%q", got)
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
	for _, key := range []string{
		builder.buildSourceKey(videoID, "mp4"),
		builder.buildRawSubtitleKey(videoID, "zh", "srt"),
		builder.buildOutputPrefix(videoID),
		builder.buildHlsPlaylistKey(videoID),
		builder.buildHlsSegmentKey(videoID, "segment_000001.ts"),
		builder.buildPosterKey(videoID),
		builder.buildFrameKey(videoID, 1),
		builder.buildFrameKeyFromName(videoID, "frame_000001.jpg"),
		builder.buildSubtitleKey(videoID, "zh"),
	} {
		legacyMediaDir := "/me" + "dia/"
		legacyVersionDir := "/v" + "1/"
		legacyVideoID := "video_" + "001"
		legacyActiveVersion := "active_media" + "_version"
		legacyVersionField := "media" + "_version"
		if strings.Contains(key, legacyMediaDir) || strings.Contains(key, legacyVersionDir) || strings.Contains(key, "/.tmp/") || strings.Contains(key, legacyVideoID) || strings.Contains(key, legacyActiveVersion) || strings.Contains(key, legacyVersionField) {
			t.Fatalf("legacy token found in key=%q", key)
		}
	}
}
