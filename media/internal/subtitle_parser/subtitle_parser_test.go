package subtitle_parser

import (
	"os"
	"path/filepath"
	"strings"
	"testing"
)

func TestParseSRTToVTT(t *testing.T) {
	root := t.TempDir()
	src := filepath.Join(root, "zh.srt")
	out := filepath.Join(root, "out", "zh.vtt")
	if err := os.WriteFile(src, []byte("1\n00:00:00,000 --> 00:00:01,000\nhello\n"), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := NewSubtitleParser().ParseToWebVTT(src, out); err != nil {
		t.Fatal(err)
	}
	payload, _ := os.ReadFile(out)
	text := string(payload)
	if !strings.HasPrefix(text, "WEBVTT") {
		t.Fatalf("output=%q", text)
	}
	if !strings.Contains(text, "00:00:00.000 --> 00:00:01.000") {
		t.Fatalf("output=%q", text)
	}
}

func TestParseVTTNormalize(t *testing.T) {
	root := t.TempDir()
	src := filepath.Join(root, "zh.vtt")
	out := filepath.Join(root, "out.vtt")
	if err := os.WriteFile(src, []byte("WEBVTT\n\n00:00:00.000 --> 00:00:01.000\nhello"), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := NewSubtitleParser().ParseToWebVTT(src, out); err != nil {
		t.Fatal(err)
	}
	payload, _ := os.ReadFile(out)
	if !strings.HasPrefix(string(payload), "WEBVTT") {
		t.Fatal("missing WEBVTT header")
	}
}

func TestParseInvalidOrEmptySubtitle(t *testing.T) {
	root := t.TempDir()
	empty := filepath.Join(root, "empty.srt")
	invalid := filepath.Join(root, "bad.srt")
	out := filepath.Join(root, "o.vtt")
	_ = os.WriteFile(empty, []byte(""), 0o644)
	_ = os.WriteFile(invalid, []byte("bad"), 0o644)
	if err := NewSubtitleParser().ParseToWebVTT(empty, out); err == nil {
		t.Fatal("empty subtitle should fail")
	}
	if err := NewSubtitleParser().ParseToWebVTT(invalid, out); err == nil {
		t.Fatal("invalid subtitle should fail")
	}
}
