package ffmpeg_executor

import (
	"context"
	"errors"
	"os/exec"
	"testing"
)

func TestExtractDefaultCoverContextCanceled(t *testing.T) {
	executor := NewFfmpegExecutor("sh")
	ctx, cancel := context.WithCancel(context.Background())
	cancel()
	if err := executor.ExtractDefaultCover(ctx, "in.mp4", "cover.jpg", 2.0); !errors.Is(err, context.Canceled) {
		t.Fatalf("ExtractDefaultCover() err=%v", err)
	}
}

func TestExtractTimelineFramesContextCanceled(t *testing.T) {
	executor := NewFfmpegExecutor("sh")
	ctx, cancel := context.WithCancel(context.Background())
	cancel()
	if err := executor.ExtractTimelineFrames(ctx, "in.mp4", "frame_%06d.jpg", 8.0, 5); !errors.Is(err, context.Canceled) {
		t.Fatalf("ExtractTimelineFrames() err=%v", err)
	}
}

func TestExtractMethodsReturnCommandError(t *testing.T) {
	executor := NewFfmpegExecutor("sh")
	executor.newCommand = func(ctx context.Context, name string, args ...string) *exec.Cmd {
		return exec.CommandContext(ctx, "sh", "-c", "echo ffmpeg boom >&2; exit 2")
	}
	if err := executor.ExtractDefaultCover(context.Background(), "in.mp4", t.TempDir()+"/cover.jpg", 2.0); err == nil {
		t.Fatal("expected cover error")
	}
	if err := executor.ExtractTimelineFrames(context.Background(), "in.mp4", t.TempDir()+"/frame_%06d.jpg", 8.0, 2); err == nil {
		t.Fatal("expected frames error")
	}
}

func TestBuildTimelineFrameTimestamps(t *testing.T) {
	one := buildTimelineFrameTimestamps(0.5, 5)
	if len(one) != 1 || one[0] != 0 {
		t.Fatalf("timestamps=%v", one)
	}
	many := buildTimelineFrameTimestamps(10, 5)
	if len(many) != 5 {
		t.Fatalf("timestamps=%v", many)
	}
}
