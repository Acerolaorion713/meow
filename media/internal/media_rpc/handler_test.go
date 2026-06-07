package media_rpc

import (
	"os"
	"path/filepath"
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
)

type fakeSubmitter struct {
	submit func(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error)
}

func (s fakeSubmitter) Submit(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
	return s.submit(plan)
}

func TestUnknownOperation(t *testing.T) {
	handler := newTestHandler(t)
	response := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-1", Operation: "missing"})
	if response.GetRequestId() != "request-1" || response.GetOk() || response.GetErrorMessage() != "unknown operation: missing" {
		t.Fatalf("unexpected response: %+v", response)
	}
}

func TestSubmitPipelineReturnsQueued(t *testing.T) {
	handler := newTestHandler(t)
	handler.submitter = fakeSubmitter{submit: func(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
		return pipeline_model.Pipeline{PipelineID: plan.PipelineID, Status: pipeline_model.PIPELINE_STATUS_QUEUED}, nil
	}}

	response := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationSubmitPipeline, SubmitPipeline: &media_proto.SubmitPipelineRequest{Plan: localHlsProtoPlan("pipeline-001", "1111")}})
	if !response.GetOk() {
		t.Fatalf("ok = false: %s", response.GetErrorMessage())
	}
	if response.GetSubmitPipeline().GetStatus() != string(pipeline_model.PIPELINE_STATUS_QUEUED) {
		t.Fatalf("status = %q", response.GetSubmitPipeline().GetStatus())
	}
}

func TestSubmitLocalHlsReturnsQueued(t *testing.T) {
	handler := newTestHandler(t)
	handler.now = func() time.Time { return time.Unix(0, 123).UTC() }
	handler.submitter = fakeSubmitter{submit: func(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
		if plan.PipelineID != "local-hls-123" {
			t.Fatalf("pipeline id = %q", plan.PipelineID)
		}
		return pipeline_model.Pipeline{PipelineID: plan.PipelineID, Status: pipeline_model.PIPELINE_STATUS_QUEUED}, nil
	}}

	response := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationSubmitLocalHlsPipeline, SubmitLocalHlsPipeline: &media_proto.SubmitLocalHlsPipelineRequest{VideoId: "1111"}})
	if !response.GetOk() {
		t.Fatalf("ok = false: %s", response.GetErrorMessage())
	}
	if response.GetSubmitLocalHlsPipeline().GetStatus() != string(pipeline_model.PIPELINE_STATUS_QUEUED) {
		t.Fatalf("status = %q", response.GetSubmitLocalHlsPipeline().GetStatus())
	}
}

func TestSubmitLocalHlsDisabledForNonLocalBackend(t *testing.T) {
	handler := newTestHandler(t)
	handler.allowSubmitLocalHls = false
	response := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId: "request-1", Operation: OperationSubmitLocalHlsPipeline,
		SubmitLocalHlsPipeline: &media_proto.SubmitLocalHlsPipelineRequest{VideoId: "1111"},
	})
	if response.GetOk() || response.GetErrorMessage() == "" {
		t.Fatalf("expected explicit submit_local_hls rejection: %+v", response)
	}
}

func TestSubmitEntrypointsShareSubmitPipelineFlow(t *testing.T) {
	handler := newTestHandler(t)
	var count int32
	handler.submitter = fakeSubmitter{submit: func(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
		atomic.AddInt32(&count, 1)
		return pipeline_model.Pipeline{PipelineID: plan.PipelineID, Status: pipeline_model.PIPELINE_STATUS_QUEUED}, nil
	}}

	localResponse := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-local", Operation: OperationSubmitLocalHlsPipeline, SubmitLocalHlsPipeline: &media_proto.SubmitLocalHlsPipelineRequest{VideoId: "1111"}})
	if !localResponse.GetOk() {
		t.Fatalf("local submit failed: %s", localResponse.GetErrorMessage())
	}
	formalResponse := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-formal", Operation: OperationSubmitPipeline, SubmitPipeline: &media_proto.SubmitPipelineRequest{Plan: localHlsProtoPlan("pipeline-formal-1", "1111")}})
	if !formalResponse.GetOk() {
		t.Fatalf("formal submit failed: %s", formalResponse.GetErrorMessage())
	}
	if atomic.LoadInt32(&count) != 2 {
		t.Fatalf("submit calls = %d, want 2", count)
	}
}

