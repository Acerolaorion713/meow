package stage_executor

import (
	"time"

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
	RunStage(stage pipeline_model.PipelineStage) error
}

type MockStageExecutor struct {
	stageStore    StageStore
	reporter      StageProgressReporter
	failStageType pipeline_model.StageType
	stepDelay     time.Duration
}

type MockStageExecutorConfig struct {
	FailStageType pipeline_model.StageType
	StepDelay     time.Duration
}

func NewMockStageExecutor(stageStore StageStore, reporter StageProgressReporter, config MockStageExecutorConfig) *MockStageExecutor {
	return &MockStageExecutor{
		stageStore:    stageStore,
		reporter:      reporter,
		failStageType: config.FailStageType,
		stepDelay:     config.StepDelay,
	}
}

func (e *MockStageExecutor) RunStage(stage pipeline_model.PipelineStage) error {
	if err := e.stageStore.UpdateStageStatus(stage.StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		return err
	}
	if err := e.reporter.ReportStageStatus(stage.PipelineID, stage.StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		return err
	}
	if err := e.reporter.ReportStageProgress(stage.PipelineID, stage.StageID, 50, string(stage.Type)+" progress"); err != nil {
		return err
	}
	if e.stepDelay > 0 {
		time.Sleep(e.stepDelay)
	}

	if e.failStageType == stage.Type {
		if err := e.stageStore.UpdateStageStatus(stage.StageID, pipeline_model.STAGE_STATUS_FAILED); err != nil {
			return err
		}
		if err := e.reporter.ReportStageStatus(stage.PipelineID, stage.StageID, pipeline_model.STAGE_STATUS_FAILED); err != nil {
			return err
		}
		return e.reporter.ReportStageMessage(stage.PipelineID, stage.StageID, string(stage.Type)+" failed")
	}

	if err := e.stageStore.UpdateStageStatus(stage.StageID, pipeline_model.STAGE_STATUS_SUCCEEDED); err != nil {
		return err
	}
	if err := e.reporter.ReportStageProgress(stage.PipelineID, stage.StageID, 100, string(stage.Type)+" complete"); err != nil {
		return err
	}
	return e.reporter.ReportStageStatus(stage.PipelineID, stage.StageID, pipeline_model.STAGE_STATUS_SUCCEEDED)
}
