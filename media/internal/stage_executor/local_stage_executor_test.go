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

func TestPrepareWorkspaceCreatesSymlink(t *testing.T) {
	root := t.TempDir()
	paths := media_storage.NewMediaWorkspacePaths(config.StorageConfig{
		InputsPath:     filepath.Join(root, "inputs"),
		WorkspacesPath: filepath.Join(root, "workspaces"),
		ObjectsPath:    filepath.Join(root, "objects"),
	}, "pipeline-prepare", "video_001", "v1")

	if err := os.MkdirAll(filepath.Dir(paths.InputSourcePath), 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(paths.InputSourcePath, []byte("video"), 0o644); err != nil {
		t.Fatal(err)
	}

	if err := PrepareWorkspace(paths); err != nil {
		t.Fatal(err)
	}

	linkTarget, err := os.Readlink(paths.WorkspaceSourcePath)
	if err != nil {
		t.Fatal(err)
	}
	wantTarget, err := filepath.Abs(paths.InputSourcePath)
	if err != nil {
		t.Fatal(err)
	}
	if linkTarget != wantTarget {
		t.Fatalf("linkTarget = %q, want %q", linkTarget, wantTarget)
	}
}

func TestVerifyMediaOutputsSucceedsWhenPlaylistAndSegmentExist(t *testing.T) {
	root := t.TempDir()
	paths := media_storage.NewMediaWorkspacePaths(config.StorageConfig{
		InputsPath:     filepath.Join(root, "inputs"),
		WorkspacesPath: filepath.Join(root, "workspaces"),
		ObjectsPath:    filepath.Join(root, "objects"),
	}, "pipeline-verify", "video_001", "v1")

	if err := os.MkdirAll(paths.WorkspaceHlsPath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(paths.WorkspacePlaylistPath, []byte("#EXTM3U"), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(paths.WorkspaceHlsPath, "segment_000.ts"), []byte("ts"), 0o644); err != nil {
		t.Fatal(err)
	}

	if err := VerifyMediaOutputs(paths); err != nil {
		t.Fatal(err)
	}
}

func TestVerifyMediaOutputsFailsWithoutPlaylist(t *testing.T) {
	root := t.TempDir()
	paths := media_storage.NewMediaWorkspacePaths(config.StorageConfig{
		InputsPath:     filepath.Join(root, "inputs"),
		WorkspacesPath: filepath.Join(root, "workspaces"),
		ObjectsPath:    filepath.Join(root, "objects"),
	}, "pipeline-verify-fail", "video_001", "v1")

	if err := os.MkdirAll(paths.WorkspaceHlsPath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(paths.WorkspaceHlsPath, "segment_000.ts"), []byte("ts"), 0o644); err != nil {
		t.Fatal(err)
	}

	if err := VerifyMediaOutputs(paths); err == nil {
		t.Fatal("VerifyMediaOutputs() = nil, want error")
	}
}

func TestPublishMediaVersionCopiesWorkspaceOutput(t *testing.T) {
	root := t.TempDir()
	paths := media_storage.NewMediaWorkspacePaths(config.StorageConfig{
		InputsPath:     filepath.Join(root, "inputs"),
		WorkspacesPath: filepath.Join(root, "workspaces"),
		ObjectsPath:    filepath.Join(root, "objects"),
	}, "pipeline-publish", "video_001", "v1")

	if err := os.MkdirAll(paths.WorkspaceHlsPath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(paths.WorkspacePlaylistPath, []byte("#EXTM3U"), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(paths.WorkspaceHlsPath, "segment_000.ts"), []byte("ts"), 0o644); err != nil {
		t.Fatal(err)
	}

	if err := PublishMediaVersion(paths); err != nil {
		t.Fatal(err)
	}

	if _, err := os.Stat(paths.PublishPlaylistPath); err != nil {
		t.Fatal(err)
	}
	if _, err := os.Stat(filepath.Join(paths.PublishHlsPath, "segment_000.ts")); err != nil {
		t.Fatal(err)
	}
}

type failingStageExecutor struct{}

func (f failingStageExecutor) RunStage(stage pipeline_model.PipelineStage) error {
	return os.ErrPermission
}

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

func TestLocalStageExecutorCancellationDoesNotMarkFailed(t *testing.T) {
	store := &cancellationStageStore{statusByStageID: map[string]pipeline_model.StageStatus{}}
	reporter := &memoryStageReporter{}
	limiter := ffmpeg_executor.NewFfmpegProcessLimiter(1)
	if err := limiter.Acquire(context.Background()); err != nil {
		t.Fatal(err)
	}
	defer limiter.Release()

	executor := NewLocalStageExecutor(store, reporter, LocalStageExecutorConfig{
		Paths:   media_storage.MediaWorkspacePaths{},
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
