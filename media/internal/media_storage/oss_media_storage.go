package media_storage

import (
	"context"
	"fmt"
	"os"
	"path/filepath"
	"strings"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/ffmpeg_executor"
	"github.com/Aromatic05/Meow/media/internal/oss_client"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

type OssMediaStorage struct {
	config       config.StorageConfig
	objectClient oss_client.OssObjectClient
}

func NewOssMediaStorage(storageConfig config.StorageConfig, objectClient oss_client.OssObjectClient) (*OssMediaStorage, error) {
	if objectClient == nil {
		return nil, fmt.Errorf("oss object client is required")
	}
	s := &OssMediaStorage{config: storageConfig, objectClient: objectClient}
	for _, path := range []string{s.config.WorkspacesPath, s.config.StatePath, s.config.SocketsPath} {
		if err := os.MkdirAll(path, 0o755); err != nil {
			return nil, err
		}
	}
	return s, nil
}

func (s *OssMediaStorage) GetWorkspacePaths(plan pipeline_model.PipelinePlan) MediaWorkspacePaths {
	return NewMediaWorkspacePaths(s.config, plan.PipelineID, plan.VideoID, plan.MediaVersion)
}

func (s *OssMediaStorage) PrepareWorkspace(ctx context.Context, plan pipeline_model.PipelinePlan) (MediaWorkspacePaths, error) {
	if err := ctx.Err(); err != nil {
		return MediaWorkspacePaths{}, err
	}
	if plan.SourceObject.Bucket == "" || plan.SourceObject.Key == "" {
		return MediaWorkspacePaths{}, fmt.Errorf("source_object.bucket and source_object.key are required")
	}
	paths := s.GetWorkspacePaths(plan)
	if err := os.MkdirAll(paths.WorkspaceHlsPath, 0o755); err != nil {
		return MediaWorkspacePaths{}, err
	}
	if err := os.MkdirAll(paths.WorkspacePosterPath, 0o755); err != nil {
		return MediaWorkspacePaths{}, err
	}
	if err := os.MkdirAll(paths.WorkspaceFramesPath, 0o755); err != nil {
		return MediaWorkspacePaths{}, err
	}
	if err := os.MkdirAll(paths.WorkspaceSubtitlesPath, 0o755); err != nil {
		return MediaWorkspacePaths{}, err
	}
	tmpPath := paths.WorkspaceSourcePath + ".tmp"
	_ = os.Remove(tmpPath)
	_ = os.Remove(paths.WorkspaceSourcePath)
	if err := s.objectClient.GetObject(ctx, plan.SourceObject.Bucket, plan.SourceObject.Key, tmpPath); err != nil {
		_ = os.Remove(tmpPath)
		return MediaWorkspacePaths{}, err
	}
	info, err := os.Stat(tmpPath)
	if err != nil {
		_ = os.Remove(tmpPath)
		return MediaWorkspacePaths{}, err
	}
	if info.Size() == 0 {
		_ = os.Remove(tmpPath)
		return MediaWorkspacePaths{}, fmt.Errorf("downloaded source is empty")
	}
	if err := os.Rename(tmpPath, paths.WorkspaceSourcePath); err != nil {
		_ = os.Remove(tmpPath)
		return MediaWorkspacePaths{}, err
	}
	return paths, nil
}

func (s *OssMediaStorage) ReadProbeInfo(ctx context.Context, plan pipeline_model.PipelinePlan) (ffmpeg_executor.ProbeInfo, error) {
	local := NewLocalMediaStorage(s.config)
	return local.ReadProbeInfo(ctx, plan)
}

func (s *OssMediaStorage) VerifyMediaOutputs(ctx context.Context, plan pipeline_model.PipelinePlan) error {
	local := NewLocalMediaStorage(s.config)
	return local.VerifyMediaOutputs(ctx, plan)
}

func (s *OssMediaStorage) PublishMediaVersion(ctx context.Context, plan pipeline_model.PipelinePlan) error {
	if err := ctx.Err(); err != nil {
		return err
	}
	if plan.OutputObject.Bucket == "" || plan.OutputObject.Prefix == "" {
		return fmt.Errorf("output_object.bucket and output_object.prefix are required")
	}
	paths := s.GetWorkspacePaths(plan)
	if _, err := os.Stat(paths.WorkspacePlaylistPath); err != nil {
		return err
	}
	normalizedPrefix := normalizePrefix(plan.OutputObject.Prefix)
	playlistKey := normalizedPrefix + "hls/master.m3u8"
	if err := s.objectClient.PutObject(ctx, plan.OutputObject.Bucket, playlistKey, paths.WorkspacePlaylistPath); err != nil {
		return err
	}
	entries, err := os.ReadDir(paths.WorkspaceHlsPath)
	if err != nil {
		return err
	}
	for _, entry := range entries {
		if err := ctx.Err(); err != nil {
			return err
		}
		if entry.IsDir() || !strings.HasSuffix(entry.Name(), ".ts") {
			continue
		}
		key := normalizedPrefix + "hls/" + entry.Name()
		if err := s.objectClient.PutObject(ctx, plan.OutputObject.Bucket, key, filepath.Join(paths.WorkspaceHlsPath, entry.Name())); err != nil {
			return err
		}
	}
	if err := s.objectClient.PutObject(ctx, plan.OutputObject.Bucket, normalizedPrefix+"poster/cover.jpg", paths.WorkspaceCoverPath); err != nil {
		return err
	}
	frameEntries, err := os.ReadDir(paths.WorkspaceFramesPath)
	if err != nil {
		return err
	}
	for _, entry := range frameEntries {
		if err := ctx.Err(); err != nil {
			return err
		}
		if entry.IsDir() || !strings.HasPrefix(entry.Name(), "frame_") || !strings.HasSuffix(entry.Name(), ".jpg") {
			continue
		}
		key := normalizedPrefix + "frames/" + entry.Name()
		if err := s.objectClient.PutObject(ctx, plan.OutputObject.Bucket, key, filepath.Join(paths.WorkspaceFramesPath, entry.Name())); err != nil {
			return err
		}
	}
	if _, err := os.Stat(paths.WorkspaceSubtitleVttPath); err == nil {
		if err := s.objectClient.PutObject(ctx, plan.OutputObject.Bucket, normalizedPrefix+"subtitles/zh.vtt", paths.WorkspaceSubtitleVttPath); err != nil {
			return err
		}
	} else if !os.IsNotExist(err) {
		return err
	}
	return nil
}

func normalizePrefix(prefix string) string {
	trimmed := strings.Trim(prefix, "/")
	if trimmed == "" {
		return ""
	}
	return trimmed + "/"
}
