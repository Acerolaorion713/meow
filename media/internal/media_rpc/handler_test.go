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
		{name: "submit pipeline missing body", request: &media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationSubmitPipeline}},
		{name: "submit pipeline missing plan", request: &media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationSubmitPipeline, SubmitPipeline: &media_proto.SubmitPipelineRequest{}}},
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

func TestSubmitPipelineUsesInjectedRunner(t *testing.T) {
	handler := newTestHandler(t)
	handler.newRunner = func(plan pipeline_model.PipelinePlan, _ media_storage.MediaWorkspacePaths) PipelineRunner {
		if plan.PipelineID != "pipeline-001" {
			t.Fatalf("plan pipeline id = %q", plan.PipelineID)
		}
		if plan.SourceObject.Bucket != "inputs" || plan.SourceObject.Key != "videos/video_001/source.mp4" {
			t.Fatalf("unexpected source object: %+v", plan.SourceObject)
		}
		if plan.OutputObject.Bucket != "objects" || plan.OutputObject.Prefix != "videos/video_001/media/v1/" {
			t.Fatalf("unexpected output object: %+v", plan.OutputObject)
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
		Operation: OperationSubmitPipeline,
		SubmitPipeline: &media_proto.SubmitPipelineRequest{
			Plan: localHlsProtoPlan("pipeline-001", "video_001", "v1"),
		},
	})

	if !response.GetOk() {
		t.Fatalf("ok = false: %s", response.GetErrorMessage())
	}
	submit := response.GetSubmitPipeline()
	if submit.GetPipelineId() != "pipeline-001" {
		t.Fatalf("pipeline id = %q, want pipeline-001", submit.GetPipelineId())
	}
	if submit.GetStatus() != string(pipeline_model.PIPELINE_STATUS_SUCCEEDED) {
		t.Fatalf("status = %q", submit.GetStatus())
	}
}

func TestSubmitPipelineAndSubmitLocalHlsShareSubmitPath(t *testing.T) {
	handler := newTestHandler(t)
	var runCount int32
	handler.newRunner = func(plan pipeline_model.PipelinePlan, _ media_storage.MediaWorkspacePaths) PipelineRunner {
		atomic.AddInt32(&runCount, 1)
		return fakeRunner{
			pipeline: pipeline_model.Pipeline{
				PipelineID: plan.PipelineID,
				Status:     pipeline_model.PIPELINE_STATUS_SUCCEEDED,
			},
		}
	}

	localResponse := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId: "request-local",
		Operation: OperationSubmitLocalHlsPipeline,
		SubmitLocalHlsPipeline: &media_proto.SubmitLocalHlsPipelineRequest{
			VideoId:      "video_001",
			MediaVersion: "v1",
		},
	})
	if !localResponse.GetOk() {
		t.Fatalf("local submit failed: %s", localResponse.GetErrorMessage())
	}

	formalResponse := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId: "request-formal",
		Operation: OperationSubmitPipeline,
		SubmitPipeline: &media_proto.SubmitPipelineRequest{
			Plan: localHlsProtoPlan("pipeline-formal-1", "video_001", "v1"),
		},
	})
	if !formalResponse.GetOk() {
		t.Fatalf("formal submit failed: %s", formalResponse.GetErrorMessage())
	}

	if atomic.LoadInt32(&runCount) != 2 {
		t.Fatalf("runner invocations = %d, want 2", runCount)
	}
}

