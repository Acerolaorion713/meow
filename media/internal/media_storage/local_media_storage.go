package media_storage

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"strings"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/ffmpeg_executor"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

type LocalMediaStorage struct {
	config config.StorageConfig
}

func newLocalMediaStorage(config config.StorageConfig) *LocalMediaStorage {
	return &LocalMediaStorage{config: config}
}

func NewLocalMediaStorage(config config.StorageConfig) *LocalMediaStorage {
	return newLocalMediaStorage(config)
}

func Initialize(config config.StorageConfig) (*LocalMediaStorage, error) {
	storage := newLocalMediaStorage(config)
	if err := storage.createRuntimeDirs(); err != nil {
		return nil, err
	}
	return storage, nil
}

func (s *LocalMediaStorage) createRuntimeDirs() error {
	for _, path := range []string{
		s.config.InputsPath,
		s.config.WorkspacesPath,
		s.config.ObjectsPath,
		s.config.StatePath,
		s.config.SocketsPath,
	} {
		if err := os.MkdirAll(path, 0o755); err != nil {
			return err
		}
	}
	return nil
}

func (s *LocalMediaStorage) GetWorkspacePaths(plan pipeline_model.PipelinePlan) MediaWorkspacePaths {
	return NewMediaWorkspacePaths(s.config, plan.PipelineID, plan.VideoID)
}

func (s *LocalMediaStorage) PrepareWorkspace(ctx context.Context, plan pipeline_model.PipelinePlan) (MediaWorkspacePaths, error) {
	if err := ctx.Err(); err != nil {
		return MediaWorkspacePaths{}, err
	}
	paths := s.GetWorkspacePaths(plan)
	if _, err := os.Stat(paths.InputSourcePath); err != nil {
		return MediaWorkspacePaths{}, err
	}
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
	if err := os.Remove(paths.WorkspaceSourcePath); err != nil && !os.IsNotExist(err) {
		return MediaWorkspacePaths{}, err
	}
	sourcePath, err := filepath.Abs(paths.InputSourcePath)
	if err != nil {
		return MediaWorkspacePaths{}, err
	}
	if err := ctx.Err(); err != nil {
		return MediaWorkspacePaths{}, err
	}
	if err := os.Symlink(sourcePath, paths.WorkspaceSourcePath); err != nil {
		return MediaWorkspacePaths{}, err
	}
	for _, subtitle := range plan.SubtitleInputs {
		if subtitle.Language == "" || subtitle.Key == "" || subtitle.Format == "" {
			return MediaWorkspacePaths{}, fmt.Errorf("subtitle input requires language,key,format")
		}
		sourceSubtitlePath := filepath.Join(s.config.InputsPath, subtitle.Key)
		if _, err := os.Stat(sourceSubtitlePath); err != nil {
			return MediaWorkspacePaths{}, err
		}
		targetPath := paths.WorkspaceSubtitleSourcePath(subtitle.Language, subtitle.Format)
		if err := os.Remove(targetPath); err != nil && !os.IsNotExist(err) {
			return MediaWorkspacePaths{}, err
		}
		if err := os.Symlink(sourceSubtitlePath, targetPath); err != nil {
			return MediaWorkspacePaths{}, err
		}
	}
	return paths, nil
}

func (s *LocalMediaStorage) ReadProbeInfo(ctx context.Context, plan pipeline_model.PipelinePlan) (ffmpeg_executor.ProbeInfo, error) {
	if err := ctx.Err(); err != nil {
		return ffmpeg_executor.ProbeInfo{}, err
	}
	paths := s.GetWorkspacePaths(plan)
	payload, err := os.ReadFile(paths.ProbeOutputPath)
	if err != nil {
		if os.IsNotExist(err) {
			return ffmpeg_executor.ProbeInfo{}, fmt.Errorf("probe output not found: %s", paths.ProbeOutputPath)
		}
		return ffmpeg_executor.ProbeInfo{}, err
	}
	info, err := parseProbeInfo(payload)
	if err != nil {
		return ffmpeg_executor.ProbeInfo{}, err
	}
	return info, nil
}

func (s *LocalMediaStorage) VerifyMediaOutputs(ctx context.Context, plan pipeline_model.PipelinePlan) error {
	if err := ctx.Err(); err != nil {
		return err
	}
	paths := s.GetWorkspacePaths(plan)
	info, err := os.Stat(paths.WorkspacePlaylistPath)
	if err != nil {
		return err
	}
	if info.Size() == 0 {
		return fmt.Errorf("playlist is empty: %s", paths.WorkspacePlaylistPath)
	}
	entries, err := os.ReadDir(paths.WorkspaceHlsPath)
	if err != nil {
		return err
	}
	hasSegment := false
	for _, entry := range entries {
		if err := ctx.Err(); err != nil {
			return err
		}
		if entry.IsDir() {
			continue
		}
		if strings.HasSuffix(entry.Name(), ".ts") {
			hasSegment = true
			break
		}
	}
	if !hasSegment {
		return fmt.Errorf("no hls segments found in %s", paths.WorkspaceHlsPath)
	}
	coverInfo, err := os.Stat(paths.WorkspaceCoverPath)
	if err != nil {
		return err
	}
	if coverInfo.Size() == 0 {
		return fmt.Errorf("cover is empty: %s", paths.WorkspaceCoverPath)
	}
	frameEntries, err := os.ReadDir(paths.WorkspaceFramesPath)
	if err != nil {
		return err
	}
	hasFrame := false
	for _, entry := range frameEntries {
		if entry.IsDir() {
			continue
		}
		if strings.HasPrefix(entry.Name(), "frame_") && strings.HasSuffix(entry.Name(), ".jpg") {
			hasFrame = true
			break
		}
	}
	if !hasFrame {
		return fmt.Errorf("no frame jpg outputs found in %s", paths.WorkspaceFramesPath)
	}
	for _, subtitle := range plan.SubtitleInputs {
		vttPath := paths.WorkspaceSubtitleVttPath(subtitle.Language)
		subtitlePayload, err := os.ReadFile(vttPath)
		if err != nil {
			return err
		}
		if len(strings.TrimSpace(string(subtitlePayload))) == 0 {
			return fmt.Errorf("subtitle is empty: %s", vttPath)
		}
		if !strings.HasPrefix(string(subtitlePayload), "WEBVTT") {
			return fmt.Errorf("subtitle must start with WEBVTT: %s", vttPath)
		}
	}
	return nil
}

