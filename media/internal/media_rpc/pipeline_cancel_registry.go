package media_rpc

import (
	"context"
	"sync"
)

type PipelineCancelRegistry struct {
	mu      sync.Mutex
	cancels map[string]context.CancelFunc
}

func NewPipelineCancelRegistry() *PipelineCancelRegistry {
	return &PipelineCancelRegistry{cancels: map[string]context.CancelFunc{}}
}

func (r *PipelineCancelRegistry) Register(pipelineID string, cancel context.CancelFunc) {
	r.mu.Lock()
	defer r.mu.Unlock()
	r.cancels[pipelineID] = cancel
}

func (r *PipelineCancelRegistry) Unregister(pipelineID string) {
	r.mu.Lock()
	defer r.mu.Unlock()
	delete(r.cancels, pipelineID)
}

func (r *PipelineCancelRegistry) Cancel(pipelineID string) bool {
	r.mu.Lock()
	cancel, ok := r.cancels[pipelineID]
	r.mu.Unlock()
	if !ok {
		return false
	}
	cancel()
	return true
}