func TestConcurrentSubmitDoesNotSerializeHandler(t *testing.T) {
	handler := newTestHandler(t)
	started := make(chan struct{}, 2)
	release := make(chan struct{})
	handler.submitter = fakeSubmitter{submit: func(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
		started <- struct{}{}
		<-release
		return pipeline_model.Pipeline{PipelineID: plan.PipelineID, Status: pipeline_model.PIPELINE_STATUS_QUEUED}, nil
	}}

	var wg sync.WaitGroup
	wg.Add(2)
	go func() {
		defer wg.Done()
		_ = handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationSubmitLocalHlsPipeline, SubmitLocalHlsPipeline: &media_proto.SubmitLocalHlsPipelineRequest{VideoId: "1111"}})
	}()
	go func() {
		defer wg.Done()
		_ = handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-2", Operation: OperationSubmitPipeline, SubmitPipeline: &media_proto.SubmitPipelineRequest{Plan: localHlsProtoPlan("pipeline-002", "1111")}})
	}()

	<-started
	<-started
	close(release)
	wg.Wait()
}

func TestGetPipelineStatusAndEvents(t *testing.T) {
	handler := newTestHandler(t)
	pipelineID := "pipeline-events-1"
	savePlan(t, handler.store, pipeline_model.NewLocalHlsPipelinePlan(pipelineID, "1111"))
	if err := handler.store.AppendPipelineEvent(pipeline_model.PipelineEvent{EventID: "event-1", PipelineID: pipelineID, StageID: pipelineID + "-probe_source", EventType: "stage_progress", Message: "progress", Progress: 42, CreatedAt: time.Date(2026, 5, 10, 1, 2, 3, 0, time.UTC)}); err != nil {
		t.Fatalf("AppendPipelineEvent() error = %v", err)
	}

	statusResponse := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-1", Operation: OperationGetPipelineStatus, GetPipelineStatus: &media_proto.GetPipelineStatusRequest{PipelineId: pipelineID}})
	if !statusResponse.GetOk() {
		t.Fatalf("status failed: %s", statusResponse.GetErrorMessage())
	}
	eventsResponse := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-2", Operation: OperationListPipelineEvents, ListPipelineEvents: &media_proto.ListPipelineEventsRequest{PipelineId: pipelineID}})
	if !eventsResponse.GetOk() || len(eventsResponse.GetListPipelineEvents().GetEvents()) != 1 {
		t.Fatalf("events response: %+v", eventsResponse)
	}
}

func TestGetPipelineStatusReturnsProbeMetadataForSucceededPipeline(t *testing.T) {
	handler := newTestHandler(t)
	pipelineID := "pipeline-status-metadata"
	plan := pipeline_model.NewLocalHlsPipelinePlan(pipelineID, "1111")
	savePlan(t, handler.store, plan)
	if err := handler.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}
	if err := handler.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	if err := handler.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_SUCCEEDED); err != nil {
		t.Fatal(err)
	}
	paths := handler.storage.GetWorkspacePaths(plan)
	if err := os.MkdirAll(paths.WorkspacePath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(paths.ProbeOutputPath, []byte(`{"format":{"duration":"28.433"},"streams":[{"codec_type":"video","codec_name":"h264","width":1920,"height":1080}]}`), 0o644); err != nil {
		t.Fatal(err)
	}

	response := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId:         "request-metadata",
		Operation:         OperationGetPipelineStatus,
		GetPipelineStatus: &media_proto.GetPipelineStatusRequest{PipelineId: pipelineID},
	})
	if !response.GetOk() {
		t.Fatalf("status failed: %s", response.GetErrorMessage())
	}
	status := response.GetGetPipelineStatus()
	if status.GetDurationMs() != 28433 || status.GetWidth() != 1920 || status.GetHeight() != 1080 {
		t.Fatalf("metadata = duration=%d width=%d height=%d", status.GetDurationMs(), status.GetWidth(), status.GetHeight())
	}
}