func TestSubmitPipelineStatusAndEventsAreQueryable(t *testing.T) {
	handler := newTestHandler(t)
	handler.newRunner = func(plan pipeline_model.PipelinePlan, _ media_storage.MediaWorkspacePaths) PipelineRunner {
		return fakeRunnerFunc(func(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
			pipeline, err := handler.store.SavePipeline(plan)
			if err != nil {
				return pipeline_model.Pipeline{}, err
			}
			if err := handler.store.AppendPipelineEvent(pipeline_model.PipelineEvent{
				EventID:    "event-submit-pipeline",
				PipelineID: plan.PipelineID,
				StageID:    plan.Stages[0].StageID,
				EventType:  "stage_progress",
				Message:    "accepted",
				Progress:   1,
				CreatedAt:  time.Now().UTC(),
			}); err != nil {
				return pipeline_model.Pipeline{}, err
			}
			return pipeline, nil
		})
	}

	pipelineID := "pipeline-query-1"
	submitResponse := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId: "request-submit",
		Operation: OperationSubmitPipeline,
		SubmitPipeline: &media_proto.SubmitPipelineRequest{
			Plan: localHlsProtoPlan(pipelineID, "video_001", "v1"),
		},
	})
	if !submitResponse.GetOk() {
		t.Fatalf("submit failed: %s", submitResponse.GetErrorMessage())
	}

	statusResponse := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId: "request-status",
		Operation: OperationGetPipelineStatus,
		GetPipelineStatus: &media_proto.GetPipelineStatusRequest{
			PipelineId: pipelineID,
		},
	})
	if !statusResponse.GetOk() {
		t.Fatalf("status failed: %s", statusResponse.GetErrorMessage())
	}
	if statusResponse.GetGetPipelineStatus().GetPipelineId() != pipelineID {
		t.Fatalf("status pipeline id = %q, want %q", statusResponse.GetGetPipelineStatus().GetPipelineId(), pipelineID)
	}

	eventsResponse := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId: "request-events",
		Operation: OperationListPipelineEvents,
		ListPipelineEvents: &media_proto.ListPipelineEventsRequest{
			PipelineId: pipelineID,
		},
	})
	if !eventsResponse.GetOk() {
		t.Fatalf("events failed: %s", eventsResponse.GetErrorMessage())
	}
	if len(eventsResponse.GetListPipelineEvents().GetEvents()) == 0 {
		t.Fatal("events = 0, want at least 1")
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

func localHlsProtoPlan(pipelineID string, videoID string, mediaVersion string) *media_proto.PipelinePlan {
	return &media_proto.PipelinePlan{
		PipelineId:   pipelineID,
		VideoId:      videoID,
		MediaVersion: mediaVersion,
		SourceObject: &media_proto.ObjectRef{
			Bucket: "inputs",
			Key:    "videos/" + videoID + "/source.mp4",
		},
		OutputObject: &media_proto.ObjectRef{
			Bucket: "objects",
			Prefix: "videos/" + videoID + "/media/" + mediaVersion + "/",
		},
		Stages: []*media_proto.PipelineStagePlan{
			{
				StageId:   pipelineID + "-probe_source",
				StageType: string(pipeline_model.STAGE_TYPE_PROBE_SOURCE),
				Config:    &media_proto.StageConfig{Fields: map[string]string{}},
			},
			{
				StageId:   pipelineID + "-prepare_workspace",
				StageType: string(pipeline_model.STAGE_TYPE_PREPARE_WORKSPACE),
				DependsOn: []string{pipelineID + "-probe_source"},
				Config:    &media_proto.StageConfig{Fields: map[string]string{}},
			},
			{
				StageId:   pipelineID + "-transcode_hls_720p",
				StageType: string(pipeline_model.STAGE_TYPE_TRANSCODE_HLS_720P),
				DependsOn: []string{pipelineID + "-prepare_workspace"},
				Config:    &media_proto.StageConfig{Fields: map[string]string{}},
			},
			{
				StageId:   pipelineID + "-verify_media_outputs",
				StageType: string(pipeline_model.STAGE_TYPE_VERIFY_MEDIA_OUTPUTS),
				DependsOn: []string{pipelineID + "-transcode_hls_720p"},
				Config:    &media_proto.StageConfig{Fields: map[string]string{}},
			},
			{
				StageId:   pipelineID + "-publish_media_version",
				StageType: string(pipeline_model.STAGE_TYPE_PUBLISH_MEDIA_VERSION),
				DependsOn: []string{pipelineID + "-verify_media_outputs"},
				Config:    &media_proto.StageConfig{Fields: map[string]string{}},
			},
		},
	}
}
