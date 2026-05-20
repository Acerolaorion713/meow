package media_rpc

import (
	"context"
	"fmt"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
)

type QueuedPipelineRunner interface {
	RunQueuedPipeline(ctx context.Context, pipelineID string) (pipeline_model.Pipeline, error)
}

type QueuedPipelineRunnerFactory func(plan pipeline_model.PipelinePlan, paths media_storage.MediaWorkspacePaths) QueuedPipelineRunner

type PipelineWorker struct {
	store         pipeline_store.PipelineStore
	reporter      progress_reporter.ProgressReporter
	storageConfig config.StorageConfig
	newRunner     QueuedPipelineRunnerFactory
}

func NewPipelineWorker(store pipeline_store.PipelineStore, reporter progress_reporter.ProgressReporter, storageConfig config.StorageConfig, newRunner QueuedPipelineRunnerFactory) *PipelineWorker {
	return &PipelineWorker{store: store, reporter: reporter, storageConfig: storageConfig, newRunner: newRunner}
}

func (w *PipelineWorker) RunPipeline(ctx context.Context, pipelineID string) {
	pipeline, err := w.store.GetPipeline(pipelineID)
	if err != nil {
		w.markPipelineFailed(pipelineID, fmt.Sprintf("load pipeline: %v", err))
		return
	}
	if pipeline.Status == pipeline_model.PIPELINE_STATUS_CANCELED {
		return
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_QUEUED {
		return
	}

	plan, err := w.store.GetPipelinePlan(pipelineID)
	if err != nil {
		w.markPipelineFailed(pipelineID, fmt.Sprintf("load pipeline plan: %v", err))
		return
	}
	if w.newRunner == nil {
		w.markPipelineFailed(pipelineID, "queued runner factory is required")
		return
	}
	paths := media_storage.NewMediaWorkspacePaths(w.storageConfig, plan.PipelineID, plan.VideoID, plan.MediaVersion)
	runner := w.newRunner(plan, paths)
	pipeline, err = runner.RunQueuedPipeline(ctx, pipelineID)
	if err != nil && pipeline.PipelineID == "" {
		pipelineAfter, getErr := w.store.GetPipeline(pipelineID)
		if getErr == nil && pipelineAfter.Status == pipeline_model.PIPELINE_STATUS_CANCELED {
			return
		}
		w.markPipelineFailed(pipelineID, fmt.Sprintf("run queued pipeline: %v", err))
	}
}

func (w *PipelineWorker) markPipelineFailed(pipelineID string, errorMessage string) {
	if err := w.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err == nil {
		_ = w.reporter.ReportPipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_RUNNING)
	}
	if err := w.store.UpdatePipelineStatusWithError(pipelineID, pipeline_model.PIPELINE_STATUS_FAILED, errorMessage); err == nil {
		_ = w.reporter.ReportPipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_FAILED)
	}
}
