package media_rpc

import (
	"path/filepath"
	"strings"
	"sync"
	"sync/atomic"
	"testing"
	"time"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/media_proto"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
)

type fakeRunner struct {
	pipeline pipeline_model.Pipeline
	err      error
}

func (r fakeRunner) RunPipeline(_ pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
	return r.pipeline, r.err
}

func TestUnknownOperation(t *testing.T) {
	handler := newTestHandler(t)

	response := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId: "request-1",
		Operation: "missing",
	})

	if response.GetRequestId() != "request-1" {
		t.Fatalf("request id = %q, want request-1", response.GetRequestId())
	}
	if response.GetOk() {
		t.Fatal("ok = true, want false")
	}
	if response.GetErrorMessage() != "unknown operation: missing" {
		t.Fatalf("error message = %q", response.GetErrorMessage())
	}
}

func TestValidationFailuresReturnResponse(t *testing.T) {
	handler := newTestHandler(t)
	cases := []struct {
		name    string
		request *media_proto.MediaRpcRequest
	}{
		{name: "nil request", request: nil},
		{name: "empty operation", request: &media_proto.MediaRpcRequest{RequestId: "request-1"}},
		{name: "submit missing body", request: &media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationSubmitLocalHlsPipeline}},
		{name: "submit empty video", request: &media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationSubmitLocalHlsPipeline, SubmitLocalHlsPipeline: &media_proto.SubmitLocalHlsPipelineRequest{MediaVersion: "v1"}}},
		{name: "submit empty version", request: &media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationSubmitLocalHlsPipeline, SubmitLocalHlsPipeline: &media_proto.SubmitLocalHlsPipelineRequest{VideoId: "video_001"}}},
		{name: "status missing body", request: &media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationGetPipelineStatus}},
		{name: "status empty pipeline", request: &media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationGetPipelineStatus, GetPipelineStatus: &media_proto.GetPipelineStatusRequest{}}},
		{name: "events missing body", request: &media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationListPipelineEvents}},
		{name: "events empty pipeline", request: &media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationListPipelineEvents, ListPipelineEvents: &media_proto.ListPipelineEventsRequest{}}},
	}

	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			response := handler.Handle(tc.request)
			if response == nil {
				t.Fatal("response is nil")
			}
			if tc.request != nil && response.GetRequestId() != tc.request.GetRequestId() {
				t.Fatalf("request id = %q, want %q", response.GetRequestId(), tc.request.GetRequestId())
			}
			if response.GetOk() {
				t.Fatalf("ok = true, want false: %s", response.GetErrorMessage())
			}
		})
	}
}

func TestEmptyRequestIDStillReturnsResponse(t *testing.T) {
	handler := newTestHandler(t)

	response := handler.Handle(&media_proto.MediaRpcRequest{
		Operation: "missing",
	})

	if response == nil {
		t.Fatal("response is nil")
	}
	if response.GetRequestId() != "" {
		t.Fatalf("request id = %q, want empty", response.GetRequestId())
	}
	if response.GetOk() {
		t.Fatal("ok = true, want false")
	}
}

func TestGetPipelineStatusReturnsPipelineAndStages(t *testing.T) {
	handler := newTestHandler(t)
	pipelineID := "pipeline-status-1"
	savePlan(t, handler.store, pipeline_model.NewLocalHlsPipelinePlan(pipelineID, "video_001", "v1"))

	response := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId: "request-1",
		Operation: OperationGetPipelineStatus,
		GetPipelineStatus: &media_proto.GetPipelineStatusRequest{
			PipelineId: pipelineID,
		},
	})

	if !response.GetOk() {
		t.Fatalf("ok = false: %s", response.GetErrorMessage())
	}
	status := response.GetGetPipelineStatus()
	if status.GetPipelineId() != pipelineID {
		t.Fatalf("pipeline id = %q, want %q", status.GetPipelineId(), pipelineID)
	}
	if status.GetStatus() != string(pipeline_model.PIPELINE_STATUS_CREATED) {
		t.Fatalf("status = %q", status.GetStatus())
	}
	if len(status.GetStages()) != 5 {
		t.Fatalf("stages = %d, want 5", len(status.GetStages()))
	}
	if status.GetStages()[0].GetStageType() != string(pipeline_model.STAGE_TYPE_PROBE_SOURCE) {
		t.Fatalf("first stage type = %q", status.GetStages()[0].GetStageType())
	}
}

