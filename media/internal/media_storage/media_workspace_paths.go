package media_storage

import (
	"path/filepath"

	"github.com/Aromatic05/Meow/media/internal/config"
)

type MediaWorkspacePaths struct {
	InputSourcePath          string
	WorkspacePath            string
	WorkspaceSourcePath      string
	ProbeOutputPath          string
	WorkspaceHlsPath         string
	WorkspacePlaylistPath    string
	WorkspaceSegmentPath     string
	WorkspacePosterPath      string
	WorkspaceCoverPath       string
	WorkspaceFramesPath      string
	WorkspaceFramePattern    string
	WorkspaceSubtitlesPath   string
	WorkspaceSubtitleVttPath string
	PublishHlsPath           string
	PublishPlaylistPath      string
	PublishPosterPath        string
	PublishCoverPath         string
	PublishFramesPath        string
	PublishSubtitlesPath     string
}

func NewMediaWorkspacePaths(storageConfig config.StorageConfig, pipelineID string, videoID string, mediaVersion string) MediaWorkspacePaths {
	inputSourcePath := filepath.Join(storageConfig.InputsPath, "videos", videoID, "source.mp4")
	workspacePath := filepath.Join(storageConfig.WorkspacesPath, pipelineID)
	workspaceHlsPath := filepath.Join(workspacePath, "output", "hls")
	workspacePosterPath := filepath.Join(workspacePath, "output", "poster")
	workspaceFramesPath := filepath.Join(workspacePath, "output", "frames")
	workspaceSubtitlesPath := filepath.Join(workspacePath, "output", "subtitles")
	publishHlsPath := filepath.Join(storageConfig.ObjectsPath, "videos", videoID, "media", mediaVersion, "hls")
	publishPosterPath := filepath.Join(storageConfig.ObjectsPath, "videos", videoID, "media", mediaVersion, "poster")
	publishFramesPath := filepath.Join(storageConfig.ObjectsPath, "videos", videoID, "media", mediaVersion, "frames")
	publishSubtitlesPath := filepath.Join(storageConfig.ObjectsPath, "videos", videoID, "media", mediaVersion, "subtitles")

	return MediaWorkspacePaths{
		InputSourcePath:          inputSourcePath,
		WorkspacePath:            workspacePath,
		WorkspaceSourcePath:      filepath.Join(workspacePath, "source.mp4"),
		ProbeOutputPath:          filepath.Join(workspacePath, "probe.json"),
		WorkspaceHlsPath:         workspaceHlsPath,
		WorkspacePlaylistPath:    filepath.Join(workspaceHlsPath, "master.m3u8"),
		WorkspaceSegmentPath:     filepath.Join(workspaceHlsPath, "segment_%03d.ts"),
		WorkspacePosterPath:      workspacePosterPath,
		WorkspaceCoverPath:       filepath.Join(workspacePosterPath, "cover.jpg"),
		WorkspaceFramesPath:      workspaceFramesPath,
		WorkspaceFramePattern:    filepath.Join(workspaceFramesPath, "frame_%06d.jpg"),
		WorkspaceSubtitlesPath:   workspaceSubtitlesPath,
		WorkspaceSubtitleVttPath: filepath.Join(workspaceSubtitlesPath, "zh.vtt"),
		PublishHlsPath:           publishHlsPath,
		PublishPlaylistPath:      filepath.Join(publishHlsPath, "master.m3u8"),
		PublishPosterPath:        publishPosterPath,
		PublishCoverPath:         filepath.Join(publishPosterPath, "cover.jpg"),
		PublishFramesPath:        publishFramesPath,
		PublishSubtitlesPath:     publishSubtitlesPath,
	}
}
