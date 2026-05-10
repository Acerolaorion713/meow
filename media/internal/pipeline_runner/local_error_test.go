package pipeline_runner

import (
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
)

type failingRunnerExecutor struct{}

func (f failingRunnerExecutor) RunStage(stage pipeline_model.PipelineStage) error {
	return filepath.ErrBadPattern
}

func TestPipelineRunnerMarksPipelineFailedWhenExecutorReturnsError(t *testing.T) {
	store := openRunnerErrorStore(t)
	defer store.Close()

	plan := pipeline_model.NewMockPipelinePlan("pipeline-error")
	reporter := progress_reporter.NewProgressReporter(store)
	runner := NewPipelineRunner(
		store,
		stage_scheduler.NewStageScheduler(),
		failingRunnerExecutor{},
		reporter,
	)

	pipeline, err := runner.RunPipeline(plan)
	if err == nil {
		t.Fatal("RunPipeline() error = nil, want error")
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_FAILED {
		t.Fatalf("pipeline.Status = %q, want FAILED", pipeline.Status)
	}
}

func openRunnerErrorStore(t *testing.T) *pipeline_store.SQLitePipelineStore {
	t.Helper()
	store, err := pipeline_store.OpenPipelineStore(filepath.Join(t.TempDir(), "media.db"))
	if err != nil {
		t.Fatal(err)
	}
	return store
}
