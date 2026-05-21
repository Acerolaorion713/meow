package pipeline_store

import (
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

func TestStageRunningIncrementsAttemptCount(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-attempt", "1111")
	_, _ = store.SavePipeline(plan)

	_ = store.UpdateStageStatus(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_RUNNING)
	stages, err := store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if stages[0].AttemptCount != 1 {
		t.Fatalf("AttemptCount = %d, want 1", stages[0].AttemptCount)
	}
}

func TestStageFailureWritesErrorMessage(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-stage-error", "1111")
	_, _ = store.SavePipeline(plan)
	_ = store.UpdateStageStatus(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_RUNNING)
	_ = store.UpdateStageStatusWithError(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_FAILED, "stage failed")
	stages, _ := store.ListStages(plan.PipelineID)
	if stages[0].ErrorMessage != "stage failed" {
		t.Fatalf("ErrorMessage = %q", stages[0].ErrorMessage)
	}
}

func TestPipelineFailureWritesErrorMessage(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-error-message", "1111")
	_, _ = store.SavePipeline(plan)
	_ = store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED)
	_ = store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_RUNNING)
	_ = store.UpdatePipelineStatusWithError(plan.PipelineID, pipeline_model.PIPELINE_STATUS_FAILED, "pipeline failed")
	pipeline, _ := store.GetPipeline(plan.PipelineID)
	if pipeline.ErrorMessage != "pipeline failed" {
		t.Fatalf("ErrorMessage = %q", pipeline.ErrorMessage)
	}
}

func TestSkipBlockedStagesMarksDependencyChainSkipped(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-skip", "1111")
	_, _ = store.SavePipeline(plan)
	_ = store.UpdateStageStatus(plan.Stages[1].StageID, pipeline_model.STAGE_STATUS_RUNNING)
	_ = store.UpdateStageStatusWithError(plan.Stages[1].StageID, pipeline_model.STAGE_STATUS_FAILED, "failed")
	skipped, err := store.SkipBlockedStages(plan.PipelineID, plan.Stages[1].StageID, "")
	if err != nil || len(skipped) == 0 {
		t.Fatalf("skipped=%d err=%v", len(skipped), err)
	}
}
