package media_rpc

import (
	"fmt"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
)

type QueuedPipelineRunner interface {
	RunQueuedPipeline(pipelineID string) (pipeline_model.Pipeline, error)
}

type QueuedPipelineRunnerFactory func(plan pipeline_model.PipelinePlan, paths media_storage.MediaWorkspacePaths) QueuedPipelineRunner

type PipelineWorker struct {
	store         pipeline_store.PipelineStore
	reporter      progress_reporter.ProgressReporter
	queue         *PipelineQueue
	storageConfig config.StorageConfig
	newRunner     QueuedPipelineRunnerFactory
	stop          chan struct{}
	done          chan struct{}
}

func NewPipelineWorker(store pipeline_store.PipelineStore, reporter progress_reporter.ProgressReporter, queue *PipelineQueue, storageConfig config.StorageConfig, newRunner QueuedPipelineRunnerFactory) *PipelineWorker {
	return &PipelineWorker{
		store:         store,
		reporter:      reporter,
		queue:         queue,
		storageConfig: storageConfig,
		newRunner:     newRunner,
		stop:          make(chan struct{}),
		done:          make(chan struct{}),
	}
}

func (w *PipelineWorker) Start() {
	go w.loop()
}

func (w *PipelineWorker) Stop() {
	close(w.stop)
	<-w.done
}

func (w *PipelineWorker) loop() {
	defer close(w.done)
	for {
		select {
		case <-w.stop:
			return
		case pipelineID, ok := <-w.queue.Jobs():
			if !ok {
				return
			}
			w.runPipeline(pipelineID)
		}
	}
}

func (w *PipelineWorker) runPipeline(pipelineID string) {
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
	pipeline, err := runner.RunQueuedPipeline(pipelineID)
	if err != nil {
		if pipeline.PipelineID == "" {
			w.markPipelineFailed(pipelineID, fmt.Sprintf("run queued pipeline: %v", err))
		}
		return
	}
	if pipeline.PipelineID == "" {
		w.markPipelineFailed(pipelineID, "run queued pipeline returned empty pipeline_id")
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
