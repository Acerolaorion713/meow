package media_rpc

import (
	"fmt"
	"sync"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
)

type PipelineSubmitterImpl struct {
	store    pipeline_store.PipelineStore
	reporter progress_reporter.ProgressReporter
	queue    *PipelineQueue
	mu       sync.Mutex
}

func NewPipelineSubmitter(store pipeline_store.PipelineStore, reporter progress_reporter.ProgressReporter, queue *PipelineQueue) *PipelineSubmitterImpl {
	return &PipelineSubmitterImpl{store: store, reporter: reporter, queue: queue}
}

func (s *PipelineSubmitterImpl) Submit(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
	if plan.PipelineID == "" {
		return pipeline_model.Pipeline{}, fmt.Errorf("pipeline_id is required")
	}
	if s.store == nil || s.reporter == nil || s.queue == nil {
		return pipeline_model.Pipeline{}, fmt.Errorf("submitter dependencies are required")
	}

	s.mu.Lock()
	defer s.mu.Unlock()

	pipeline, err := s.store.SavePipeline(plan)
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if pipeline.PipelineID == "" {
		return pipeline_model.Pipeline{}, fmt.Errorf("saved pipeline is missing pipeline_id")
	}
	if err := s.reporter.ReportPipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_CREATED); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := s.store.UpdatePipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := s.reporter.ReportPipelineStatus(pipeline.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if err := s.queue.Enqueue(pipeline.PipelineID); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	return s.store.GetPipeline(pipeline.PipelineID)
}