func TestListPipelineEventsReturnsEvents(t *testing.T) {
	handler := newTestHandler(t)
	pipelineID := "pipeline-events-1"
	savePlan(t, handler.store, pipeline_model.NewLocalHlsPipelinePlan(pipelineID, "video_001", "v1"))
	if err := handler.store.AppendPipelineEvent(pipeline_model.PipelineEvent{
		EventID:    "event-1",
		PipelineID: pipelineID,
		StageID:    pipelineID + "-probe_source",
		EventType:  "stage_progress",
		Message:    "progress",
		Progress:   42,
		CreatedAt:  time.Date(2026, 5, 10, 1, 2, 3, 0, time.UTC),
	}); err != nil {
		t.Fatalf("AppendPipelineEvent() error = %v", err)
	}

	response := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId: "request-1",
		Operation: OperationListPipelineEvents,
		ListPipelineEvents: &media_proto.ListPipelineEventsRequest{
			PipelineId: pipelineID,
		},
	})

	if !response.GetOk() {
		t.Fatalf("ok = false: %s", response.GetErrorMessage())
	}
	events := response.GetListPipelineEvents().GetEvents()
	if len(events) != 1 {
		t.Fatalf("events = %d, want 1", len(events))
	}
	if events[0].GetProgress() != 42 {
		t.Fatalf("progress = %d, want 42", events[0].GetProgress())
	}
}

func TestRecoverPipelinesReturnsCounts(t *testing.T) {
	handler := newTestHandler(t)
	pipelineID := "pipeline-recover-1"
	savePlan(t, handler.store, pipeline_model.NewLocalHlsPipelinePlan(pipelineID, "video_001", "v1"))
	if err := handler.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatalf("UpdatePipelineStatus(QUEUED) error = %v", err)
	}
	if err := handler.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		t.Fatalf("UpdatePipelineStatus(RUNNING) error = %v", err)
	}
	if err := handler.store.UpdateStageStatus(pipelineID+"-probe_source", pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		t.Fatalf("UpdateStageStatus(RUNNING) error = %v", err)
	}

	response := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId:        "request-1",
		Operation:        OperationRecoverPipelines,
		RecoverPipelines: &media_proto.RecoverPipelinesRequest{},
	})

	if !response.GetOk() {
		t.Fatalf("ok = false: %s", response.GetErrorMessage())
	}
	recovery := response.GetRecoverPipelines()
	if recovery.GetRecoveredPipelines() != 1 {
		t.Fatalf("recovered pipelines = %d, want 1", recovery.GetRecoveredPipelines())
	}
	if recovery.GetRecoveredStages() != 1 {
		t.Fatalf("recovered stages = %d, want 1", recovery.GetRecoveredStages())
	}
}

func TestRecoverPipelinesNilBodyDoesNotPanic(t *testing.T) {
	handler := newTestHandler(t)

	response := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId: "request-1",
		Operation: OperationRecoverPipelines,
	})

	if !response.GetOk() {
		t.Fatalf("ok = false: %s", response.GetErrorMessage())
	}
	if response.GetRecoverPipelines() == nil {
		t.Fatal("recover response is nil")
	}
}

func TestSubmitLocalHlsPipelineUsesInjectedRunner(t *testing.T) {
	handler := newTestHandler(t)
	handler.now = func() time.Time {
		return time.Unix(0, 123).UTC()
	}
	handler.newRunner = func(plan pipeline_model.PipelinePlan, paths media_storage.MediaWorkspacePaths) PipelineRunner {
		if plan.VideoID != "video_001" {
			t.Fatalf("plan video id = %q", plan.VideoID)
		}
		if !strings.Contains(paths.InputSourcePath, filepath.Join("videos", "video_001", "source.mp4")) {
			t.Fatalf("input source path = %q", paths.InputSourcePath)
		}
		return fakeRunner{
			pipeline: pipeline_model.Pipeline{
				PipelineID: plan.PipelineID,
				Status:     pipeline_model.PIPELINE_STATUS_SUCCEEDED,
			},
		}
	}

	response := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId: "request-1",
		Operation: OperationSubmitLocalHlsPipeline,
		SubmitLocalHlsPipeline: &media_proto.SubmitLocalHlsPipelineRequest{
			VideoId:      "video_001",
			MediaVersion: "v1",
		},
	})

	if !response.GetOk() {
		t.Fatalf("ok = false: %s", response.GetErrorMessage())
	}
	submit := response.GetSubmitLocalHlsPipeline()
	if submit.GetPipelineId() != "local-hls-123" {
		t.Fatalf("pipeline id = %q, want local-hls-123", submit.GetPipelineId())
	}
	if submit.GetStatus() != string(pipeline_model.PIPELINE_STATUS_SUCCEEDED) {
		t.Fatalf("status = %q", submit.GetStatus())
	}
}

