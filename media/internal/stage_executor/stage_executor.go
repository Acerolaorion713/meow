package stage_executor

import (
	"context"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

type StageStore interface {
	UpdateStageStatus(stageID string, status pipeline_model.StageStatus) error
}

type StageProgressReporter interface {
	ReportStageStatus(pipelineID string, stageID string, status pipeline_model.StageStatus) error
	ReportStageProgress(pipelineID string, stageID string, progress int, message string) error
	ReportStageMessage(pipelineID string, stageID string, message string) error
}

type StageExecutor interface {
	RunStage(ctx context.Context, stage pipeline_model.PipelineStage) error
}
