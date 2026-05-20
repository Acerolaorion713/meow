package ffmpeg_executor

import (
	"context"
	"errors"
	"testing"
)

func TestFfmpegExecutorReturnsContextCanceled(t *testing.T) {
	executor := NewFfmpegExecutor("sh")
	ctx, cancel := context.WithCancel(context.Background())
	cancel()

	err := executor.TranscodeHls720p(ctx, TranscodeHlsRequest{}, nil)
	if !errors.Is(err, context.Canceled) {
		t.Fatalf("TranscodeHls720p() error = %v, want context.Canceled", err)
	}
}

func TestFfprobeExecutorReturnsContextCanceled(t *testing.T) {
	executor := NewFfprobeExecutor("sh")
	ctx, cancel := context.WithCancel(context.Background())
	cancel()

	_, err := executor.Probe(ctx, "ignored", "ignored")
	if !errors.Is(err, context.Canceled) {
		t.Fatalf("Probe() error = %v, want context.Canceled", err)
	}
}