func TestSubmitLocalHlsPipelineSerializesRuns(t *testing.T) {
	handler := newTestHandler(t)
	started := make(chan string, 2)
	release := make(chan struct{})
	var entered int32
	handler.newRunner = func(plan pipeline_model.PipelinePlan, _ media_storage.MediaWorkspacePaths) PipelineRunner {
		return fakeRunnerFunc(func(_ pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
			if atomic.AddInt32(&entered, 1) == 1 {
				started <- plan.PipelineID
			} else {
				started <- plan.PipelineID
			}
			<-release
			atomic.AddInt32(&entered, -1)
			return pipeline_model.Pipeline{
				PipelineID: plan.PipelineID,
				Status:     pipeline_model.PIPELINE_STATUS_SUCCEEDED,
			}, nil
		})
	}

	var wg sync.WaitGroup
	wg.Add(2)
	results := make(chan *media_proto.MediaRpcResponse, 2)
	request := func(id string) {
		defer wg.Done()
		results <- handler.Handle(&media_proto.MediaRpcRequest{
			RequestId: id,
			Operation: OperationSubmitLocalHlsPipeline,
			SubmitLocalHlsPipeline: &media_proto.SubmitLocalHlsPipelineRequest{
				VideoId:      "video_001",
				MediaVersion: "v1",
			},
		})
	}

	go request("request-1")
	<-started
	go request("request-2")

	select {
	case <-started:
		t.Fatal("second submit entered runner before first finished")
	case <-time.After(150 * time.Millisecond):
	}

	close(release)
	wg.Wait()
	close(results)

	var count int
	for response := range results {
		if !response.GetOk() {
			t.Fatalf("ok = false: %s", response.GetErrorMessage())
		}
		count++
	}
	if count != 2 {
		t.Fatalf("responses = %d, want 2", count)
	}
}

type fakeRunnerFunc func(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error)

func (f fakeRunnerFunc) RunPipeline(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
	return f(plan)
}

func newTestHandler(t *testing.T) *Handler {
	t.Helper()

	mediaHome := t.TempDir()
	storageConfig := config.StorageConfig{
		MediaHome:      mediaHome,
		InputsPath:     filepath.Join(mediaHome, "inputs"),
		WorkspacesPath: filepath.Join(mediaHome, "workspaces"),
		ObjectsPath:    filepath.Join(mediaHome, "objects"),
		StatePath:      filepath.Join(mediaHome, "state"),
		SocketsPath:    filepath.Join(mediaHome, "sockets"),
	}
	if _, err := media_storage.Initialize(storageConfig); err != nil {
		t.Fatalf("Initialize() error = %v", err)
	}

	store, err := pipeline_store.OpenPipelineStore(filepath.Join(storageConfig.StatePath, "media.db"))
	if err != nil {
		t.Fatalf("OpenPipelineStore() error = %v", err)
	}
	t.Cleanup(func() {
		if err := store.Close(); err != nil {
			t.Fatalf("Close() error = %v", err)
		}
	})

	return NewHandler(HandlerConfig{
		Store:         store,
		Reporter:      progress_reporter.NewProgressReporter(store),
		Scheduler:     stage_scheduler.NewStageScheduler(),
		StorageConfig: storageConfig,
	})
}

func savePlan(t *testing.T, store pipeline_store.PipelineStore, plan pipeline_model.PipelinePlan) {
	t.Helper()

	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatalf("SavePipeline() error = %v", err)
	}
}
