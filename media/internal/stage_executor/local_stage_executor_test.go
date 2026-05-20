package stage_executor

import (
	"context"
	"errors"
	"os"
	"path/filepath"
	"testing"
	"time"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/ffmpeg_executor"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

type cancellationStageStore struct {
	statusByStageID map[string]pipeline_model.StageStatus
}

func (s *cancellationStageStore) UpdateStageStatus(stageID string, status pipeline_model.StageStatus) error {
	s.statusByStageID[stageID] = status
	return nil
}

func (s *cancellationStageStore) UpdateStageStatusWithError(stageID string, status pipeline_model.StageStatus, errorMessage string) error {
	s.statusByStageID[stageID] = status
	return nil
}

type fakeLocalFfmpeg struct {
	request ffmpeg_executor.TranscodeHlsRequest
	err     error
}

func (f *fakeLocalFfmpeg) TranscodeHls720p(_ context.Context, request ffmpeg_executor.TranscodeHlsRequest, _ func(int) error) error {
	f.request = request
	return f.err
}

type fakeMediaStorage struct {
	probeInfo           ffmpeg_executor.ProbeInfo
	prepareCalled       bool
	verifyCalled        bool
	publishCalled       bool
	readProbeInfoCalled bool
	errByCall           map[string]error
}

func (s *fakeMediaStorage) PrepareWorkspace(ctx context.Context, plan pipeline_model.PipelinePlan) (media_storage.MediaWorkspacePaths, error) {
	s.prepareCalled = true
	if err := ctx.Err(); err != nil {
		return media_storage.MediaWorkspacePaths{}, err
	}
	if err, ok := s.errByCall["prepare"]; ok {
		return media_storage.MediaWorkspacePaths{}, err
	}
	return media_storage.MediaWorkspacePaths{}, nil
}

func (s *fakeMediaStorage) GetWorkspacePaths(plan pipeline_model.PipelinePlan) media_storage.MediaWorkspacePaths {
	return media_storage.MediaWorkspacePaths{}
}

func (s *fakeMediaStorage) ReadProbeInfo(ctx context.Context, plan pipeline_model.PipelinePlan) (ffmpeg_executor.ProbeInfo, error) {
	s.readProbeInfoCalled = true
	if err := ctx.Err(); err != nil {
		return ffmpeg_executor.ProbeInfo{}, err
	}
	if err, ok := s.errByCall["read_probe"]; ok {
		return ffmpeg_executor.ProbeInfo{}, err
	}
	return s.probeInfo, nil
}

func (s *fakeMediaStorage) VerifyMediaOutputs(ctx context.Context, plan pipeline_model.PipelinePlan) error {
	s.verifyCalled = true
	if err := ctx.Err(); err != nil {
		return err
	}
	if err, ok := s.errByCall["verify"]; ok {
		return err
	}
	return nil
}

func (s *fakeMediaStorage) PublishMediaVersion(ctx context.Context, plan pipeline_model.PipelinePlan) error {
	s.publishCalled = true
	if err := ctx.Err(); err != nil {
		return err
	}
	if err, ok := s.errByCall["publish"]; ok {
		return err
	}
	return nil
}

func TestLocalStageExecutorCancellationDoesNotMarkFailed(t *testing.T) {
	store := &cancellationStageStore{statusByStageID: map[string]pipeline_model.StageStatus{}}
	reporter := &memoryStageReporter{}
	limiter := ffmpeg_executor.NewFfmpegProcessLimiter(1)
	if err := limiter.Acquire(context.Background()); err != nil {
		t.Fatal(err)
	}
	defer limiter.Release()

	executor := NewLocalStageExecutor(store, reporter, LocalStageExecutorConfig{
		Plan: pipeline_model.NewLocalHlsPipelinePlan("pipeline-cancel", "video_001", "v1"),
		Storage: &fakeMediaStorage{
			probeInfo: ffmpeg_executor.ProbeInfo{Duration: 1},
			errByCall: map[string]error{},
		},
		Ffmpeg:  &fakeLocalFfmpeg{},
		Limiter: limiter,
	})
	stage := pipeline_model.PipelineStage{
		StageID:    "stage-cancel",
		PipelineID: "pipeline-cancel",
		Type:       pipeline_model.STAGE_TYPE_TRANSCODE_HLS_720P,
		Status:     pipeline_model.STAGE_STATUS_PENDING,
	}

	ctx, cancel := context.WithCancel(context.Background())
	done := make(chan error, 1)
	go func() {
		done <- executor.RunStage(ctx, stage)
	}()

	deadline := time.After(2 * time.Second)
	for {
		if store.statusByStageID[stage.StageID] == pipeline_model.STAGE_STATUS_RUNNING {
			break
		}
		select {
		case <-deadline:
			t.Fatal("stage never entered RUNNING")
		default:
		}
	}
	cancel()
	err := <-done
	if !errors.Is(err, context.Canceled) {
		t.Fatalf("RunStage() error = %v, want context.Canceled", err)
	}
	if store.statusByStageID[stage.StageID] == pipeline_model.STAGE_STATUS_FAILED {
		t.Fatal("stage was incorrectly marked FAILED on cancellation")
	}
}

func TestLocalStageExecutorTranscodeReadsProbeFromStorage(t *testing.T) {
	root := t.TempDir()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-probe-storage", "video_001", "v1")
	paths := media_storage.NewMediaWorkspacePaths(config.StorageConfig{
		InputsPath:     filepath.Join(root, "inputs"),
		WorkspacesPath: filepath.Join(root, "workspaces"),
		ObjectsPath:    filepath.Join(root, "objects"),
	}, plan.PipelineID, plan.VideoID, plan.MediaVersion)
	storage := &fakeMediaStorage{
		probeInfo: ffmpeg_executor.ProbeInfo{Duration: 9.5, Width: 1280, Height: 720, CodecName: "h264"},
		errByCall: map[string]error{},
	}
	ffmpeg := &fakeLocalFfmpeg{}
	stage := pipeline_model.PipelineStage{
		StageID:    plan.PipelineID + "-transcode_hls_720p",
		PipelineID: plan.PipelineID,
		Type:       pipeline_model.STAGE_TYPE_TRANSCODE_HLS_720P,
		Status:     pipeline_model.STAGE_STATUS_PENDING,
	}

	executor := NewLocalStageExecutor(&memoryStageStore{statusByStageID: map[string]pipeline_model.StageStatus{}}, &memoryStageReporter{}, LocalStageExecutorConfig{
		Plan:    plan,
		Paths:   paths,
		Storage: storage,
		Ffmpeg:  ffmpeg,
	})
	if err := executor.RunStage(context.Background(), stage); err != nil {
		t.Fatal(err)
	}
	if !storage.readProbeInfoCalled {
		t.Fatal("ReadProbeInfo was not called")
	}
	if ffmpeg.request.DurationSeconds != 9.5 {
		t.Fatalf("DurationSeconds = %v", ffmpeg.request.DurationSeconds)
	}
}

func TestLocalStageExecutorVerifyAndPublishDelegatesToStorage(t *testing.T) {
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-storage-delegate", "video_001", "v1")
	storage := &fakeMediaStorage{errByCall: map[string]error{}}
	executor := NewLocalStageExecutor(&memoryStageStore{statusByStageID: map[string]pipeline_model.StageStatus{}}, &memoryStageReporter{}, LocalStageExecutorConfig{
		Plan:    plan,
		Storage: storage,
	})
	verifyStage := pipeline_model.PipelineStage{StageID: plan.PipelineID + "-verify", PipelineID: plan.PipelineID, Type: pipeline_model.STAGE_TYPE_VERIFY_MEDIA_OUTPUTS}
	publishStage := pipeline_model.PipelineStage{StageID: plan.PipelineID + "-publish", PipelineID: plan.PipelineID, Type: pipeline_model.STAGE_TYPE_PUBLISH_MEDIA_VERSION}

	if err := executor.RunStage(context.Background(), verifyStage); err != nil {
		t.Fatal(err)
	}
	if err := executor.RunStage(context.Background(), publishStage); err != nil {
		t.Fatal(err)
	}
	if !storage.verifyCalled || !storage.publishCalled {
		t.Fatalf("verifyCalled=%v publishCalled=%v", storage.verifyCalled, storage.publishCalled)
	}
}

func TestLocalStageExecutorNormalErrorMarksFailed(t *testing.T) {
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-failed-stage", "video_001", "v1")
	storage := &fakeMediaStorage{errByCall: map[string]error{"verify": os.ErrNotExist}}
	store := &cancellationStageStore{statusByStageID: map[string]pipeline_model.StageStatus{}}
	executor := NewLocalStageExecutor(store, &memoryStageReporter{}, LocalStageExecutorConfig{Plan: plan, Storage: storage})
	stage := pipeline_model.PipelineStage{StageID: "stage-verify", PipelineID: plan.PipelineID, Type: pipeline_model.STAGE_TYPE_VERIFY_MEDIA_OUTPUTS}

	err := executor.RunStage(context.Background(), stage)
	if !errors.Is(err, os.ErrNotExist) {
		t.Fatalf("RunStage() error = %v", err)
	}
	if store.statusByStageID[stage.StageID] != pipeline_model.STAGE_STATUS_FAILED {
		t.Fatalf("status = %s", store.statusByStageID[stage.StageID])
	}
}
