package media_storage

import (
	"context"
	"os"
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

func TestInitializeCreatesRuntimeDirectories(t *testing.T) {
	mediaHome := t.TempDir()
	storageConfig := config.StorageConfig{
		MediaHome:      mediaHome,
		InputsPath:     filepath.Join(mediaHome, "inputs"),
		WorkspacesPath: filepath.Join(mediaHome, "workspaces"),
		ObjectsPath:    filepath.Join(mediaHome, "objects"),
		StatePath:      filepath.Join(mediaHome, "state"),
		SocketsPath:    filepath.Join(mediaHome, "sockets"),
	}

	if _, err := Initialize(storageConfig); err != nil {
		t.Fatalf("Initialize() error = %v", err)
	}

	for _, path := range []string{
		storageConfig.InputsPath,
		storageConfig.WorkspacesPath,
		storageConfig.ObjectsPath,
		storageConfig.StatePath,
		storageConfig.SocketsPath,
	} {
		info, err := os.Stat(path)
		if err != nil {
			t.Fatalf("Stat(%q) error = %v", path, err)
		}
		if !info.IsDir() {
			t.Fatalf("%q is not a directory", path)
		}
	}
}

func TestPrepareWorkspaceCreatesHlsDirectoryAndSourceSymlink(t *testing.T) {
	storage, plan, paths := newLocalStoragePlan(t, "pipeline-prepare")
	if err := os.MkdirAll(filepath.Dir(paths.InputSourcePath), 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(paths.InputSourcePath, []byte("video"), 0o644); err != nil {
		t.Fatal(err)
	}

	preparedPaths, err := storage.PrepareWorkspace(context.Background(), plan)
	if err != nil {
		t.Fatal(err)
	}
	if preparedPaths.WorkspacePath != paths.WorkspacePath {
		t.Fatalf("WorkspacePath = %q", preparedPaths.WorkspacePath)
	}
	if _, err := os.Stat(paths.WorkspaceHlsPath); err != nil {
		t.Fatalf("WorkspaceHlsPath stat: %v", err)
	}
	if _, err := os.Lstat(paths.WorkspaceSourcePath); err != nil {
		t.Fatalf("WorkspaceSourcePath lstat: %v", err)
	}
}

func TestVerifyMediaOutputsValidation(t *testing.T) {
	storage, plan, paths := newLocalStoragePlan(t, "pipeline-verify")
	if err := os.MkdirAll(paths.WorkspaceHlsPath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(paths.WorkspacePlaylistPath, []byte("#EXTM3U"), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(paths.WorkspaceHlsPath, "segment_000.ts"), []byte("ts"), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := storage.VerifyMediaOutputs(context.Background(), plan); err != nil {
		t.Fatalf("VerifyMediaOutputs() error = %v", err)
	}

	missingPlaylistPlan := plan
	missingPlaylistPlan.PipelineID = "pipeline-verify-missing-playlist"
	missingPaths := storage.GetWorkspacePaths(missingPlaylistPlan)
	if err := os.MkdirAll(missingPaths.WorkspaceHlsPath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(missingPaths.WorkspaceHlsPath, "segment_000.ts"), []byte("ts"), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := storage.VerifyMediaOutputs(context.Background(), missingPlaylistPlan); err == nil {
		t.Fatal("missing playlist should fail")
	}

	emptyPlaylistPlan := plan
	emptyPlaylistPlan.PipelineID = "pipeline-verify-empty-playlist"
	emptyPaths := storage.GetWorkspacePaths(emptyPlaylistPlan)
	if err := os.MkdirAll(emptyPaths.WorkspaceHlsPath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(emptyPaths.WorkspacePlaylistPath, []byte(""), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(emptyPaths.WorkspaceHlsPath, "segment_000.ts"), []byte("ts"), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := storage.VerifyMediaOutputs(context.Background(), emptyPlaylistPlan); err == nil {
		t.Fatal("empty playlist should fail")
	}

	missingSegmentPlan := plan
	missingSegmentPlan.PipelineID = "pipeline-verify-missing-segment"
	missingSegmentPaths := storage.GetWorkspacePaths(missingSegmentPlan)
	if err := os.MkdirAll(missingSegmentPaths.WorkspaceHlsPath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(missingSegmentPaths.WorkspacePlaylistPath, []byte("#EXTM3U"), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := storage.VerifyMediaOutputs(context.Background(), missingSegmentPlan); err == nil {
		t.Fatal("missing segment should fail")
	}
}

func TestPublishMediaVersionCopiesWorkspaceOutputs(t *testing.T) {
	storage, plan, paths := newLocalStoragePlan(t, "pipeline-publish")
	if err := os.MkdirAll(paths.WorkspaceHlsPath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(paths.WorkspacePlaylistPath, []byte("#EXTM3U"), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(filepath.Join(paths.WorkspaceHlsPath, "segment_000.ts"), []byte("ts"), 0o644); err != nil {
		t.Fatal(err)
	}

	if err := storage.PublishMediaVersion(context.Background(), plan); err != nil {
		t.Fatal(err)
	}

	if _, err := os.Stat(paths.PublishPlaylistPath); err != nil {
		t.Fatal(err)
	}
	if _, err := os.Stat(filepath.Join(paths.PublishHlsPath, "segment_000.ts")); err != nil {
		t.Fatal(err)
	}
}

func TestReadProbeInfo(t *testing.T) {
	storage, plan, paths := newLocalStoragePlan(t, "pipeline-probe-info")
	if err := os.MkdirAll(paths.WorkspacePath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(paths.ProbeOutputPath, []byte(`{"format":{"duration":"12.34"},"streams":[{"codec_type":"video","codec_name":"h264","width":1280,"height":720}]}`), 0o644); err != nil {
		t.Fatal(err)
	}
	info, err := storage.ReadProbeInfo(context.Background(), plan)
	if err != nil {
		t.Fatal(err)
	}
	if info.Duration != 12.34 || info.Width != 1280 || info.Height != 720 || info.CodecName != "h264" {
		t.Fatalf("unexpected probe info: %+v", info)
	}

	missingPlan := plan
	missingPlan.PipelineID = "pipeline-probe-missing"
	if _, err := storage.ReadProbeInfo(context.Background(), missingPlan); err == nil {
		t.Fatal("missing probe.json should fail")
	}

	invalidPlan := plan
	invalidPlan.PipelineID = "pipeline-probe-invalid"
	invalidPaths := storage.GetWorkspacePaths(invalidPlan)
	if err := os.MkdirAll(invalidPaths.WorkspacePath, 0o755); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(invalidPaths.ProbeOutputPath, []byte(`{invalid-json`), 0o644); err != nil {
		t.Fatal(err)
	}
	if _, err := storage.ReadProbeInfo(context.Background(), invalidPlan); err == nil {
		t.Fatal("invalid probe.json should fail")
	}
}

func newLocalStoragePlan(t *testing.T, pipelineID string) (*LocalMediaStorage, pipeline_model.PipelinePlan, MediaWorkspacePaths) {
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
	storage, err := Initialize(storageConfig)
	if err != nil {
		t.Fatal(err)
	}
	plan := pipeline_model.NewLocalHlsPipelinePlan(pipelineID, "video_001", "v1")
	return storage, plan, storage.GetWorkspacePaths(plan)
}
