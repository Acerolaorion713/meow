package pipeline_runner

import (
	"context"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
)

func TestRunnerDoesNotReexecuteSucceededStages(t *testing.T) {
	store := openRunnerTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-resume", "1111")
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
	if err := store.UpdateStageStatus(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_SUCCEEDED); err != nil {
		t.Fatal(err)
	}

	runnableStages := stage_scheduler.NewStageScheduler().FindRunnableStages(mustListStages(t, store, plan.PipelineID))
	if len(runnableStages) != 1 || runnableStages[0].StageID == plan.Stages[0].StageID {
		t.Fatal("succeeded stage was returned as runnable")
	}
}

func TestRunnerCanContinueFromPartialSucceededPipeline(t *testing.T) {
	store := openRunnerTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-partial", "1111")
	runner := newQueuedRunner(t, store, plan, testRunnerExecutor{store: store})

	if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdateStageStatus(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdateStageStatus(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_SUCCEEDED); err != nil {
		t.Fatal(err)
	}

	pipeline, err := runner.ContinuePipeline(context.Background(), plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_SUCCEEDED {
		t.Fatalf("pipeline.Status = %q", pipeline.Status)
	}
}
