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
	}, "pipeline-1", "1111")

	if paths.InputSourcePath != ".runtime/inputs/videos/1111/raw/source.mp4" {
		t.Fatalf("InputSourcePath = %q", paths.InputSourcePath)
	}
	if paths.WorkspaceSourcePath != ".runtime/workspaces/pipeline-1/source.mp4" {
		t.Fatalf("WorkspaceSourcePath = %q", paths.WorkspaceSourcePath)
	}
	if paths.WorkspacePlaylistPath != ".runtime/workspaces/pipeline-1/output/hls/master.m3u8" {
		t.Fatalf("WorkspacePlaylistPath = %q", paths.WorkspacePlaylistPath)
	}
	if paths.PublishPlaylistPath != ".runtime/objects/videos/1111/hls/master.m3u8" {
		t.Fatalf("PublishPlaylistPath = %q", paths.PublishPlaylistPath)
	}
	if paths.WorkspaceCoverPath != ".runtime/workspaces/pipeline-1/output/poster/cover.jpg" {
		t.Fatalf("WorkspaceCoverPath = %q", paths.WorkspaceCoverPath)
	}
	if paths.WorkspaceFramePattern != ".runtime/workspaces/pipeline-1/output/frames/frame_%06d.jpg" {
		t.Fatalf("WorkspaceFramePattern = %q", paths.WorkspaceFramePattern)
	}
	if paths.WorkspaceSubtitleVttPath("zh") != ".runtime/workspaces/pipeline-1/output/subtitles/zh.vtt" {
		t.Fatalf("WorkspaceSubtitleVttPath = %q", paths.WorkspaceSubtitleVttPath("zh"))
	}
}
