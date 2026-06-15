package stage_executor

import (
	"context"
	"errors"
	"os"
	"path/filepath"
	"sync"
	"testing"
	"time"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/ffmpeg_executor"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/subtitle_parser"
)

type cancellationStageStore struct {
	mu              sync.RWMutex
	statusByStageID map[string]pipeline_model.StageStatus
}

func (s *cancellationStageStore) UpdateStageStatus(stageID string, status pipeline_model.StageStatus) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	s.statusByStageID[stageID] = status
	return nil
}

func (s *cancellationStageStore) UpdateStageStatusWithError(stageID string, status pipeline_model.StageStatus, errorMessage string) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	s.statusByStageID[stageID] = status
	return nil
}

func (s *cancellationStageStore) Status(stageID string) pipeline_model.StageStatus {
	s.mu.RLock()
	defer s.mu.RUnlock()
	return s.statusByStageID[stageID]
}

type fakeLocalFfmpeg struct {
	request        ffmpeg_executor.TranscodeHlsRequest
	err            error
	coverDuration  float64
	framesDuration float64
	coverCalled    bool
	framesCalled   bool
}

func (f *fakeLocalFfmpeg) TranscodeHls720p(_ context.Context, request ffmpeg_executor.TranscodeHlsRequest, _ func(int) error) error {
	f.request = request
	return f.err
}
func (f *fakeLocalFfmpeg) ExtractDefaultCover(_ context.Context, _ string, _ string, durationSeconds float64) error {
	f.coverCalled = true
	f.coverDuration = durationSeconds
	return f.err
}
func (f *fakeLocalFfmpeg) ExtractTimelineFrames(_ context.Context, _ string, _ string, durationSeconds float64, _ int) error {
	f.framesCalled = true
	f.framesDuration = durationSeconds
	return f.err
}

type fakeLocalFfprobe struct {
	probeInfo ffmpeg_executor.ProbeInfo
	err       error
}

func (f *fakeLocalFfprobe) Probe(_ context.Context, _ string, _ string) (ffmpeg_executor.ProbeInfo, error) {
	return f.probeInfo, f.err
}

type fakeMediaStorage struct {
	probeInfo           ffmpeg_executor.ProbeInfo
	prepareCalled       bool
	verifyCalled        bool
	publishCalled       bool
	readProbeInfoCalled bool
	errByCall           map[string]error
}

func TestLocalStageExecutorExtractStagesCallFfmpeg(t *testing.T) {
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-extract", "1111")
	storage := &fakeMediaStorage{
		probeInfo: ffmpeg_executor.ProbeInfo{Duration: 8.0},
		errByCall: map[string]error{},
	}
	ffmpeg := &fakeLocalFfmpeg{}
	executor := NewLocalStageExecutor(&memoryStageStore{statusByStageID: map[string]pipeline_model.StageStatus{}}, &memoryStageReporter{}, LocalStageExecutorConfig{
		Plan:    plan,
		Storage: storage,
		Ffmpeg:  ffmpeg,
	})
	cover := pipeline_model.PipelineStage{StageID: "stage-cover", PipelineID: plan.PipelineID, Type: pipeline_model.STAGE_TYPE_EXTRACT_DEFAULT_COVER}
	frames := pipeline_model.PipelineStage{StageID: "stage-frames", PipelineID: plan.PipelineID, Type: pipeline_model.STAGE_TYPE_EXTRACT_TIMELINE_FRAMES}
	if err := executor.RunStage(context.Background(), cover); err != nil {
		t.Fatal(err)
	}
	if err := executor.RunStage(context.Background(), frames); err != nil {
		t.Fatal(err)
	}
	if !ffmpeg.coverCalled || !ffmpeg.framesCalled {
		t.Fatalf("coverCalled=%v framesCalled=%v", ffmpeg.coverCalled, ffmpeg.framesCalled)
	}
}

