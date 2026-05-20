package ffmpeg_executor

import (
	"context"
	"sync/atomic"
	"testing"
	"time"
)

func TestFfmpegProcessLimiterLimitsConcurrency(t *testing.T) {
	limiter := NewFfmpegProcessLimiter(1)
	start := make(chan struct{}, 2)
	release := make(chan struct{})
	var running int32
	var maxRunning int32
	worker := func() {
		if err := limiter.Acquire(context.Background()); err != nil {
			t.Errorf("Acquire() error = %v", err)
			return
		}
		defer limiter.Release()
		current := atomic.AddInt32(&running, 1)
		for {
			peak := atomic.LoadInt32(&maxRunning)
			if current <= peak || atomic.CompareAndSwapInt32(&maxRunning, peak, current) {
				break
			}
		}
		start <- struct{}{}
		<-release
		atomic.AddInt32(&running, -1)
	}
	go worker()
	go worker()
	<-start
	select {
	case <-start:
		t.Fatal("second worker acquired limiter too early")
	case <-time.After(100 * time.Millisecond):
	}
	close(release)
	<-start
	if maxRunning > 1 {
		t.Fatalf("max running = %d, want <= 1", maxRunning)
	}
}