func TestGetPipelineStatusKeepsSucceededResponseWhenProbeMetadataMissing(t *testing.T) {
	handler := newTestHandler(t)
	pipelineID := "pipeline-status-missing-metadata"
	plan := pipeline_model.NewLocalHlsPipelinePlan(pipelineID, "1111")
	savePlan(t, handler.store, plan)
	if err := handler.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}
	if err := handler.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	if err := handler.store.UpdatePipelineStatus(pipelineID, pipeline_model.PIPELINE_STATUS_SUCCEEDED); err != nil {
		t.Fatal(err)
	}

	response := handler.Handle(&media_proto.MediaRpcRequest{
		RequestId:         "request-missing-metadata",
		Operation:         OperationGetPipelineStatus,
		GetPipelineStatus: &media_proto.GetPipelineStatusRequest{PipelineId: pipelineID},
	})
	if !response.GetOk() {
		t.Fatalf("status should remain an ok RPC response: %s", response.GetErrorMessage())
	}
	status := response.GetGetPipelineStatus()
	if status.GetStatus() != string(pipeline_model.PIPELINE_STATUS_SUCCEEDED) {
		t.Fatalf("status = %q", status.GetStatus())
	}
	if status.GetDurationMs() != 0 {
		t.Fatalf("durationMs = %d, want 0", status.GetDurationMs())
	}
	if status.GetErrorMessage() == "" {
		t.Fatal("expected metadata error message on status response")
	}
}

func TestCancelQueuedPipeline(t *testing.T) {
	handler := newTestHandler(t)
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-cancel-queued", "1111")
	if _, err := handler.store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}
	if err := handler.store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}
	response := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-cancel-queued", Operation: OperationCancelPipeline, CancelPipeline: &media_proto.CancelPipelineRequest{PipelineId: plan.PipelineID}})
	if !response.GetOk() || !response.GetCancelPipeline().GetAccepted() {
		t.Fatalf("unexpected cancel response: %+v", response)
	}
	pipeline, err := handler.store.GetPipeline(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_CANCELED {
		t.Fatalf("pipeline status = %s", pipeline.Status)
	}
	stages, err := handler.store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	for _, stage := range stages {
		if stage.Status != pipeline_model.STAGE_STATUS_CANCELED {
			t.Fatalf("stage %s status = %s", stage.StageID, stage.Status)
		}
	}
	events := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-events", Operation: OperationListPipelineEvents, ListPipelineEvents: &media_proto.ListPipelineEventsRequest{PipelineId: plan.PipelineID}})
	if !events.GetOk() || len(events.GetListPipelineEvents().GetEvents()) == 0 {
		t.Fatalf("cancel events missing: %+v", events)
	}
}

func TestCancelRunningPipelineAndRepeatedCancel(t *testing.T) {
	handler := newTestHandler(t)
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-cancel-running", "1111")
	if _, err := handler.store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}
	_ = handler.store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED)
	_ = handler.store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_RUNNING)
	canceled := make(chan struct{}, 1)
	handler.canceler.registry.Register(plan.PipelineID, func() { canceled <- struct{}{} })

	first := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-cancel-running-1", Operation: OperationCancelPipeline, CancelPipeline: &media_proto.CancelPipelineRequest{PipelineId: plan.PipelineID}})
	if !first.GetOk() || !first.GetCancelPipeline().GetAccepted() || first.GetCancelPipeline().GetStatus() != string(pipeline_model.PIPELINE_STATUS_CANCELING) {
		t.Fatalf("first cancel response: %+v", first)
	}
	select {
	case <-canceled:
	default:
		t.Fatal("running registry cancel not triggered")
	}

	second := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-cancel-running-2", Operation: OperationCancelPipeline, CancelPipeline: &media_proto.CancelPipelineRequest{PipelineId: plan.PipelineID}})
	if !second.GetOk() || !second.GetCancelPipeline().GetAccepted() || second.GetCancelPipeline().GetStatus() != string(pipeline_model.PIPELINE_STATUS_CANCELING) {
		t.Fatalf("second cancel response: %+v", second)
	}
}

func TestCancelTerminalAndUnknownPipeline(t *testing.T) {
	handler := newTestHandler(t)
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-cancel-terminal", "1111")
	if _, err := handler.store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}
	_ = handler.store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED)
	_ = handler.store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_RUNNING)
	_ = handler.store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_SUCCEEDED)

	terminal := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-cancel-terminal", Operation: OperationCancelPipeline, CancelPipeline: &media_proto.CancelPipelineRequest{PipelineId: plan.PipelineID}})
	if !terminal.GetOk() || terminal.GetCancelPipeline().GetAccepted() {
		t.Fatalf("terminal cancel response: %+v", terminal)
	}

	unknown := handler.Handle(&media_proto.MediaRpcRequest{RequestId: "request-cancel-unknown", Operation: OperationCancelPipeline, CancelPipeline: &media_proto.CancelPipelineRequest{PipelineId: "missing"}})
	if unknown.GetOk() {
		t.Fatalf("unknown cancel should fail: %+v", unknown)
	}
}

