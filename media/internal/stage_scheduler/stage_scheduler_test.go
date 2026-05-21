package stage_scheduler

import (
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

func TestFindRunnableStagesUsesSucceededDependencies(t *testing.T) {
	scheduler := NewStageScheduler()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-scheduler", "1111")

	runnableStages := scheduler.FindRunnableStages(plan.Stages)
	if len(runnableStages) != 1 {
		t.Fatalf("len(runnableStages) = %d, want 1", len(runnableStages))
	}
	if runnableStages[0].Type != pipeline_model.STAGE_TYPE_PREPARE_WORKSPACE {
		t.Fatalf("runnable type = %q", runnableStages[0].Type)
	}

	plan.Stages[0].Status = pipeline_model.STAGE_STATUS_SUCCEEDED
	runnableStages = scheduler.FindRunnableStages(plan.Stages)
	if len(runnableStages) != 1 {
		t.Fatalf("len(runnableStages) = %d, want 1", len(runnableStages))
	}
	if runnableStages[0].Type != pipeline_model.STAGE_TYPE_PROBE_SOURCE {
		t.Fatalf("runnable type = %q", runnableStages[0].Type)
	}
}

func TestFailedAndSucceededStageChecks(t *testing.T) {
	scheduler := NewStageScheduler()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-checks", "1111")

	if scheduler.AllStagesSucceeded(plan.Stages) {
		t.Fatal("AllStagesSucceeded() = true, want false")
	}
	if scheduler.HasFailedStage(plan.Stages) {
		t.Fatal("HasFailedStage() = true, want false")
	}

	for index := range plan.Stages {
		plan.Stages[index].Status = pipeline_model.STAGE_STATUS_SUCCEEDED
	}
	if !scheduler.AllStagesSucceeded(plan.Stages) {
		t.Fatal("AllStagesSucceeded() = false, want true")
	}

	plan.Stages[2].Status = pipeline_model.STAGE_STATUS_FAILED
	if !scheduler.HasFailedStage(plan.Stages) {
		t.Fatal("HasFailedStage() = false, want true")
	}
}
