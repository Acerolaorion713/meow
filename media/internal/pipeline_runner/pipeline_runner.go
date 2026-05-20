package pipeline_runner

import (
	"context"
	"errors"
	"fmt"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
	"github.com/Aromatic05/Meow/media/internal/stage_executor"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
)

type DefaultPipelineRunner struct {
	store     pipeline_store.PipelineStore
	scheduler stage_scheduler.StageScheduler
	executor  stage_executor.StageExecutor
	reporter  progress_reporter.ProgressReporter
}

func NewPipelineRunner(
	store pipeline_store.PipelineStore,
	scheduler stage_scheduler.StageScheduler,
	executor stage_executor.StageExecutor,
	reporter progress_reporter.ProgressReporter,
) *DefaultPipelineRunner {
	return &DefaultPipelineRunner{store: store, scheduler: scheduler, executor: executor, reporter: reporter}
}

func (r *DefaultPipelineRunner) RunPipeline(ctx context.Context, plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
	pipeline, err := r.store.SavePipeline(plan)
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := r.reporter.ReportPipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_CREATED); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := r.store.UpdatePipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := r.reporter.ReportPipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	return r.RunQueuedPipeline(ctx, pipeline.PipelineID)
}

func (r *DefaultPipelineRunner) RunQueuedPipeline(ctx context.Context, pipelineID string) (pipeline_model.Pipeline, error) {
	if err := r.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := r.reporter.ReportPipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	return r.ContinuePipeline(ctx, pipelineID)
}

func (r *DefaultPipelineRunner) ContinuePipeline(ctx context.Context, pipelineID string) (pipeline_model.Pipeline, error) {
	for {
		if err := ctx.Err(); err != nil {
			return r.markPipelineCanceled(pipelineID)
		}
		stages, err := r.store.ListStages(pipelineID)
		if err != nil {
			return pipeline_model.Pipeline{}, err
		}
		if r.scheduler.HasFailedStage(stages) {
			return r.failPipelineFromStage(pipelineID, firstFailedOrSkippedStageID(stages), "pipeline failed because stage failed")
		}
		if r.scheduler.AllStagesSucceeded(stages) {
			if err := r.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_SUCCEEDED); err != nil {
				return pipeline_model.Pipeline{}, err
			}
			if err := r.reporter.ReportPipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_SUCCEEDED); err != nil {
				return pipeline_model.Pipeline{}, err
			}
			return r.store.GetPipeline(pipelineID)
		}
		runnableStages := r.scheduler.FindRunnableStages(stages)
		if len(runnableStages) == 0 {
			return pipeline_model.Pipeline{}, fmt.Errorf("no runnable stages for pipeline %s", pipelineID)
		}
		if err := r.executor.RunStage(ctx, runnableStages[0]); err != nil {
			if errors.Is(err, context.Canceled) {
				return r.markPipelineCanceled(pipelineID)
			}
			if ensureErr := r.ensureCurrentStageFailed(pipelineID, runnableStages[0].StageID, err.Error()); ensureErr != nil {
				return pipeline_model.Pipeline{}, ensureErr
			}
			failedPipeline, failErr := r.failPipelineFromStage(pipelineID, runnableStages[0].StageID, err.Error())
			if failErr != nil {
				return pipeline_model.Pipeline{}, failErr
			}
			return failedPipeline, err
		}
	}
}

func (r *DefaultPipelineRunner) markPipelineCanceled(pipelineID string) (pipeline_model.Pipeline, error) {
	pipeline, err := r.store.GetPipeline(pipelineID)
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if pipeline.Status == pipeline_model.PIPELINE_STATUS_RUNNING {
		if err := r.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_CANCELING); err != nil {
			return pipeline_model.Pipeline{}, err
		}
		if err := r.reporter.ReportPipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_CANCELING); err != nil {
			return pipeline_model.Pipeline{}, err
		}
	}
	if err := r.store.MarkRunningStageCanceled(pipelineID); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := r.store.MarkPendingStagesCanceled(pipelineID); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := r.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_CANCELED); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := r.reporter.ReportPipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_CANCELED); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	stages, err := r.store.ListStages(pipelineID)
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}
	for _, stage := range stages {
		if stage.Status == pipeline_model.STAGE_STATUS_CANCELED {
			if err := r.reporter.ReportStageStatus(stage.PipelineID, stage.StageID, pipeline_model.STAGE_STATUS_CANCELED); err != nil {
				return pipeline_model.Pipeline{}, err
			}
		}
	}
	return r.store.GetPipeline(pipelineID)
}

