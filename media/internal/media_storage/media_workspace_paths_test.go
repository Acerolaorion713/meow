package media_storage

import (
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/config"
)

func TestNewMediaWorkspacePathsBuildsRuntimePaths(t *testing.T) {
	paths := NewMediaWorkspacePaths(config.StorageConfig{
		InputsPath:     filepath.Join(".runtime", "inputs"),
		WorkspacesPath: filepath.Join(".runtime", "workspaces"),
		ObjectsPath:    filepath.Join(".runtime", "objects"),
	}, "pipeline-1", "video_001", "v1")

	if paths.InputSourcePath != ".runtime/inputs/videos/video_001/source.mp4" {
		t.Fatalf("InputSourcePath = %q", paths.InputSourcePath)
	}
	if paths.WorkspaceSourcePath != ".runtime/workspaces/pipeline-1/source.mp4" {
		t.Fatalf("WorkspaceSourcePath = %q", paths.WorkspaceSourcePath)
	}
	if paths.WorkspacePlaylistPath != ".runtime/workspaces/pipeline-1/output/hls/master.m3u8" {
		t.Fatalf("WorkspacePlaylistPath = %q", paths.WorkspacePlaylistPath)
	}
	if paths.PublishPlaylistPath != ".runtime/objects/videos/video_001/media/v1/hls/master.m3u8" {
		t.Fatalf("PublishPlaylistPath = %q", paths.PublishPlaylistPath)
	}
	if paths.WorkspaceCoverPath != ".runtime/workspaces/pipeline-1/output/poster/cover.jpg" {
		t.Fatalf("WorkspaceCoverPath = %q", paths.WorkspaceCoverPath)
	}
	if paths.WorkspaceFramePattern != ".runtime/workspaces/pipeline-1/output/frames/frame_%06d.jpg" {
		t.Fatalf("WorkspaceFramePattern = %q", paths.WorkspaceFramePattern)
	}
	if paths.WorkspaceSubtitleVttPath != ".runtime/workspaces/pipeline-1/output/subtitles/zh.vtt" {
		t.Fatalf("WorkspaceSubtitleVttPath = %q", paths.WorkspaceSubtitleVttPath)
	}
}