func (s *LocalMediaStorage) PublishOutputs(ctx context.Context, plan pipeline_model.PipelinePlan) error {
	if err := ctx.Err(); err != nil {
		return err
	}
	paths := s.GetWorkspacePaths(plan)
	if err := os.MkdirAll(paths.PublishHlsPath, 0o755); err != nil {
		return err
	}
	if err := os.MkdirAll(paths.PublishPosterPath, 0o755); err != nil {
		return err
	}
	if err := os.MkdirAll(paths.PublishFramesPath, 0o755); err != nil {
		return err
	}
	if err := os.MkdirAll(paths.PublishSubtitlesPath, 0o755); err != nil {
		return err
	}
	if err := copyDirectory(ctx, paths.WorkspaceHlsPath, paths.PublishHlsPath); err != nil {
		return err
	}
	if err := copyFile(ctx, paths.WorkspaceCoverPath, paths.PublishCoverPath); err != nil {
		return err
	}
	frameEntries, err := os.ReadDir(paths.WorkspaceFramesPath)
	if err != nil {
		return err
	}
	for _, entry := range frameEntries {
		if entry.IsDir() || !strings.HasPrefix(entry.Name(), "frame_") || !strings.HasSuffix(entry.Name(), ".jpg") {
			continue
		}
		if err := copyFile(ctx, filepath.Join(paths.WorkspaceFramesPath, entry.Name()), filepath.Join(paths.PublishFramesPath, entry.Name())); err != nil {
			return err
		}
	}
	for _, subtitle := range plan.SubtitleInputs {
		source := paths.WorkspaceSubtitleVttPath(subtitle.Language)
		target := filepath.Join(paths.PublishSubtitlesPath, subtitle.Language+".vtt")
		if _, err := os.Stat(source); err == nil {
			if err := copyFile(ctx, source, target); err != nil {
				return err
			}
		} else if !os.IsNotExist(err) {
			return err
		}
	}
	return nil
}

func copyDirectory(ctx context.Context, sourceDir string, targetDir string) error {
	if err := ctx.Err(); err != nil {
		return err
	}
	entries, err := os.ReadDir(sourceDir)
	if err != nil {
		return err
	}
	for _, entry := range entries {
		if err := ctx.Err(); err != nil {
			return err
		}
		sourcePath := filepath.Join(sourceDir, entry.Name())
		targetPath := filepath.Join(targetDir, entry.Name())
		if entry.IsDir() {
			if err := os.MkdirAll(targetPath, 0o755); err != nil {
				return err
			}
			if err := copyDirectory(ctx, sourcePath, targetPath); err != nil {
				return err
			}
			continue
		}
		if err := copyFile(ctx, sourcePath, targetPath); err != nil {
			return err
		}
	}
	return nil
}

func copyFile(ctx context.Context, sourcePath string, targetPath string) error {
	if err := ctx.Err(); err != nil {
		return err
	}
	source, err := os.Open(sourcePath)
	if err != nil {
		return err
	}
	defer source.Close()
	target, err := os.Create(targetPath)
	if err != nil {
		return err
	}
	defer target.Close()
	if _, err := io.Copy(target, source); err != nil {
		return err
	}
	return ctx.Err()
}

func parseProbeInfo(data []byte) (ffmpeg_executor.ProbeInfo, error) {
	var payload struct {
		Format struct {
			Duration string `json:"duration"`
		} `json:"format"`
		Streams []struct {
			CodecType string `json:"codec_type"`
			CodecName string `json:"codec_name"`
			Width     int    `json:"width"`
			Height    int    `json:"height"`
		} `json:"streams"`
	}
	if err := json.Unmarshal(data, &payload); err != nil {
		return ffmpeg_executor.ProbeInfo{}, err
	}
	var info ffmpeg_executor.ProbeInfo
	if payload.Format.Duration != "" {
		if _, err := fmt.Sscanf(payload.Format.Duration, "%f", &info.Duration); err != nil {
			return ffmpeg_executor.ProbeInfo{}, err
		}
	}
	for _, stream := range payload.Streams {
		if stream.CodecType == "video" {
			info.Width = stream.Width
			info.Height = stream.Height
			info.CodecName = stream.CodecName
			break
		}
	}
	if info.Width == 0 && info.Height == 0 && info.CodecName == "" && info.Duration == 0 {
		return ffmpeg_executor.ProbeInfo{}, errors.New("probe output missing media info")
	}
	return info, nil
}
