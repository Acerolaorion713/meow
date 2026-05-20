package pipeline_runner

import (
	"context"
	"errors"
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
	"github.com/Aromatic05/Meow/media/internal/stage_executor"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
)

func TestPipelineRunnerSuccessPath(t *testing.T) {
	store := openRunnerTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewMockPipelinePlan("pipeline-success")
	reporter := progress_reporter.NewProgressReporter(store)
	runner := NewPipelineRunner(
		store,
		stage_scheduler.NewStageScheduler(),
		stage_executor.NewMockStageExecutor(store, reporter, stage_executor.MockStageExecutorConfig{}),
		reporter,
	)

	pipeline, err := runner.RunPipeline(context.Background(), plan)
	if err != nil {
		t.Fatal(err)
	}

	if pipeline.Status != pipeline_model.PIPELINE_STATUS_SUCCEEDED {
		t.Fatalf("pipeline status = %q", pipeline.Status)
	}

	stages, err := store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	for _, stage := range stages {
		if stage.Status != pipeline_model.STAGE_STATUS_SUCCEEDED {
			t.Fatalf("stage %s status = %q", stage.StageID, stage.Status)
		}
	}
}

func TestPipelineRunnerFailurePropagation(t *testing.T) {
	store := openRunnerTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewMockPipelinePlan("pipeline-failure")
	reporter := progress_reporter.NewProgressReporter(store)
	runner := NewPipelineRunner(
		store,
		stage_scheduler.NewStageScheduler(),
		stage_executor.NewMockStageExecutor(store, reporter, stage_executor.MockStageExecutorConfig{
			FailStageType: pipeline_model.STAGE_TYPE_TRANSCODE_HLS,
		}),
		reporter,
	)

	pipeline, err := runner.RunPipeline(context.Background(), plan)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_FAILED {
		t.Fatalf("pipeline status = %q", pipeline.Status)
	}
}

func TestPipelineRunnerDoesNotExecuteStagesAfterFailedDependency(t *testing.T) {
	store := openRunnerTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewMockPipelinePlan("pipeline-blocked")
	reporter := progress_reporter.NewProgressReporter(store)
	runner := NewPipelineRunner(
		store,
		stage_scheduler.NewStageScheduler(),
		stage_executor.NewMockStageExecutor(store, reporter, stage_executor.MockStageExecutorConfig{
			FailStageType: pipeline_model.STAGE_TYPE_TRANSCODE_HLS,
		}),
		reporter,
	)

	if _, err := runner.RunPipeline(context.Background(), plan); err != nil {
		t.Fatal(err)
	}

	stages, err := store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}

	statusByType := map[pipeline_model.StageType]pipeline_model.StageStatus{}
	for _, stage := range stages {
		statusByType[stage.Type] = stage.Status
	}
	if statusByType[pipeline_model.STAGE_TYPE_VERIFY_OUTPUTS] != pipeline_model.STAGE_STATUS_SKIPPED {
		t.Fatalf("verify_outputs status = %q", statusByType[pipeline_model.STAGE_TYPE_VERIFY_OUTPUTS])
	}
	if statusByType[pipeline_model.STAGE_TYPE_PUBLISH_OUTPUTS] != pipeline_model.STAGE_STATUS_SKIPPED {
		t.Fatalf("publish_outputs status = %q", statusByType[pipeline_model.STAGE_TYPE_PUBLISH_OUTPUTS])
	}
}

func openRunnerTestStore(t *testing.T) *pipeline_store.SQLitePipelineStore {
	t.Helper()

	store, err := pipeline_store.OpenPipelineStore(filepath.Join(t.TempDir(), "media.db"))
	if err != nil {
		t.Fatal(err)
	}
	return store
}

type blockingExecutor struct {
	store   pipeline_store.PipelineStore
	started chan struct{}
}

func (e blockingExecutor) RunStage(ctx context.Context, stage pipeline_model.PipelineStage) error {
	if err := e.store.UpdateStageStatus(stage.StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		return err
	}
	if e.started != nil {
		e.started <- struct{}{}
	}
	<-ctx.Done()
	return ctx.Err()
}

func TestPipelineRunnerContextCancellationMarksCanceled(t *testing.T) {
	store := openRunnerTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewMockPipelinePlan("pipeline-cancel")
	reporter := progress_reporter.NewProgressReporter(store)
	started := make(chan struct{}, 1)
	runner := NewPipelineRunner(store, stage_scheduler.NewStageScheduler(), blockingExecutor{store: store, started: started}, reporter)

	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}
	ctx, cancel := context.WithCancel(context.Background())
	done := make(chan error, 1)
	go func() {
		_, err := runner.RunQueuedPipeline(ctx, plan.PipelineID)
		done <- err
	}()
	<-started
	cancel()
	err := <-done
	if err != nil && !errors.Is(err, context.Canceled) {
		t.Fatalf("unexpected err: %v", err)
	}
	pipeline, err := store.GetPipeline(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_CANCELED {
		t.Fatalf("pipeline status = %s", pipeline.Status)
	}
	stages, err := store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	for index, stage := range stages {
		if stage.Status != pipeline_model.STAGE_STATUS_CANCELED {
			t.Fatalf("stage[%d] status = %s, want CANCELED", index, stage.Status)
		}
		if stage.Status == pipeline_model.STAGE_STATUS_FAILED {
			t.Fatalf("stage[%d] was incorrectly FAILED", index)
		}
	}
}
