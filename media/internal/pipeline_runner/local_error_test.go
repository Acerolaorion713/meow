package pipeline_runner

import (
	"context"
	"path/filepath"
	"strings"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
)

type failingRunnerExecutor struct{}

func (f failingRunnerExecutor) RunStage(_ context.Context, stage pipeline_model.PipelineStage) error {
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

	pipeline, err := runner.RunPipeline(context.Background(), plan)
	if err == nil {
		t.Fatal("RunPipeline() error = nil, want error")
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_FAILED {
		t.Fatalf("pipeline.Status = %q, want FAILED", pipeline.Status)
	}
	if !strings.Contains(pipeline.ErrorMessage, filepath.ErrBadPattern.Error()) {
		t.Fatalf("pipeline.ErrorMessage = %q, want executor error", pipeline.ErrorMessage)
	}

	stages, err := store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if stages[0].Status != pipeline_model.STAGE_STATUS_FAILED {
		t.Fatalf("first stage status = %q, want FAILED", stages[0].Status)
	}
	if !strings.Contains(stages[0].ErrorMessage, filepath.ErrBadPattern.Error()) {
		t.Fatalf("first stage ErrorMessage = %q, want executor error", stages[0].ErrorMessage)
	}
	for index := 1; index < len(stages); index++ {
		if stages[index].Status != pipeline_model.STAGE_STATUS_SKIPPED {
			t.Fatalf("stage %d status = %q, want SKIPPED", index, stages[index].Status)
		}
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
