package stage_executor

import "testing"

func TestStageExecutorCompile(t *testing.T) {
	var _ StageExecutor = (*LocalStageExecutor)(nil)
	executor := newStageExecutor()
	if executor == nil {
		t.Fatal("newStageExecutor() returned nil")
	}
}
