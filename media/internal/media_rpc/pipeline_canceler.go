package media_rpc

import (
	"fmt"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
)

type CancelResult struct {
	PipelineID string
	Status     pipeline_model.PipelineStatus
	Accepted   bool
	Message    string
}

type PipelineCanceler struct {
	store    pipeline_store.PipelineStore
	reporter progress_reporter.ProgressReporter
	registry *PipelineCancelRegistry
}

func NewPipelineCanceler(store pipeline_store.PipelineStore, reporter progress_reporter.ProgressReporter, registry *PipelineCancelRegistry) *PipelineCanceler {
	return &PipelineCanceler{store: store, reporter: reporter, registry: registry}
}

func (c *PipelineCanceler) Cancel(pipelineID string) (CancelResult, error) {
	if pipelineID == "" {
		return CancelResult{}, fmt.Errorf("pipeline_id is required")
	}
	pipeline, err := c.store.GetPipeline(pipelineID)
	if err != nil {
		return CancelResult{}, err
	}
	switch pipeline.Status {
	case pipeline_model.PIPELINE_STATUS_QUEUED:
		if err := c.store.MarkPendingStagesCanceled(pipelineID); err != nil {
			return CancelResult{}, err
		}
		if err := c.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_CANCELED); err != nil {
			return CancelResult{}, err
		}
		if err := c.reporter.ReportPipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_CANCELED); err != nil {
			return CancelResult{}, err
		}
		stages, err := c.store.ListStages(pipelineID)
		if err != nil {
			return CancelResult{}, err
		}
		for _, stage := range stages {
			if stage.Status == pipeline_model.STAGE_STATUS_CANCELED {
				if err := c.reporter.ReportStageStatus(pipelineID, stage.StageID, pipeline_model.STAGE_STATUS_CANCELED); err != nil {
					return CancelResult{}, err
				}
			}
		}
		return CancelResult{PipelineID: pipelineID, Status: pipeline_model.PIPELINE_STATUS_CANCELED, Accepted: true, Message: "queued pipeline canceled"}, nil
	case pipeline_model.PIPELINE_STATUS_RUNNING:
		if err := c.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_CANCELING); err != nil {
			return CancelResult{}, err
		}
		if err := c.reporter.ReportPipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_CANCELING); err != nil {
			return CancelResult{}, err
		}
		_ = c.registry.Cancel(pipelineID)
		return CancelResult{PipelineID: pipelineID, Status: pipeline_model.PIPELINE_STATUS_CANCELING, Accepted: true, Message: "running pipeline cancel requested"}, nil
	case pipeline_model.PIPELINE_STATUS_CANCELING:
		_ = c.registry.Cancel(pipelineID)
		return CancelResult{PipelineID: pipelineID, Status: pipeline_model.PIPELINE_STATUS_CANCELING, Accepted: true, Message: "pipeline is canceling"}, nil
	default:
		if pipeline_model.IsTerminalPipelineStatus(pipeline.Status) {
			return CancelResult{PipelineID: pipelineID, Status: pipeline.Status, Accepted: false, Message: "terminal pipeline cannot be canceled"}, nil
		}
		return CancelResult{PipelineID: pipelineID, Status: pipeline.Status, Accepted: false, Message: "pipeline is not cancelable"}, nil
	}
}
