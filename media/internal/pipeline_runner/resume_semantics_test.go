package pipeline_runner

import (
	"context"
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
)

type recordingExecutor struct {
	ranStageIDs []string
	store       *pipeline_store.SQLitePipelineStore
}

func (e *recordingExecutor) RunStage(_ context.Context, stage pipeline_model.PipelineStage) error {
	e.ranStageIDs = append(e.ranStageIDs, stage.StageID)
	if err := e.store.UpdateStageStatus(stage.StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		return err
	}
	return e.store.UpdateStageStatus(stage.StageID, pipeline_model.STAGE_STATUS_SUCCEEDED)
}

func TestRunnerDoesNotReexecuteSucceededStages(t *testing.T) {
	store := openResumeTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewMockPipelinePlan("pipeline-resume")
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

	scheduler := stage_scheduler.NewStageScheduler()
	runnableStages := scheduler.FindRunnableStages(mustListStages(t, store, plan.PipelineID))
	if len(runnableStages) != 1 {
		t.Fatalf("len(runnableStages) = %d, want 1", len(runnableStages))
	}
	if runnableStages[0].StageID == plan.Stages[0].StageID {
		t.Fatal("succeeded stage was returned as runnable")
	}
}

func TestRunnerCanContinueFromPartialSucceededPipeline(t *testing.T) {
	store := openResumeTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewMockPipelinePlan("pipeline-partial")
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

	reporter := progress_reporter.NewProgressReporter(store)
	executor := &recordingExecutor{store: store}
	runner := NewPipelineRunner(store, stage_scheduler.NewStageScheduler(), executor, reporter)

	pipeline, err := runner.ContinuePipeline(context.Background(), plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_SUCCEEDED {
		t.Fatalf("pipeline.Status = %q", pipeline.Status)
	}
	if len(executor.ranStageIDs) != 3 {
		t.Fatalf("len(ranStageIDs) = %d, want 3", len(executor.ranStageIDs))
	}
	if executor.ranStageIDs[0] != plan.Stages[1].StageID {
		t.Fatalf("first executed stage = %q, want %q", executor.ranStageIDs[0], plan.Stages[1].StageID)
	}
}

func mustListStages(t *testing.T, store *pipeline_store.SQLitePipelineStore, pipelineID string) []pipeline_model.PipelineStage {
	t.Helper()
	stages, err := store.ListStages(pipelineID)
	if err != nil {
		t.Fatal(err)
	}
	return stages
}

func openResumeTestStore(t *testing.T) *pipeline_store.SQLitePipelineStore {
	t.Helper()
	store, err := pipeline_store.OpenPipelineStore(filepath.Join(t.TempDir(), "media.db"))
	if err != nil {
		t.Fatal(err)
	}
	return store
}
