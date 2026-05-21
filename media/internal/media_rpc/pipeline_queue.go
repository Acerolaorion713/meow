package media_rpc

import "fmt"

type PipelineQueue struct {
	jobs chan string
}

func NewPipelineQueue(bufferSize int) *PipelineQueue {
	if bufferSize <= 0 {
		bufferSize = 128
	}
	return &PipelineQueue{jobs: make(chan string, bufferSize)}
}

func (q *PipelineQueue) Enqueue(pipelineID string) error {
	if pipelineID == "" {
		return fmt.Errorf("pipeline_id is required")
	}
	q.jobs <- pipelineID
	return nil
}

func (q *PipelineQueue) Jobs() <-chan string {
	return q.jobs
}

func (q *PipelineQueue) Close() {
	close(q.jobs)
}
