package stage_scheduler

import "testing"

func TestStageSchedulerCompile(t *testing.T) {
	var _ StageScheduler = (*LocalStageScheduler)(nil)
	scheduler := newStageScheduler()
	if scheduler == nil {
		t.Fatal("newStageScheduler() returned nil")
	}
}
