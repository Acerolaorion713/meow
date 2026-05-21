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
	keyBuilder   MediaObjectKeyBuilder
}

func NewOssMediaStorage(storageConfig config.StorageConfig, objectClient oss_client.OssObjectClient) (*OssMediaStorage, error) {
	if objectClient == nil {
		return nil, fmt.Errorf("oss object client is required")
	}
	s := &OssMediaStorage{config: storageConfig, objectClient: objectClient, keyBuilder: NewMediaObjectKeyBuilder()}
	for _, path := range []string{s.config.WorkspacesPath, s.config.StatePath, s.config.SocketsPath} {
		if err := os.MkdirAll(path, 0o755); err != nil {
			return nil, err
		}
	}
	return s, nil
}

func (s *OssMediaStorage) GetWorkspacePaths(plan pipeline_model.PipelinePlan) MediaWorkspacePaths {
	return NewMediaWorkspacePaths(s.config, plan.PipelineID, plan.VideoID)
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
	if err := os.MkdirAll(paths.WorkspaceRawSubtitlesPath, 0o755); err != nil {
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
	for _, subtitle := range plan.SubtitleInputs {
		if subtitle.Language == "" || subtitle.Bucket == "" || subtitle.Key == "" || subtitle.Format == "" {
			return MediaWorkspacePaths{}, fmt.Errorf("subtitle input requires language,bucket,key,format")
		}
		rawSubtitlePath := paths.WorkspaceSubtitleSourcePath(subtitle.Language, subtitle.Format)
		subtitleTmpPath := rawSubtitlePath + ".tmp"
		_ = os.Remove(subtitleTmpPath)
		_ = os.Remove(rawSubtitlePath)
		if err := s.objectClient.GetObject(ctx, subtitle.Bucket, subtitle.Key, subtitleTmpPath); err != nil {
			_ = os.Remove(subtitleTmpPath)
			return MediaWorkspacePaths{}, err
		}
		if err := os.Rename(subtitleTmpPath, rawSubtitlePath); err != nil {
			_ = os.Remove(subtitleTmpPath)
			return MediaWorkspacePaths{}, err
		}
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

func (s *OssMediaStorage) PublishOutputs(ctx context.Context, plan pipeline_model.PipelinePlan) error {
	if err := ctx.Err(); err != nil {
		return err
	}
	if plan.OutputObject.Bucket == "" || plan.OutputObject.Prefix == "" {
		return fmt.Errorf("output_object.bucket and output_object.prefix are required")
	}
	expectedPrefix := normalizeObjectPrefix(s.keyBuilder.buildOutputPrefix(plan.VideoID))
	actualPrefix := normalizeObjectPrefix(plan.OutputObject.Prefix)
	if actualPrefix == "" || actualPrefix != expectedPrefix {
		return fmt.Errorf("output_object.prefix mismatch: expected=%s actual=%s", expectedPrefix, actualPrefix)
	}
	paths := s.GetWorkspacePaths(plan)
	if _, err := os.Stat(paths.WorkspacePlaylistPath); err != nil {
		return err
	}
	playlistKey := s.keyBuilder.buildHlsPlaylistKey(plan.VideoID)
	if err := s.objectClient.PutObject(ctx, plan.OutputObject.Bucket, playlistKey, paths.WorkspacePlaylistPath); err != nil {
		return fmt.Errorf("stage=publish_outputs key=%s: %w", playlistKey, err)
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
		key := s.keyBuilder.buildHlsSegmentKey(plan.VideoID, entry.Name())
		if err := s.objectClient.PutObject(ctx, plan.OutputObject.Bucket, key, filepath.Join(paths.WorkspaceHlsPath, entry.Name())); err != nil {
			return fmt.Errorf("stage=publish_outputs key=%s: %w", key, err)
		}
	}
	posterKey := s.keyBuilder.buildPosterKey(plan.VideoID)
	if err := s.objectClient.PutObject(ctx, plan.OutputObject.Bucket, posterKey, paths.WorkspaceCoverPath); err != nil {
		return fmt.Errorf("stage=publish_outputs key=%s: %w", posterKey, err)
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
		key := s.keyBuilder.buildFrameKeyFromName(plan.VideoID, entry.Name())
		if err := s.objectClient.PutObject(ctx, plan.OutputObject.Bucket, key, filepath.Join(paths.WorkspaceFramesPath, entry.Name())); err != nil {
			return fmt.Errorf("stage=publish_outputs key=%s: %w", key, err)
		}
	}
	for _, subtitle := range plan.SubtitleInputs {
		vttPath := paths.WorkspaceSubtitleVttPath(subtitle.Language)
		if _, err := os.Stat(vttPath); err == nil {
			key := s.keyBuilder.buildSubtitleKey(plan.VideoID, subtitle.Language)
			if err := s.objectClient.PutObject(ctx, plan.OutputObject.Bucket, key, vttPath); err != nil {
				return fmt.Errorf("stage=publish_outputs key=%s: %w", key, err)
			}
		} else if !os.IsNotExist(err) {
			return err
		}
	}
	return nil
}

func normalizeObjectPrefix(prefix string) string {
	trimmed := strings.TrimSpace(prefix)
	if trimmed == "" {
		return ""
	}
	parts := strings.Split(trimmed, "/")
	normalized := make([]string, 0, len(parts))
	for _, part := range parts {
		if part == "" {
			continue
		}
		normalized = append(normalized, part)
	}
	if len(normalized) == 0 {
		return ""
	}
	return strings.Join(normalized, "/") + "/"
}