func (r *DefaultPipelineRunner) ensureCurrentStageFailed(pipelineID string, stageID string, errorMessage string) error {
	stage, err := r.findStage(pipelineID, stageID)
	if err != nil {
		return err
	}
	switch stage.Status {
	case pipeline_model.STAGE_STATUS_FAILED:
		return nil
	case pipeline_model.STAGE_STATUS_RUNNING:
		if err := r.store.UpdateStageStatusWithError(stageID, pipeline_model.STAGE_STATUS_FAILED, errorMessage); err != nil {
			return err
		}
	case pipeline_model.STAGE_STATUS_PENDING:
		if err := r.store.UpdateStageStatus(stageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
			return err
		}
		if err := r.store.UpdateStageStatusWithError(stageID, pipeline_model.STAGE_STATUS_FAILED, errorMessage); err != nil {
			return err
		}
	case pipeline_model.STAGE_STATUS_SUCCEEDED, pipeline_model.STAGE_STATUS_SKIPPED, pipeline_model.STAGE_STATUS_CANCELED:
		return fmt.Errorf("executor returned error for terminal stage %s with status %s", stageID, stage.Status)
	default:
		return fmt.Errorf("executor returned error for stage %s with unknown status %s", stageID, stage.Status)
	}
	if err := r.reporter.ReportStageStatus(pipelineID, stageID, pipeline_model.STAGE_STATUS_FAILED); err != nil {
		return err
	}
	return r.reporter.ReportStageMessage(pipelineID, stageID, errorMessage)
}

func (r *DefaultPipelineRunner) findStage(pipelineID string, stageID string) (pipeline_model.PipelineStage, error) {
	stages, err := r.store.ListStages(pipelineID)
	if err != nil {
		return pipeline_model.PipelineStage{}, err
	}
	for _, stage := range stages {
		if stage.StageID == stageID {
			return stage, nil
		}
	}
	return pipeline_model.PipelineStage{}, fmt.Errorf("stage %s not found in pipeline %s", stageID, pipelineID)
}

func (r *DefaultPipelineRunner) failPipelineFromStage(pipelineID string, failedOrSkippedStageID string, errorMessage string) (pipeline_model.Pipeline, error) {
	skippedStages, err := r.store.SkipBlockedStages(pipelineID, failedOrSkippedStageID, "")
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}
	for _, stage := range skippedStages {
		if err := r.reporter.ReportStageStatus(stage.PipelineID, stage.StageID, pipeline_model.STAGE_STATUS_SKIPPED); err != nil {
			return pipeline_model.Pipeline{}, err
		}
		if err := r.reporter.ReportStageMessage(stage.PipelineID, stage.StageID, stage.ErrorMessage); err != nil {
			return pipeline_model.Pipeline{}, err
		}
	}
	if err := r.store.UpdatePipelineStatusWithError(pipelineID, pipeline_model.PIPELINE_STATUS_FAILED, errorMessage); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := r.reporter.ReportPipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_FAILED); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	return r.store.GetPipeline(pipelineID)
}

func firstFailedOrSkippedStageID(stages []pipeline_model.PipelineStage) string {
	for _, stage := range stages {
		if stage.Status == pipeline_model.STAGE_STATUS_FAILED || stage.Status == pipeline_model.STAGE_STATUS_SKIPPED {
			return stage.StageID
		}
	}
	return ""
}
