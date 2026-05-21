package pipeline_runner

import (
	"context"
	"errors"
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
)

type testRunnerExecutor struct {
	store        pipeline_store.PipelineStore
	failStage    pipeline_model.StageType
	failWithErr  error
	blockingChan chan struct{}
}

func (e testRunnerExecutor) RunStage(ctx context.Context, stage pipeline_model.PipelineStage) error {
	if err := ctx.Err(); err != nil {
		return err
	}
	if err := e.store.UpdateStageStatus(stage.StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		return err
	}
	if e.blockingChan != nil {
		e.blockingChan <- struct{}{}
		<-ctx.Done()
		return ctx.Err()
	}
	if e.failStage == stage.Type {
		return e.failWithErr
	}
	return e.store.UpdateStageStatus(stage.StageID, pipeline_model.STAGE_STATUS_SUCCEEDED)
}

func TestPipelineRunnerSuccessPath(t *testing.T) {
	store := openRunnerTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-success", "1111")
	runner := newQueuedRunner(t, store, plan, testRunnerExecutor{store: store})

	pipeline, err := runner.RunQueuedPipeline(context.Background(), plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_SUCCEEDED {
		t.Fatalf("pipeline status = %q", pipeline.Status)
	}
}

func TestPipelineRunnerFailurePropagation(t *testing.T) {
	store := openRunnerTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-failure", "1111")
	runner := newQueuedRunner(t, store, plan, testRunnerExecutor{store: store, failStage: pipeline_model.STAGE_TYPE_TRANSCODE_HLS_720P, failWithErr: filepath.ErrBadPattern})

	pipeline, err := runner.RunQueuedPipeline(context.Background(), plan.PipelineID)
	if !errors.Is(err, filepath.ErrBadPattern) {
		t.Fatalf("err = %v", err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_FAILED {
		t.Fatalf("pipeline status = %q", pipeline.Status)
	}
}

func TestPipelineRunnerDoesNotExecuteStagesAfterFailedDependency(t *testing.T) {
	store := openRunnerTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-blocked", "1111")
	runner := newQueuedRunner(t, store, plan, testRunnerExecutor{store: store, failStage: pipeline_model.STAGE_TYPE_PROBE_SOURCE, failWithErr: filepath.ErrBadPattern})
	_, _ = runner.RunQueuedPipeline(context.Background(), plan.PipelineID)

	stages, err := store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	for _, stage := range stages {
		if stage.Type == pipeline_model.STAGE_TYPE_TRANSCODE_HLS_720P || stage.Type == pipeline_model.STAGE_TYPE_VERIFY_MEDIA_OUTPUTS || stage.Type == pipeline_model.STAGE_TYPE_PUBLISH_OUTPUTS {
			if stage.Status != pipeline_model.STAGE_STATUS_SKIPPED {
				t.Fatalf("stage %s status = %q", stage.StageID, stage.Status)
			}
		}
	}
}

func TestPipelineRunnerContextCancellationMarksCanceled(t *testing.T) {
	store := openRunnerTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-cancel", "1111")
	started := make(chan struct{}, 1)
	runner := newQueuedRunner(t, store, plan, testRunnerExecutor{store: store, blockingChan: started})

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
}

func newQueuedRunner(t *testing.T, store *pipeline_store.SQLitePipelineStore, plan pipeline_model.PipelinePlan, executor testRunnerExecutor) *DefaultPipelineRunner {
	t.Helper()
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}
	reporter := progress_reporter.NewProgressReporter(store)
	if err := reporter.ReportPipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_CREATED); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}
	if err := reporter.ReportPipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}
	return NewPipelineRunner(store, stage_scheduler.NewStageScheduler(), executor, reporter)
}

func openRunnerTestStore(t *testing.T) *pipeline_store.SQLitePipelineStore {
	t.Helper()
	store, err := pipeline_store.OpenPipelineStore(filepath.Join(t.TempDir(), "media.db"))
	if err != nil {
		t.Fatal(err)
	}
	return store
}

func mustListStages(t *testing.T, store *pipeline_store.SQLitePipelineStore, pipelineID string) []pipeline_model.PipelineStage {
	t.Helper()
	stages, err := store.ListStages(pipelineID)
	if err != nil {
		t.Fatal(err)
	}
	return stages
}
