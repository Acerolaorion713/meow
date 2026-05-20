package stage_executor

import (
	"context"
	"errors"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"strings"

	"github.com/Aromatic05/Meow/media/internal/ffmpeg_executor"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

type LocalStageExecutor struct {
	stageStore StageStore
	reporter   StageProgressReporter
	paths      media_storage.MediaWorkspacePaths
	ffprobe    *ffmpeg_executor.FfprobeExecutor
	ffmpeg     *ffmpeg_executor.FfmpegExecutor
	limiter    *ffmpeg_executor.FfmpegProcessLimiter
	probeInfo  ffmpeg_executor.ProbeInfo
}

type LocalStageExecutorConfig struct {
	Paths   media_storage.MediaWorkspacePaths
	Ffprobe *ffmpeg_executor.FfprobeExecutor
	Ffmpeg  *ffmpeg_executor.FfmpegExecutor
	Limiter *ffmpeg_executor.FfmpegProcessLimiter
}

func NewLocalStageExecutor(stageStore StageStore, reporter StageProgressReporter, config LocalStageExecutorConfig) *LocalStageExecutor {
	return &LocalStageExecutor{
		stageStore: stageStore,
		reporter:   reporter,
		paths:      config.Paths,
		ffprobe:    config.Ffprobe,
		ffmpeg:     config.Ffmpeg,
		limiter:    config.Limiter,
	}
}

func (e *LocalStageExecutor) RunStage(ctx context.Context, stage pipeline_model.PipelineStage) error {
	if err := ctx.Err(); err != nil {
		return err
	}
	if err := e.markStageRunning(stage); err != nil {
		return err
	}

	var err error
	switch stage.Type {
	case pipeline_model.STAGE_TYPE_PROBE_SOURCE:
		err = e.probeSource(ctx, stage)
	case pipeline_model.STAGE_TYPE_PREPARE_WORKSPACE:
		err = PrepareWorkspace(e.paths)
	case pipeline_model.STAGE_TYPE_TRANSCODE_HLS_720P:
		err = e.transcodeHls720p(ctx, stage)
	case pipeline_model.STAGE_TYPE_VERIFY_MEDIA_OUTPUTS:
		err = VerifyMediaOutputs(e.paths)
	case pipeline_model.STAGE_TYPE_PUBLISH_MEDIA_VERSION:
		err = PublishMediaVersion(e.paths)
	default:
		err = fmt.Errorf("unsupported stage type %s", stage.Type)
	}
	if err != nil {
		if errors.Is(err, context.Canceled) {
			return err
		}
		return e.markStageFailed(stage, err)
	}

	return e.markStageSucceeded(stage)
}

func (e *LocalStageExecutor) markStageRunning(stage pipeline_model.PipelineStage) error {
	if err := e.stageStore.UpdateStageStatus(stage.StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		return err
	}
	if err := e.reporter.ReportStageStatus(stage.PipelineID, stage.StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		return err
	}
	return e.reporter.ReportStageProgress(stage.PipelineID, stage.StageID, 1, string(stage.Type)+" started")
}

func (e *LocalStageExecutor) markStageSucceeded(stage pipeline_model.PipelineStage) error {
	if err := e.stageStore.UpdateStageStatus(stage.StageID, pipeline_model.STAGE_STATUS_SUCCEEDED); err != nil {
		return err
	}
	if err := e.reporter.ReportStageProgress(stage.PipelineID, stage.StageID, 100, string(stage.Type)+" complete"); err != nil {
		return err
	}
	return e.reporter.ReportStageStatus(stage.PipelineID, stage.StageID, pipeline_model.STAGE_STATUS_SUCCEEDED)
}

func (e *LocalStageExecutor) markStageFailed(stage pipeline_model.PipelineStage, stageErr error) error {
	if statusStore, ok := e.stageStore.(interface {
		UpdateStageStatusWithError(stageID string, status pipeline_model.StageStatus, errorMessage string) error
	}); ok {
		if err := statusStore.UpdateStageStatusWithError(stage.StageID, pipeline_model.STAGE_STATUS_FAILED, stageErr.Error()); err != nil {
			return err
		}
	} else if err := e.stageStore.UpdateStageStatus(stage.StageID, pipeline_model.STAGE_STATUS_FAILED); err != nil {
		return err
	}
	if err := e.reporter.ReportStageStatus(stage.PipelineID, stage.StageID, pipeline_model.STAGE_STATUS_FAILED); err != nil {
		return err
	}
	if err := e.reporter.ReportStageMessage(stage.PipelineID, stage.StageID, stageErr.Error()); err != nil {
		return err
	}
	return stageErr
}

func (e *LocalStageExecutor) probeSource(ctx context.Context, stage pipeline_model.PipelineStage) error {
	if _, err := os.Stat(e.paths.InputSourcePath); err != nil {
		return err
	}
	if e.limiter != nil {
		if err := e.limiter.Acquire(ctx); err != nil {
			return err
		}
		defer e.limiter.Release()
	}
	info, err := e.ffprobe.Probe(ctx, e.paths.InputSourcePath, e.paths.ProbeOutputPath)
	if err != nil {
		return err
	}
	e.probeInfo = info
	return e.reporter.ReportStageMessage(stage.PipelineID, stage.StageID, fmt.Sprintf("source %dx%d %s", info.Width, info.Height, info.CodecName))
}

func (e *LocalStageExecutor) transcodeHls720p(ctx context.Context, stage pipeline_model.PipelineStage) error {
	if e.limiter != nil {
		if err := e.limiter.Acquire(ctx); err != nil {
			return err
		}
		defer e.limiter.Release()
	}
	return e.ffmpeg.TranscodeHls720p(
		ctx,
		ffmpeg_executor.TranscodeHlsRequest{
			InputPath:       e.paths.WorkspaceSourcePath,
			PlaylistPath:    e.paths.WorkspacePlaylistPath,
			SegmentPath:     e.paths.WorkspaceSegmentPath,
			DurationSeconds: e.probeInfo.Duration,
		},
		func(progress int) error {
			return e.reporter.ReportStageProgress(stage.PipelineID, stage.StageID, progress, fmt.Sprintf("%s progress %d", stage.Type, progress))
		},
	)
}

func PrepareWorkspace(paths media_storage.MediaWorkspacePaths) error {
	if err := os.MkdirAll(paths.WorkspaceHlsPath, 0o755); err != nil {
		return err
	}
	if err := os.Remove(paths.WorkspaceSourcePath); err != nil && !os.IsNotExist(err) {
		return err
	}
	sourcePath, err := filepath.Abs(paths.InputSourcePath)
	if err != nil {
		return err
	}
	return os.Symlink(sourcePath, paths.WorkspaceSourcePath)
}

func VerifyMediaOutputs(paths media_storage.MediaWorkspacePaths) error {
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
	for _, entry := range entries {
		if entry.IsDir() {
			continue
		}
		if strings.HasSuffix(entry.Name(), ".ts") {
			return nil
		}
	}

	return fmt.Errorf("no hls segments found in %s", paths.WorkspaceHlsPath)
}

func PublishMediaVersion(paths media_storage.MediaWorkspacePaths) error {
	if err := os.RemoveAll(paths.PublishHlsPath); err != nil {
		return err
	}
	if err := os.MkdirAll(paths.PublishHlsPath, 0o755); err != nil {
		return err
	}
	return copyDirectory(paths.WorkspaceHlsPath, paths.PublishHlsPath)
}

func copyDirectory(sourceDir string, targetDir string) error {
	entries, err := os.ReadDir(sourceDir)
	if err != nil {
		return err
	}
	for _, entry := range entries {
		sourcePath := filepath.Join(sourceDir, entry.Name())
		targetPath := filepath.Join(targetDir, entry.Name())
		if entry.IsDir() {
			if err := os.MkdirAll(targetPath, 0o755); err != nil {
				return err
			}
			if err := copyDirectory(sourcePath, targetPath); err != nil {
				return err
			}
			continue
		}
		if err := copyFile(sourcePath, targetPath); err != nil {
			return err
		}
	}
	return nil
}

func copyFile(sourcePath string, targetPath string) error {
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

	_, err = io.Copy(target, source)
	return err
}
