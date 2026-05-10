package pipeline_recovery

import (
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
)

func TestRecoverInterruptedMarksRunningStageAndPipelineFailed(t *testing.T) {
	store, plan := openRecoveryStoreWithRunningPipeline(t)
	defer store.Close()
	reporter := progress_reporter.NewProgressReporter(store)

	result, err := RecoverInterrupted(store, reporter)
	if err != nil {
		t.Fatal(err)
	}
	if result.PipelineCount != 1 {
		t.Fatalf("PipelineCount = %d, want 1", result.PipelineCount)
	}
	if result.StageCount != 1 {
		t.Fatalf("StageCount = %d, want 1", result.StageCount)
	}

	pipeline, err := store.GetPipeline(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_FAILED {
		t.Fatalf("pipeline.Status = %q", pipeline.Status)
	}
	if pipeline.ErrorMessage != interruptedPipelineMessage {
		t.Fatalf("pipeline.ErrorMessage = %q", pipeline.ErrorMessage)
	}

	stages, err := store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if stages[0].Status != pipeline_model.STAGE_STATUS_FAILED {
		t.Fatalf("stage.Status = %q", stages[0].Status)
	}
	if stages[0].ErrorMessage != interruptedStageMessage {
		t.Fatalf("stage.ErrorMessage = %q", stages[0].ErrorMessage)
	}
}

func openRecoveryStoreWithRunningPipeline(t *testing.T) (*pipeline_store.SQLitePipelineStore, pipeline_model.PipelinePlan) {
	t.Helper()
	store, err := pipeline_store.OpenPipelineStore(filepath.Join(t.TempDir(), "media.db"))
	if err != nil {
		t.Fatal(err)
	}
	plan := pipeline_model.NewMockPipelinePlan("pipeline-recovery")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdateStageStatus(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	return store, plan
}
