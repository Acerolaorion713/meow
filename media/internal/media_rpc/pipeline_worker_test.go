package media_rpc

import (
	"context"
	"errors"
	"path/filepath"
	"sync/atomic"
	"testing"
	"time"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
)

type fakeQueuedRunner struct {
	run func(ctx context.Context, pipelineID string) (pipeline_model.Pipeline, error)
}

func (r fakeQueuedRunner) RunQueuedPipeline(ctx context.Context, pipelineID string) (pipeline_model.Pipeline, error) {
	return r.run(ctx, pipelineID)
}

func TestPipelineWorkerRunsQueuedPipeline(t *testing.T) {
	store, reporter, storageConfig := openWorkerTestStore(t)
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-worker-success", "video_001", "v1")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}

	runCalled := make(chan string, 1)
	worker := NewPipelineWorker(store, reporter, storageConfig, func(restored pipeline_model.PipelinePlan, _ media_storage.MediaWorkspacePaths) QueuedPipelineRunner {
		if restored.SourceObject.Bucket == "" || restored.OutputObject.Bucket == "" {
			t.Fatalf("restored plan metadata missing: %+v", restored)
		}
		return fakeQueuedRunner{run: func(_ context.Context, pipelineID string) (pipeline_model.Pipeline, error) {
			runCalled <- pipelineID
			if err := store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
				return pipeline_model.Pipeline{}, err
			}
			if err := store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_SUCCEEDED); err != nil {
				return pipeline_model.Pipeline{}, err
			}
			return store.GetPipeline(pipelineID)
		}}
	})

	worker.RunPipeline(context.Background(), plan.PipelineID)
	select {
	case gotID := <-runCalled:
		if gotID != plan.PipelineID {
			t.Fatalf("runner got id %q", gotID)
		}
	default:
		t.Fatal("worker did not run queued pipeline")
	}
}

func TestPipelineWorkerMarksFailedWhenRunnerReturnsEmptyPipelineID(t *testing.T) {
	store, reporter, storageConfig := openWorkerTestStore(t)
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-worker-fail", "video_001", "v1")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}

	worker := NewPipelineWorker(store, reporter, storageConfig, func(_ pipeline_model.PipelinePlan, _ media_storage.MediaWorkspacePaths) QueuedPipelineRunner {
		return fakeQueuedRunner{run: func(_ context.Context, _ string) (pipeline_model.Pipeline, error) {
			return pipeline_model.Pipeline{}, errors.New("runner failed")
		}}
	})
	worker.RunPipeline(context.Background(), plan.PipelineID)

	pipeline, err := store.GetPipeline(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_FAILED {
		t.Fatalf("pipeline status = %q", pipeline.Status)
	}
}

func TestDispatcherRespectsMaxRunningPipelines(t *testing.T) {
	store, reporter, storageConfig := openWorkerTestStore(t)
	queue := NewPipelineQueue(8)
	defer queue.Close()

	plan1 := pipeline_model.NewLocalHlsPipelinePlan("pipeline-running-1", "video_001", "v1")
	plan2 := pipeline_model.NewLocalHlsPipelinePlan("pipeline-running-2", "video_001", "v1")
	for _, plan := range []pipeline_model.PipelinePlan{plan1, plan2} {
		if _, err := store.SavePipeline(plan); err != nil {
			t.Fatal(err)
		}
		if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
			t.Fatal(err)
		}
	}

	started := make(chan string, 2)
	release := make(chan struct{})
	var running int32
	var maxRunning int32

	worker := NewPipelineWorker(store, reporter, storageConfig, func(_ pipeline_model.PipelinePlan, _ media_storage.MediaWorkspacePaths) QueuedPipelineRunner {
		return fakeQueuedRunner{run: func(_ context.Context, pipelineID string) (pipeline_model.Pipeline, error) {
			started <- pipelineID
			current := atomic.AddInt32(&running, 1)
			for {
				peak := atomic.LoadInt32(&maxRunning)
				if current <= peak || atomic.CompareAndSwapInt32(&maxRunning, peak, current) {
					break
				}
			}
			if err := store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
				return pipeline_model.Pipeline{}, err
			}
			<-release
			atomic.AddInt32(&running, -1)
			if err := store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_SUCCEEDED); err != nil {
				return pipeline_model.Pipeline{}, err
			}
			return store.GetPipeline(pipelineID)
		}}
	})

	dispatcher := NewPipelineDispatcher(queue, worker, NewPipelineCancelRegistry(), 1)
	dispatcher.Start()
	defer dispatcher.Stop()

	_ = queue.Enqueue(plan1.PipelineID)
	_ = queue.Enqueue(plan2.PipelineID)

	first := <-started
	if first == "" {
		t.Fatal("first start is empty")
	}
	select {
	case second := <-started:
		t.Fatalf("second pipeline started too early: %s", second)
	case <-time.After(120 * time.Millisecond):
	}
	close(release)
	<-started
	if atomic.LoadInt32(&maxRunning) > 1 {
		t.Fatalf("max running = %d, want <= 1", maxRunning)
	}
}

func TestSubmitterReturnsQueuedWithoutWaitingWorker(t *testing.T) {
	store, reporter, _ := openWorkerTestStore(t)
	queue := NewPipelineQueue(8)
	defer queue.Close()

	submitter := NewPipelineSubmitter(store, reporter, queue)
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-submit-queued", "video_001", "v1")
	pipeline, err := submitter.Submit(plan)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_QUEUED {
		t.Fatalf("status = %q, want QUEUED", pipeline.Status)
	}
}

func TestSubmitterConcurrentSubmissionsReturnQuickly(t *testing.T) {
	store, reporter, _ := openWorkerTestStore(t)
	queue := NewPipelineQueue(8)
	defer queue.Close()
	submitter := NewPipelineSubmitter(store, reporter, queue)

	var completed int32
	done := make(chan struct{}, 2)
	submit := func(id string) {
		plan := pipeline_model.NewLocalHlsPipelinePlan(id, "video_001", "v1")
		if _, err := submitter.Submit(plan); err != nil {
			t.Errorf("Submit() error = %v", err)
		}
		atomic.AddInt32(&completed, 1)
		done <- struct{}{}
	}
	go submit("pipeline-concurrent-1")
	go submit("pipeline-concurrent-2")

	select {
	case <-done:
	case <-time.After(2 * time.Second):
		t.Fatal("first submit timed out")
	}
	select {
	case <-done:
	case <-time.After(2 * time.Second):
		t.Fatal("second submit timed out")
	}
	if atomic.LoadInt32(&completed) != 2 {
		t.Fatalf("completed = %d, want 2", completed)
	}
}

func openWorkerTestStore(t *testing.T) (pipeline_store.PipelineStore, progress_reporter.ProgressReporter, config.StorageConfig) {
	t.Helper()
	mediaHome := t.TempDir()
	storageConfig := config.StorageConfig{MediaHome: mediaHome, InputsPath: filepath.Join(mediaHome, "inputs"), WorkspacesPath: filepath.Join(mediaHome, "workspaces"), ObjectsPath: filepath.Join(mediaHome, "objects"), StatePath: filepath.Join(mediaHome, "state"), SocketsPath: filepath.Join(mediaHome, "sockets")}
	if _, err := media_storage.Initialize(storageConfig); err != nil {
		t.Fatal(err)
	}
	store, err := pipeline_store.OpenPipelineStore(filepath.Join(storageConfig.StatePath, "media.db"))
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { _ = store.Close() })
	return store, progress_reporter.NewProgressReporter(store), storageConfig
}
