package media_rpc

import (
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
	run func(pipelineID string) (pipeline_model.Pipeline, error)
}

func (r fakeQueuedRunner) RunQueuedPipeline(pipelineID string) (pipeline_model.Pipeline, error) {
	return r.run(pipelineID)
}

func TestPipelineWorkerRunsQueuedPipeline(t *testing.T) {
	store, reporter, storageConfig := openWorkerTestStore(t)
	queue := NewPipelineQueue(8)
	defer queue.Close()

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-worker-success", "video_001", "v1")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}

	runCalled := make(chan string, 1)
	worker := NewPipelineWorker(store, reporter, queue, storageConfig, func(restored pipeline_model.PipelinePlan, _ media_storage.MediaWorkspacePaths) QueuedPipelineRunner {
		if restored.SourceObject.Bucket == "" || restored.OutputObject.Bucket == "" {
			t.Fatalf("restored plan metadata missing: %+v", restored)
		}
		return fakeQueuedRunner{run: func(pipelineID string) (pipeline_model.Pipeline, error) {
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
	worker.Start()
	defer worker.Stop()

	if err := queue.Enqueue(plan.PipelineID); err != nil {
		t.Fatal(err)
	}

	select {
	case gotID := <-runCalled:
		if gotID != plan.PipelineID {
			t.Fatalf("runner got id %q", gotID)
		}
	case <-time.After(2 * time.Second):
		t.Fatal("worker did not run queued pipeline")
	}

	pipeline, err := store.GetPipeline(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_SUCCEEDED {
		t.Fatalf("pipeline status = %q, want SUCCEEDED", pipeline.Status)
	}
}

func TestPipelineWorkerMarksFailedWhenRunnerReturnsEmptyPipelineID(t *testing.T) {
	store, reporter, storageConfig := openWorkerTestStore(t)
	queue := NewPipelineQueue(8)
	defer queue.Close()

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-worker-fail", "video_001", "v1")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}

	worker := NewPipelineWorker(store, reporter, queue, storageConfig, func(_ pipeline_model.PipelinePlan, _ media_storage.MediaWorkspacePaths) QueuedPipelineRunner {
		return fakeQueuedRunner{run: func(_ string) (pipeline_model.Pipeline, error) {
			return pipeline_model.Pipeline{}, errors.New("runner failed")
		}}
	})
	worker.Start()
	defer worker.Stop()

	if err := queue.Enqueue(plan.PipelineID); err != nil {
		t.Fatal(err)
	}

	deadline := time.After(2 * time.Second)
	for {
		pipeline, err := store.GetPipeline(plan.PipelineID)
		if err != nil {
			t.Fatal(err)
		}
		if pipeline.Status == pipeline_model.PIPELINE_STATUS_FAILED {
			if pipeline.ErrorMessage == "" {
				t.Fatal("expected error message on failed pipeline")
			}
			break
		}
		select {
		case <-deadline:
			t.Fatal("pipeline did not fail in time")
		default:
			time.Sleep(10 * time.Millisecond)
		}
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