func newTestHandler(t *testing.T) *Handler {
	t.Helper()
	mediaHome := t.TempDir()
	storageConfig := config.StorageConfig{MediaHome: mediaHome, InputsPath: filepath.Join(mediaHome, "inputs"), WorkspacesPath: filepath.Join(mediaHome, "workspaces"), ObjectsPath: filepath.Join(mediaHome, "objects"), StatePath: filepath.Join(mediaHome, "state"), SocketsPath: filepath.Join(mediaHome, "sockets")}
	storage, err := media_storage.Initialize(storageConfig)
	if err != nil {
		t.Fatalf("Initialize() error = %v", err)
	}
	store, err := pipeline_store.OpenPipelineStore(filepath.Join(storageConfig.StatePath, "media.db"))
	if err != nil {
		t.Fatalf("OpenPipelineStore() error = %v", err)
	}
	t.Cleanup(func() { _ = store.Close() })

	queue := NewPipelineQueue(16)
	reporter := progress_reporter.NewProgressReporter(store)
	registry := NewPipelineCancelRegistry()
	canceler := NewPipelineCanceler(store, reporter, registry)
	return NewHandler(HandlerConfig{Store: store, Storage: storage, Reporter: reporter, Submitter: NewPipelineSubmitter(store, reporter, queue), Canceler: canceler})
}

func savePlan(t *testing.T, store pipeline_store.PipelineStore, plan pipeline_model.PipelinePlan) {
	t.Helper()
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatalf("SavePipeline() error = %v", err)
	}
}

func localHlsProtoPlan(pipelineID string, videoID string) *media_proto.PipelinePlan {
	return &media_proto.PipelinePlan{
		PipelineId:   pipelineID,
		VideoId:      videoID,
		SourceObject: &media_proto.ObjectRef{Bucket: "private", Key: "videos/" + videoID + "/raw/source.mp4"},
		OutputObject: &media_proto.ObjectRef{Bucket: "public", Prefix: "videos/" + videoID + "/"},
		Stages: []*media_proto.PipelineStagePlan{
			{StageId: pipelineID + "-prepare_workspace", StageType: string(pipeline_model.STAGE_TYPE_PREPARE_WORKSPACE), Config: &media_proto.StageConfig{Fields: map[string]string{}}},
			{StageId: pipelineID + "-probe_source", StageType: string(pipeline_model.STAGE_TYPE_PROBE_SOURCE), DependsOn: []string{pipelineID + "-prepare_workspace"}, Config: &media_proto.StageConfig{Fields: map[string]string{"probe_mode": "quick"}}},
			{StageId: pipelineID + "-transcode_hls_720p", StageType: string(pipeline_model.STAGE_TYPE_TRANSCODE_HLS_720P), DependsOn: []string{pipelineID + "-probe_source"}, Config: &media_proto.StageConfig{Fields: map[string]string{"bitrate": "1800k"}}},
			{StageId: pipelineID + "-extract_default_cover", StageType: string(pipeline_model.STAGE_TYPE_EXTRACT_DEFAULT_COVER), DependsOn: []string{pipelineID + "-probe_source"}, Config: &media_proto.StageConfig{Fields: map[string]string{}}},
			{StageId: pipelineID + "-extract_timeline_frames", StageType: string(pipeline_model.STAGE_TYPE_EXTRACT_TIMELINE_FRAMES), DependsOn: []string{pipelineID + "-probe_source"}, Config: &media_proto.StageConfig{Fields: map[string]string{}}},
			{StageId: pipelineID + "-verify_media_outputs", StageType: string(pipeline_model.STAGE_TYPE_VERIFY_MEDIA_OUTPUTS), DependsOn: []string{pipelineID + "-transcode_hls_720p", pipelineID + "-extract_default_cover", pipelineID + "-extract_timeline_frames"}, Config: &media_proto.StageConfig{Fields: map[string]string{}}},
			{StageId: pipelineID + "-publish_outputs", StageType: string(pipeline_model.STAGE_TYPE_PUBLISH_OUTPUTS), DependsOn: []string{pipelineID + "-verify_media_outputs"}, Config: &media_proto.StageConfig{Fields: map[string]string{}}},
		},
	}
}
