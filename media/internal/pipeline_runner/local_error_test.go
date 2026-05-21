package pipeline_runner

import (
	"context"
	"path/filepath"
	"strings"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

func TestPipelineRunnerMarksPipelineFailedWhenExecutorReturnsError(t *testing.T) {
	store := openRunnerTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-error", "1111")
	runner := newQueuedRunner(t, store, plan, testRunnerExecutor{store: store, failStage: pipeline_model.STAGE_TYPE_PREPARE_WORKSPACE, failWithErr: filepath.ErrBadPattern})

	pipeline, err := runner.RunQueuedPipeline(context.Background(), plan.PipelineID)
	if err == nil {
		t.Fatal("RunQueuedPipeline() error = nil, want error")
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_FAILED {
		t.Fatalf("pipeline.Status = %q, want FAILED", pipeline.Status)
	}
	if !strings.Contains(pipeline.ErrorMessage, filepath.ErrBadPattern.Error()) {
		t.Fatalf("pipeline.ErrorMessage = %q, want executor error", pipeline.ErrorMessage)
	}
}
