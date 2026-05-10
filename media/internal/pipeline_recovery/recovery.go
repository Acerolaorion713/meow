package pipeline_recovery

import (
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
)

const (
	interruptedStageMessage    = "stage interrupted and marked failed"
	interruptedPipelineMessage = "pipeline interrupted and marked failed"
)

type RecoveryStore interface {
	ListPipelinesByStatus(status pipeline_model.PipelineStatus) ([]pipeline_model.Pipeline, error)
	ListStagesByStatus(status pipeline_model.StageStatus) ([]pipeline_model.PipelineStage, error)
	UpdatePipelineStatusWithError(pipelineID string, status pipeline_model.PipelineStatus, errorMessage string) error
	UpdateStageStatusWithError(stageID string, status pipeline_model.StageStatus, errorMessage string) error
}

type RecoveryResult struct {
	PipelineCount int
	StageCount    int
}

func RecoverInterruptedPipelines(store RecoveryStore, reporter progress_reporter.ProgressReporter) (int, error) {
	pipelines, err := store.ListPipelinesByStatus(pipeline_model.PIPELINE_STATUS_RUNNING)
	if err != nil {
		return 0, err
	}

	for _, pipeline := range pipelines {
		if err := store.UpdatePipelineStatusWithError(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_FAILED, interruptedPipelineMessage); err != nil {
			return 0, err
		}
		if err := reporter.ReportPipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_FAILED); err != nil {
			return 0, err
		}
	}

	return len(pipelines), nil
}

func RecoverInterruptedStages(store RecoveryStore, reporter progress_reporter.ProgressReporter) (int, error) {
	stages, err := store.ListStagesByStatus(pipeline_model.STAGE_STATUS_RUNNING)
	if err != nil {
		return 0, err
	}

	for _, stage := range stages {
		if err := store.UpdateStageStatusWithError(stage.StageID, pipeline_model.STAGE_STATUS_FAILED, interruptedStageMessage); err != nil {
			return 0, err
		}
		if err := reporter.ReportStageStatus(stage.PipelineID, stage.StageID, pipeline_model.STAGE_STATUS_FAILED); err != nil {
			return 0, err
		}
		if err := reporter.ReportStageMessage(stage.PipelineID, stage.StageID, interruptedStageMessage); err != nil {
			return 0, err
		}
	}

	return len(stages), nil
}

func RecoverInterrupted(store RecoveryStore, reporter progress_reporter.ProgressReporter) (RecoveryResult, error) {
	stageCount, err := RecoverInterruptedStages(store, reporter)
	if err != nil {
		return RecoveryResult{}, err
	}
	pipelineCount, err := RecoverInterruptedPipelines(store, reporter)
	if err != nil {
		return RecoveryResult{}, err
	}
	return RecoveryResult{
		PipelineCount: pipelineCount,
		StageCount:    stageCount,
	}, nil
}
