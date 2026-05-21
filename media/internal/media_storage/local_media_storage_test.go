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
	createCompleteOutputs(t, paths, false)
	if err := storage.VerifyMediaOutputs(context.Background(), plan); err != nil {
		t.Fatalf("VerifyMediaOutputs() error = %v", err)
	}

	missingPlaylistPlan := plan
	missingPlaylistPlan.PipelineID = "pipeline-verify-missing-playlist"
	missingPaths := storage.GetWorkspacePaths(missingPlaylistPlan)
	createCompleteOutputs(t, missingPaths, false)
	_ = os.Remove(missingPaths.WorkspacePlaylistPath)
	if err := storage.VerifyMediaOutputs(context.Background(), missingPlaylistPlan); err == nil {
		t.Fatal("missing playlist should fail")
	}

	emptyPlaylistPlan := plan
	emptyPlaylistPlan.PipelineID = "pipeline-verify-empty-playlist"
	emptyPaths := storage.GetWorkspacePaths(emptyPlaylistPlan)
	createCompleteOutputs(t, emptyPaths, false)
	if err := os.WriteFile(emptyPaths.WorkspacePlaylistPath, []byte(""), 0o644); err != nil {
		t.Fatal(err)
	}
	if err := storage.VerifyMediaOutputs(context.Background(), emptyPlaylistPlan); err == nil {
		t.Fatal("empty playlist should fail")
	}

	missingSegmentPlan := plan
	missingSegmentPlan.PipelineID = "pipeline-verify-missing-segment"
	missingSegmentPaths := storage.GetWorkspacePaths(missingSegmentPlan)
	createCompleteOutputs(t, missingSegmentPaths, false)
	_ = os.Remove(filepath.Join(missingSegmentPaths.WorkspaceHlsPath, "segment_000001.ts"))
	if err := storage.VerifyMediaOutputs(context.Background(), missingSegmentPlan); err == nil {
		t.Fatal("missing segment should fail")
	}

	missingCoverPlan := plan
	missingCoverPlan.PipelineID = "pipeline-verify-missing-cover"
	missingCoverPaths := storage.GetWorkspacePaths(missingCoverPlan)
	createCompleteOutputs(t, missingCoverPaths, false)
	_ = os.Remove(missingCoverPaths.WorkspaceCoverPath)
	if err := storage.VerifyMediaOutputs(context.Background(), missingCoverPlan); err == nil {
		t.Fatal("missing cover should fail")
	}

	missingFramePlan := plan
	missingFramePlan.PipelineID = "pipeline-verify-missing-frame"
	missingFramePaths := storage.GetWorkspacePaths(missingFramePlan)
	createCompleteOutputs(t, missingFramePaths, false)
	_ = os.Remove(filepath.Join(missingFramePaths.WorkspaceFramesPath, "frame_000001.jpg"))
	if err := storage.VerifyMediaOutputs(context.Background(), missingFramePlan); err == nil {
		t.Fatal("missing frame should fail")
	}

	subtitleEmptyPlan := plan
	subtitleEmptyPlan.PipelineID = "pipeline-verify-empty-subtitle"
	subtitleEmptyPlan.SubtitleInputs = []pipeline_model.SubtitleInput{{Language: "zh", Bucket: "private", Key: "videos/1111/raw/subtitles/zh.srt", Format: "srt"}}
	subtitleEmptyPaths := storage.GetWorkspacePaths(subtitleEmptyPlan)
	createCompleteOutputs(t, subtitleEmptyPaths, false)
	_ = os.WriteFile(subtitleEmptyPaths.WorkspaceSubtitleVttPath("zh"), []byte(""), 0o644)
	if err := storage.VerifyMediaOutputs(context.Background(), subtitleEmptyPlan); err == nil {
		t.Fatal("empty subtitle should fail")
	}

	subtitleInvalidPlan := plan
	subtitleInvalidPlan.PipelineID = "pipeline-verify-invalid-subtitle"
	subtitleInvalidPlan.SubtitleInputs = []pipeline_model.SubtitleInput{{Language: "zh", Bucket: "private", Key: "videos/1111/raw/subtitles/zh.srt", Format: "srt"}}
	subtitleInvalidPaths := storage.GetWorkspacePaths(subtitleInvalidPlan)
	createCompleteOutputs(t, subtitleInvalidPaths, false)
	_ = os.WriteFile(subtitleInvalidPaths.WorkspaceSubtitleVttPath("zh"), []byte("not vtt"), 0o644)
	if err := storage.VerifyMediaOutputs(context.Background(), subtitleInvalidPlan); err == nil {
		t.Fatal("invalid subtitle should fail")
	}
}

func TestPublishOutputsCopiesWorkspaceOutputs(t *testing.T) {
	storage, plan, paths := newLocalStoragePlan(t, "pipeline-publish")
	plan.SubtitleInputs = []pipeline_model.SubtitleInput{{Language: "zh", Bucket: "private", Key: "videos/1111/raw/subtitles/zh.srt", Format: "srt"}}
	paths = storage.GetWorkspacePaths(plan)
	createCompleteOutputs(t, paths, true)

	if err := storage.PublishOutputs(context.Background(), plan); err != nil {
		t.Fatal(err)
	}

	if _, err := os.Stat(paths.PublishPlaylistPath); err != nil {
		t.Fatal(err)
	}
	if _, err := os.Stat(filepath.Join(paths.PublishHlsPath, "segment_000001.ts")); err != nil {
		t.Fatal(err)
	}
	if _, err := os.Stat(paths.PublishCoverPath); err != nil {
		t.Fatal(err)
	}
	if _, err := os.Stat(filepath.Join(paths.PublishFramesPath, "frame_000001.jpg")); err != nil {
		t.Fatal(err)
	}
	if _, err := os.Stat(filepath.Join(paths.PublishSubtitlesPath, "zh.vtt")); err != nil {
		t.Fatal(err)
	}
}

func createCompleteOutputs(t *testing.T, paths MediaWorkspacePaths, includeSubtitle bool) {
	t.Helper()
	_ = os.MkdirAll(paths.WorkspaceHlsPath, 0o755)
	_ = os.MkdirAll(paths.WorkspacePosterPath, 0o755)
	_ = os.MkdirAll(paths.WorkspaceFramesPath, 0o755)
	_ = os.MkdirAll(paths.WorkspaceSubtitlesPath, 0o755)
	_ = os.WriteFile(paths.WorkspacePlaylistPath, []byte("#EXTM3U"), 0o644)
	_ = os.WriteFile(filepath.Join(paths.WorkspaceHlsPath, "segment_000001.ts"), []byte("ts"), 0o644)
	_ = os.WriteFile(paths.WorkspaceCoverPath, []byte("jpg"), 0o644)
	_ = os.WriteFile(filepath.Join(paths.WorkspaceFramesPath, "frame_000001.jpg"), []byte("jpg"), 0o644)
	if includeSubtitle {
		_ = os.WriteFile(paths.WorkspaceSubtitleVttPath("zh"), []byte("WEBVTT\n\n00:00:00.000 --> 00:00:01.000\nhello\n"), 0o644)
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
	plan := pipeline_model.NewLocalHlsPipelinePlan(pipelineID, "1111")
	return storage, plan, storage.GetWorkspacePaths(plan)
}
