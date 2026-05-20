package media_rpc

import "context"

type PipelineDispatcher struct {
	queue               *PipelineQueue
	worker              *PipelineWorker
	cancelRegistry      *PipelineCancelRegistry
	maxRunningPipelines int
	stop                chan struct{}
	done                chan struct{}
	runningTokens       chan struct{}
}

func NewPipelineDispatcher(queue *PipelineQueue, worker *PipelineWorker, cancelRegistry *PipelineCancelRegistry, maxRunningPipelines int) *PipelineDispatcher {
	if maxRunningPipelines <= 0 {
		maxRunningPipelines = 1
	}
	return &PipelineDispatcher{
		queue:               queue,
		worker:              worker,
		cancelRegistry:      cancelRegistry,
		maxRunningPipelines: maxRunningPipelines,
		stop:                make(chan struct{}),
		done:                make(chan struct{}),
		runningTokens:       make(chan struct{}, maxRunningPipelines),
	}
}

func (d *PipelineDispatcher) Start() {
	go d.loop()
}

func (d *PipelineDispatcher) Stop() {
	close(d.stop)
	<-d.done
}

func (d *PipelineDispatcher) loop() {
	defer close(d.done)
	for {
		select {
		case <-d.stop:
			return
		case pipelineID, ok := <-d.queue.Jobs():
			if !ok {
				return
			}
			select {
			case d.runningTokens <- struct{}{}:
			case <-d.stop:
				return
			}
			go d.runPipeline(pipelineID)
		}
	}
}

func (d *PipelineDispatcher) runPipeline(pipelineID string) {
	defer func() { <-d.runningTokens }()
	ctx, cancel := context.WithCancel(context.Background())
	d.cancelRegistry.Register(pipelineID, cancel)
	defer d.cancelRegistry.Unregister(pipelineID)
	defer cancel()
	d.worker.RunPipeline(ctx, pipelineID)
}
