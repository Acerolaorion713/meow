package media_storage

import (
	"path/filepath"

	"github.com/Aromatic05/Meow/media/internal/config"
)

type MediaWorkspacePaths struct {
	InputSourcePath                 string
	WorkspacePath                   string
	WorkspaceSourcePath             string
	WorkspaceRawSubtitlesPath       string
	ProbeOutputPath                 string
	WorkspaceHlsPath                string
	WorkspacePlaylistPath           string
	WorkspaceSegmentPath            string
	WorkspacePosterPath             string
	WorkspaceCoverPath              string
	WorkspaceFramesPath             string
	WorkspaceFramePattern           string
	WorkspaceSubtitlesPath          string
	DefaultWorkspaceSubtitleVttPath string
	PublishHlsPath                  string
	PublishPlaylistPath             string
	PublishPosterPath               string
	PublishCoverPath                string
	PublishFramesPath               string
	PublishSubtitlesPath            string
}

func NewMediaWorkspacePaths(storageConfig config.StorageConfig, pipelineID string, videoID string) MediaWorkspacePaths {
	inputSourcePath := filepath.Join(storageConfig.InputsPath, "videos", videoID, "raw", "source.mp4")
	workspacePath := filepath.Join(storageConfig.WorkspacesPath, pipelineID)
	workspaceRawSubtitlesPath := filepath.Join(workspacePath, "subtitles_raw")
	workspaceHlsPath := filepath.Join(workspacePath, "output", "hls")
	workspacePosterPath := filepath.Join(workspacePath, "output", "poster")
	workspaceFramesPath := filepath.Join(workspacePath, "output", "frames")
	workspaceSubtitlesPath := filepath.Join(workspacePath, "output", "subtitles")
	publishHlsPath := filepath.Join(storageConfig.ObjectsPath, "videos", videoID, "hls")
	publishPosterPath := filepath.Join(storageConfig.ObjectsPath, "videos", videoID, "poster")
	publishFramesPath := filepath.Join(storageConfig.ObjectsPath, "videos", videoID, "frames")
	publishSubtitlesPath := filepath.Join(storageConfig.ObjectsPath, "videos", videoID, "subtitles")

	return MediaWorkspacePaths{
		InputSourcePath:                 inputSourcePath,
		WorkspacePath:                   workspacePath,
		WorkspaceSourcePath:             filepath.Join(workspacePath, "source.mp4"),
		WorkspaceRawSubtitlesPath:       workspaceRawSubtitlesPath,
		ProbeOutputPath:                 filepath.Join(workspacePath, "probe.json"),
		WorkspaceHlsPath:                workspaceHlsPath,
		WorkspacePlaylistPath:           filepath.Join(workspaceHlsPath, "master.m3u8"),
		WorkspaceSegmentPath:            filepath.Join(workspaceHlsPath, "segment_%06d.ts"),
		WorkspacePosterPath:             workspacePosterPath,
		WorkspaceCoverPath:              filepath.Join(workspacePosterPath, "cover.jpg"),
		WorkspaceFramesPath:             workspaceFramesPath,
		WorkspaceFramePattern:           filepath.Join(workspaceFramesPath, "frame_%06d.jpg"),
		WorkspaceSubtitlesPath:          workspaceSubtitlesPath,
		DefaultWorkspaceSubtitleVttPath: filepath.Join(workspaceSubtitlesPath, "zh.vtt"),
		PublishHlsPath:                  publishHlsPath,
		PublishPlaylistPath:             filepath.Join(publishHlsPath, "master.m3u8"),
		PublishPosterPath:               publishPosterPath,
		PublishCoverPath:                filepath.Join(publishPosterPath, "cover.jpg"),
		PublishFramesPath:               publishFramesPath,
		PublishSubtitlesPath:            publishSubtitlesPath,
	}
}

func (p MediaWorkspacePaths) WorkspaceSubtitleSourcePath(language string, format string) string {
	return filepath.Join(p.WorkspaceRawSubtitlesPath, language+"."+format)
}

func (p MediaWorkspacePaths) WorkspaceSubtitleVttPath(language string) string {
	return filepath.Join(p.WorkspaceSubtitlesPath, language+".vtt")
}
