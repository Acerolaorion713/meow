package media_storage

import (
	"context"
	"errors"
	"os"
	"path/filepath"
	"strings"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/oss_client"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

type fakeObjectClient struct {
	get func(ctx context.Context, bucket string, key string, targetPath string) error
	put func(ctx context.Context, bucket string, key string, sourcePath string) error
}

func (f *fakeObjectClient) GetObject(ctx context.Context, bucket string, key string, targetPath string) error {
	return f.get(ctx, bucket, key, targetPath)
}
func (f *fakeObjectClient) PutObject(ctx context.Context, bucket string, key string, sourcePath string) error {
	return f.put(ctx, bucket, key, sourcePath)
}
func (f *fakeObjectClient) HeadObject(ctx context.Context, bucket string, key string) error {
	return nil
}
func (f *fakeObjectClient) DeleteObject(ctx context.Context, bucket string, key string) error {
	return nil
}

func TestOssMediaStoragePrepareWorkspace(t *testing.T) {
	storage, plan, paths := newOssStoragePlan(t)
	if _, err := storage.PrepareWorkspace(context.Background(), plan); err != nil {
		t.Fatal(err)
	}
	info, err := os.Stat(paths.WorkspaceSourcePath)
	if err != nil {
		t.Fatal(err)
	}
	if info.Size() == 0 {
		t.Fatal("source file should be non-empty")
	}
	if _, err := os.Stat(paths.WorkspaceSubtitleSourcePath("zh", "srt")); err != nil {
		t.Fatalf("subtitle input should be materialized: %v", err)
	}
}

func TestOssMediaStoragePrepareWorkspaceErrors(t *testing.T) {
	storage, plan, _ := newOssStoragePlan(t)
	plan.SourceObject.Bucket = ""
	if _, err := storage.PrepareWorkspace(context.Background(), plan); err == nil {
		t.Fatal("expected source object validation error")
	}

	storage.objectClient = &fakeObjectClient{get: func(ctx context.Context, bucket string, key string, targetPath string) error {
		return errors.New("get failed")
	}}
	plan.SourceObject.Bucket = "private"
	if _, err := storage.PrepareWorkspace(context.Background(), plan); err == nil {
		t.Fatal("expected get object error")
	}
}

func TestOssMediaStoragePublishOutputs(t *testing.T) {
	uploaded := []string{}
	storage, plan, paths := newOssStoragePlan(t)
	storage.objectClient = &fakeObjectClient{
		get: func(ctx context.Context, bucket string, key string, targetPath string) error { return nil },
		put: func(ctx context.Context, bucket string, key string, sourcePath string) error {
			uploaded = append(uploaded, bucket+":"+key)
			return nil
		},
	}
	if err := os.MkdirAll(paths.WorkspaceHlsPath, 0o755); err != nil {
		t.Fatal(err)
	}
	_ = os.MkdirAll(paths.WorkspacePosterPath, 0o755)
	_ = os.MkdirAll(paths.WorkspaceFramesPath, 0o755)
	_ = os.MkdirAll(paths.WorkspaceSubtitlesPath, 0o755)
	_ = os.WriteFile(paths.WorkspacePlaylistPath, []byte("#EXTM3U"), 0o644)
	_ = os.WriteFile(filepath.Join(paths.WorkspaceHlsPath, "segment_000001.ts"), []byte("ts"), 0o644)
	_ = os.WriteFile(filepath.Join(paths.WorkspaceHlsPath, "note.txt"), []byte("ignore"), 0o644)
	_ = os.WriteFile(paths.WorkspaceCoverPath, []byte("jpg"), 0o644)
	_ = os.WriteFile(filepath.Join(paths.WorkspaceFramesPath, "frame_000001.jpg"), []byte("jpg"), 0o644)
	_ = os.WriteFile(paths.WorkspaceSubtitleVttPath("zh"), []byte("WEBVTT\n\n00:00:00.000 --> 00:00:01.000\nhi\n"), 0o644)
	if err := storage.PublishOutputs(context.Background(), plan); err != nil {
		t.Fatal(err)
	}
	if len(uploaded) != 5 {
		t.Fatalf("uploaded=%v", uploaded)
	}
	expected := map[string]bool{
		"public:videos/1111/hls/master.m3u8":         true,
		"public:videos/1111/hls/segment_000001.ts":   true,
		"public:videos/1111/poster/cover.jpg":        true,
		"public:videos/1111/frames/frame_000001.jpg": true,
		"public:videos/1111/subtitles/zh.vtt":        true,
	}
	for _, item := range uploaded {
		if !expected[item] {
			t.Fatalf("unexpected uploaded object: %s", item)
		}
		legacyVideoID := "video_" + "001"
		if strings.Contains(item, "/media/") || strings.Contains(item, "/.tmp/") || strings.Contains(item, legacyVideoID) {
			t.Fatalf("unexpected legacy path in uploaded object: %s", item)
		}
	}
}

func TestOssMediaStoragePublishValidationAndCancel(t *testing.T) {
	storage, plan, paths := newOssStoragePlan(t)
	plan.OutputObject.Prefix = ""
	if err := storage.PublishOutputs(context.Background(), plan); err == nil {
		t.Fatal("expected output object validation error")
	} else if !strings.Contains(err.Error(), "output_object.bucket and output_object.prefix are required") {
		t.Fatalf("unexpected error: %v", err)
	}
	plan.OutputObject.Prefix = "videos/1111/"
	_ = os.MkdirAll(paths.WorkspaceHlsPath, 0o755)
	_ = os.MkdirAll(paths.WorkspacePosterPath, 0o755)
	_ = os.MkdirAll(paths.WorkspaceFramesPath, 0o755)
	_ = os.WriteFile(paths.WorkspacePlaylistPath, []byte("#EXTM3U"), 0o644)
	_ = os.WriteFile(filepath.Join(paths.WorkspaceHlsPath, "segment_000001.ts"), []byte("ts"), 0o644)
	_ = os.WriteFile(paths.WorkspaceCoverPath, []byte("jpg"), 0o644)
	_ = os.WriteFile(filepath.Join(paths.WorkspaceFramesPath, "frame_000001.jpg"), []byte("jpg"), 0o644)
	storage.objectClient = &fakeObjectClient{put: func(ctx context.Context, bucket string, key string, sourcePath string) error {
		return errors.New("put failed")
	}}
	if err := storage.PublishOutputs(context.Background(), plan); err == nil {
		t.Fatal("expected put error")
	}

	plan.OutputObject.Prefix = "videos/2222/"
	if err := storage.PublishOutputs(context.Background(), plan); err == nil {
		t.Fatal("expected output_object.prefix mismatch")
	} else if !strings.Contains(err.Error(), "output_object.prefix mismatch") || !strings.Contains(err.Error(), "expected=videos/1111/") || !strings.Contains(err.Error(), "actual=videos/2222/") {
		t.Fatalf("unexpected prefix mismatch error: %v", err)
	}

	ctx, cancel := context.WithCancel(context.Background())
	cancel()
	if err := storage.PublishOutputs(ctx, plan); !errors.Is(err, context.Canceled) {
		t.Fatalf("expected context canceled, got %v", err)
	}
}

func TestOssMediaStorageReadProbeInfoAndVerifyOutputs(t *testing.T) {
	storage, plan, paths := newOssStoragePlan(t)
	_ = os.MkdirAll(paths.WorkspacePath, 0o755)
	_ = os.WriteFile(paths.ProbeOutputPath, []byte(`{"format":{"duration":"12.34"},"streams":[{"codec_type":"video","codec_name":"h264","width":1280,"height":720}]}`), 0o644)
	if _, err := storage.ReadProbeInfo(context.Background(), plan); err != nil {
		t.Fatal(err)
	}
	_ = os.MkdirAll(paths.WorkspaceHlsPath, 0o755)
	_ = os.MkdirAll(paths.WorkspacePosterPath, 0o755)
	_ = os.MkdirAll(paths.WorkspaceFramesPath, 0o755)
	_ = os.MkdirAll(paths.WorkspaceSubtitlesPath, 0o755)
	_ = os.WriteFile(paths.WorkspacePlaylistPath, []byte("#EXTM3U"), 0o644)
	_ = os.WriteFile(filepath.Join(paths.WorkspaceHlsPath, "segment_000001.ts"), []byte("ts"), 0o644)
	_ = os.WriteFile(paths.WorkspaceCoverPath, []byte("jpg"), 0o644)
	_ = os.WriteFile(filepath.Join(paths.WorkspaceFramesPath, "frame_000001.jpg"), []byte("jpg"), 0o644)
	_ = os.WriteFile(paths.WorkspaceSubtitleVttPath("zh"), []byte("WEBVTT\n\n00:00:00.000 --> 00:00:01.000\nhi\n"), 0o644)
	if err := storage.VerifyMediaOutputs(context.Background(), plan); err != nil {
		t.Fatal(err)
	}
}

func newOssStoragePlan(t *testing.T) (*OssMediaStorage, pipeline_model.PipelinePlan, MediaWorkspacePaths) {
	t.Helper()
	mediaHome := t.TempDir()
	storageConfig := config.StorageConfig{
		MediaHome:      mediaHome,
		InputsPath:     filepath.Join(mediaHome, "inputs"),
		WorkspacesPath: filepath.Join(mediaHome, "workspaces"),
		ObjectsPath:    filepath.Join(mediaHome, "objects"),
		StatePath:      filepath.Join(mediaHome, "state"),
		SocketsPath:    filepath.Join(mediaHome, "sockets"),
		Backend:        config.StorageBackendOss,
	}
	objectClient := &fakeObjectClient{
		get: func(ctx context.Context, bucket string, key string, targetPath string) error {
			if err := os.MkdirAll(filepath.Dir(targetPath), 0o755); err != nil {
				return err
			}
			return os.WriteFile(targetPath, []byte("video"), 0o644)
		},
		put: func(ctx context.Context, bucket string, key string, sourcePath string) error { return nil },
	}
	storage, err := NewOssMediaStorage(storageConfig, objectClient)
	if err != nil {
		t.Fatal(err)
	}
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-oss", "1111")
	plan.SourceObject = pipeline_model.ObjectRef{Bucket: "private", Key: "videos/1111/raw/source.mp4"}
	plan.OutputObject = pipeline_model.ObjectRef{Bucket: "public", Prefix: "videos/1111/"}
	plan.SubtitleInputs = []pipeline_model.SubtitleInput{
		{Language: "zh", Bucket: "private", Key: "videos/1111/raw/subtitles/zh.srt", Format: "srt"},
	}
	return storage, plan, storage.GetWorkspacePaths(plan)
}

var _ oss_client.OssObjectClient = (*fakeObjectClient)(nil)
