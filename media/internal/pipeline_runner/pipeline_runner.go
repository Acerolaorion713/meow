package pipeline_runner

import (
	"fmt"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
	"github.com/Aromatic05/Meow/media/internal/stage_executor"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
)

type MockPipelineRunner struct {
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
) *MockPipelineRunner {
	return &MockPipelineRunner{
		store:     store,
		scheduler: scheduler,
		executor:  executor,
		reporter:  reporter,
	}
}

func (r *MockPipelineRunner) RunPipeline(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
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

	if err := r.store.UpdatePipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := r.reporter.ReportPipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		return pipeline_model.Pipeline{}, err
	}

	for {
		stages, err := r.store.ListStages(pipeline.PipelineID)
		if err != nil {
			return pipeline_model.Pipeline{}, err
		}

		if r.scheduler.HasFailedStage(stages) {
			if err := r.store.UpdatePipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_FAILED); err != nil {
				return pipeline_model.Pipeline{}, err
			}
			if err := r.reporter.ReportPipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_FAILED); err != nil {
				return pipeline_model.Pipeline{}, err
			}
			return r.store.GetPipeline(pipeline.PipelineID)
		}

		if r.scheduler.AllStagesSucceeded(stages) {
			if err := r.store.UpdatePipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_SUCCEEDED); err != nil {
				return pipeline_model.Pipeline{}, err
			}
			if err := r.reporter.ReportPipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_SUCCEEDED); err != nil {
				return pipeline_model.Pipeline{}, err
			}
			return r.store.GetPipeline(pipeline.PipelineID)
		}

		runnableStages := r.scheduler.FindRunnableStages(stages)
		if len(runnableStages) == 0 {
			return pipeline_model.Pipeline{}, fmt.Errorf("no runnable stages for pipeline %s", pipeline.PipelineID)
		}

		if err := r.executor.RunStage(runnableStages[0]); err != nil {
			if updateErr := r.store.UpdatePipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_FAILED); updateErr != nil {
				return pipeline_model.Pipeline{}, updateErr
			}
			if reportErr := r.reporter.ReportPipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_FAILED); reportErr != nil {
				return pipeline_model.Pipeline{}, reportErr
			}
			failedPipeline, getErr := r.store.GetPipeline(pipeline.PipelineID)
			if getErr != nil {
				return pipeline_model.Pipeline{}, getErr
			}
			return failedPipeline, err
		}
	}
}