func TestLocalStageExecutorParseSubtitle(t *testing.T) {
	root := t.TempDir()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-sub", "1111")
	plan.SubtitleInputs = []pipeline_model.SubtitleInput{
		{Language: "zh", Bucket: "private", Key: "videos/1111/raw/subtitles/zh.srt", Format: "srt"},
	}
	paths := media_storage.NewMediaWorkspacePaths(config.StorageConfig{
		InputsPath: filepath.Join(root, "inputs"), WorkspacesPath: filepath.Join(root, "workspaces"), ObjectsPath: filepath.Join(root, "objects"),
	}, plan.PipelineID, plan.VideoID)
	if err := os.MkdirAll(paths.WorkspaceSubtitlesPath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.MkdirAll(paths.WorkspaceRawSubtitlesPath, 0o755); err != nil {
		t.Fatal(err)
	}
	rawSubtitlePath := paths.WorkspaceSubtitleSourcePath("zh", "srt")
	if err := os.WriteFile(rawSubtitlePath, []byte("1\n00:00:00,000 --> 00:00:01,000\nhello\n"), 0o644); err != nil {
		t.Fatal(err)
	}
	executor := NewLocalStageExecutor(&memoryStageStore{statusByStageID: map[string]pipeline_model.StageStatus{}}, &memoryStageReporter{}, LocalStageExecutorConfig{
		Plan: plan, Paths: paths, SubtitleParser: subtitle_parser.NewSubtitleParser(),
	})
	stage := pipeline_model.PipelineStage{
		StageID: "stage-subtitle", PipelineID: plan.PipelineID, Type: pipeline_model.STAGE_TYPE_PARSE_SUBTITLE,
		Config: map[string]string{"subtitle_language": "zh"},
	}
	if err := executor.RunStage(context.Background(), stage); err != nil {
		t.Fatal(err)
	}
	out, err := os.ReadFile(paths.WorkspaceSubtitleVttPath("zh"))
	if err != nil {
		t.Fatal(err)
	}
	if string(out[:6]) != "WEBVTT" {
		t.Fatalf("subtitle output should start with WEBVTT: %q", string(out))
	}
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

func (s *fakeMediaStorage) PublishOutputs(ctx context.Context, plan pipeline_model.PipelinePlan) error {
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
		Plan: pipeline_model.NewLocalHlsPipelinePlan("pipeline-cancel", "1111"),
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
		if store.Status(stage.StageID) == pipeline_model.STAGE_STATUS_RUNNING {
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
	if store.Status(stage.StageID) == pipeline_model.STAGE_STATUS_FAILED {
		t.Fatal("stage was incorrectly marked FAILED on cancellation")
	}
}

func TestLocalStageExecutorTranscodeReadsProbeFromStorage(t *testing.T) {
	root := t.TempDir()
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-probe-storage", "1111")
	paths := media_storage.NewMediaWorkspacePaths(config.StorageConfig{
		InputsPath:     filepath.Join(root, "inputs"),
		WorkspacesPath: filepath.Join(root, "workspaces"),
		ObjectsPath:    filepath.Join(root, "objects"),
	}, plan.PipelineID, plan.VideoID)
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

func TestLocalStageExecutorProbeRejectsInvalidDuration(t *testing.T) {
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-invalid-duration", "1111")
	store := &memoryStageStore{statusByStageID: map[string]pipeline_model.StageStatus{}}
	executor := NewLocalStageExecutor(store, &memoryStageReporter{}, LocalStageExecutorConfig{
		Plan:    plan,
		Ffprobe: &fakeLocalFfprobe{probeInfo: ffmpeg_executor.ProbeInfo{Duration: 0, Width: 1280, Height: 720}},
	})
	stage := pipeline_model.PipelineStage{
		StageID:    plan.PipelineID + "-probe_source",
		PipelineID: plan.PipelineID,
		Type:       pipeline_model.STAGE_TYPE_PROBE_SOURCE,
		Status:     pipeline_model.STAGE_STATUS_PENDING,
	}

	err := executor.RunStage(context.Background(), stage)
	if err == nil {
		t.Fatal("expected invalid duration error")
	}
	if store.statusByStageID[stage.StageID] != pipeline_model.STAGE_STATUS_FAILED {
		t.Fatalf("status = %s", store.statusByStageID[stage.StageID])
	}
}

func TestLocalStageExecutorVerifyAndPublishDelegatesToStorage(t *testing.T) {
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-storage-delegate", "1111")
	storage := &fakeMediaStorage{errByCall: map[string]error{}}
	executor := NewLocalStageExecutor(&memoryStageStore{statusByStageID: map[string]pipeline_model.StageStatus{}}, &memoryStageReporter{}, LocalStageExecutorConfig{
		Plan:    plan,
		Storage: storage,
	})
	verifyStage := pipeline_model.PipelineStage{StageID: plan.PipelineID + "-verify", PipelineID: plan.PipelineID, Type: pipeline_model.STAGE_TYPE_VERIFY_MEDIA_OUTPUTS}
	publishStage := pipeline_model.PipelineStage{StageID: plan.PipelineID + "-publish", PipelineID: plan.PipelineID, Type: pipeline_model.STAGE_TYPE_PUBLISH_OUTPUTS}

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
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-failed-stage", "1111")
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
