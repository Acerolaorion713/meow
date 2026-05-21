package ffmpeg_executor

import "context"

type FfmpegProcessLimiter struct {
	tokens chan struct{}
}

func NewFfmpegProcessLimiter(maxProcesses int) *FfmpegProcessLimiter {
	if maxProcesses <= 0 {
		maxProcesses = 1
	}
	return &FfmpegProcessLimiter{tokens: make(chan struct{}, maxProcesses)}
}

func (l *FfmpegProcessLimiter) Acquire(ctx context.Context) error {
	select {
	case l.tokens <- struct{}{}:
		return nil
	case <-ctx.Done():
		return ctx.Err()
	}
}

func (l *FfmpegProcessLimiter) Release() {
	select {
	case <-l.tokens:
	default:
	}
}
