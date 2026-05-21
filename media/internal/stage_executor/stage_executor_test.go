package stage_executor

import "testing"

func TestStageExecutorInterfacesCompile(t *testing.T) {
	var _ StageExecutor
	var _ StageStore
	var _ StageProgressReporter
}
