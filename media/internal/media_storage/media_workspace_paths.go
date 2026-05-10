package media_storage

import (
	"path/filepath"

	"github.com/Aromatic05/Meow/media/internal/config"
)

type MediaWorkspacePaths struct {
	InputSourcePath       string
	WorkspacePath         string
	WorkspaceSourcePath   string
	ProbeOutputPath       string
	WorkspaceHlsPath      string
	WorkspacePlaylistPath string
	WorkspaceSegmentPath  string
	PublishHlsPath        string
	PublishPlaylistPath   string
}

func NewMediaWorkspacePaths(storageConfig config.StorageConfig, pipelineID string, videoID string, mediaVersion string) MediaWorkspacePaths {
	inputSourcePath := filepath.Join(storageConfig.InputsPath, "videos", videoID, "source.mp4")
	workspacePath := filepath.Join(storageConfig.WorkspacesPath, pipelineID)
	workspaceHlsPath := filepath.Join(workspacePath, "output", "hls")
	publishHlsPath := filepath.Join(storageConfig.ObjectsPath, "videos", videoID, "media", mediaVersion, "hls")

	return MediaWorkspacePaths{
		InputSourcePath:       inputSourcePath,
		WorkspacePath:         workspacePath,
		WorkspaceSourcePath:   filepath.Join(workspacePath, "source.mp4"),
		ProbeOutputPath:       filepath.Join(workspacePath, "probe.json"),
		WorkspaceHlsPath:      workspaceHlsPath,
		WorkspacePlaylistPath: filepath.Join(workspaceHlsPath, "master.m3u8"),
		WorkspaceSegmentPath:  filepath.Join(workspaceHlsPath, "segment_%03d.ts"),
		PublishHlsPath:        publishHlsPath,
		PublishPlaylistPath:   filepath.Join(publishHlsPath, "master.m3u8"),
	}
}
