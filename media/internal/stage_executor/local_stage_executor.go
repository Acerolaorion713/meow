package stage_executor

import (
	"context"
	"errors"
	"fmt"
	"math"

	"github.com/Aromatic05/Meow/media/internal/ffmpeg_executor"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/subtitle_parser"
)

type localFfprobe interface {
	Probe(ctx context.Context, inputPath string, outputPath string) (ffmpeg_executor.ProbeInfo, error)
}

type localFfmpeg interface {
	TranscodeHls720p(ctx context.Context, request ffmpeg_executor.TranscodeHlsRequest, onProgress func(int) error) error
	ExtractDefaultCover(ctx context.Context, inputPath string, coverPath string, durationSeconds float64) error
	ExtractTimelineFrames(ctx context.Context, inputPath string, framePatternPath string, durationSeconds float64, frameCount int) error
}

type LocalStageExecutor struct {
	stageStore     StageStore
	reporter       StageProgressReporter
	plan           pipeline_model.PipelinePlan
	paths          media_storage.MediaWorkspacePaths
	storage        media_storage.MediaStorage
	ffprobe        localFfprobe
	ffmpeg         localFfmpeg
	subtitleParser *subtitle_parser.SubtitleParser
	limiter        *ffmpeg_executor.FfmpegProcessLimiter
}

type LocalStageExecutorConfig struct {
	Plan           pipeline_model.PipelinePlan
	Paths          media_storage.MediaWorkspacePaths
	Storage        media_storage.MediaStorage
	Ffprobe        localFfprobe
	Ffmpeg         localFfmpeg
	SubtitleParser *subtitle_parser.SubtitleParser
	Limiter        *ffmpeg_executor.FfmpegProcessLimiter
}

func NewLocalStageExecutor(stageStore StageStore, reporter StageProgressReporter, config LocalStageExecutorConfig) *LocalStageExecutor {
	return &LocalStageExecutor{
		stageStore:     stageStore,
		reporter:       reporter,
		plan:           config.Plan,
		paths:          config.Paths,
		storage:        config.Storage,
		ffprobe:        config.Ffprobe,
		ffmpeg:         config.Ffmpeg,
		subtitleParser: config.SubtitleParser,
		limiter:        config.Limiter,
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
		if e.storage == nil {
			err = fmt.Errorf("media storage is required")
			break
		}
		_, err = e.storage.PrepareWorkspace(ctx, e.plan)
	case pipeline_model.STAGE_TYPE_TRANSCODE_HLS_720P:
		err = e.transcodeHls720p(ctx, stage)
	case pipeline_model.STAGE_TYPE_VERIFY_MEDIA_OUTPUTS:
		if e.storage == nil {
			err = fmt.Errorf("media storage is required")
			break
		}
		err = e.storage.VerifyMediaOutputs(ctx, e.plan)
	case pipeline_model.STAGE_TYPE_PUBLISH_OUTPUTS:
		if e.storage == nil {
			err = fmt.Errorf("media storage is required")
			break
		}
		err = e.storage.PublishOutputs(ctx, e.plan)
	case pipeline_model.STAGE_TYPE_EXTRACT_DEFAULT_COVER:
		err = e.extractDefaultCover(ctx)
	case pipeline_model.STAGE_TYPE_EXTRACT_TIMELINE_FRAMES:
		err = e.extractTimelineFrames(ctx)
	case pipeline_model.STAGE_TYPE_PARSE_SUBTITLE:
		err = e.parseSubtitle(stage)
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

func (e *LocalStageExecutor) extractDefaultCover(ctx context.Context) error {
	if e.storage == nil {
		return fmt.Errorf("media storage is required")
	}
	if e.ffmpeg == nil {
		return fmt.Errorf("ffmpeg executor is required")
	}
	probeInfo, err := e.storage.ReadProbeInfo(ctx, e.plan)
	if err != nil {
		return err
	}
	if e.limiter != nil {
		if err := e.limiter.Acquire(ctx); err != nil {
			return err
		}
		defer e.limiter.Release()
	}
	return e.ffmpeg.ExtractDefaultCover(ctx, e.paths.WorkspaceSourcePath, e.paths.WorkspaceCoverPath, probeInfo.Duration)
}

func (e *LocalStageExecutor) extractTimelineFrames(ctx context.Context) error {
	if e.storage == nil {
		return fmt.Errorf("media storage is required")
	}
	if e.ffmpeg == nil {
		return fmt.Errorf("ffmpeg executor is required")
	}
	probeInfo, err := e.storage.ReadProbeInfo(ctx, e.plan)
	if err != nil {
		return err
	}
	if e.limiter != nil {
		if err := e.limiter.Acquire(ctx); err != nil {
			return err
		}
		defer e.limiter.Release()
	}
	return e.ffmpeg.ExtractTimelineFrames(ctx, e.paths.WorkspaceSourcePath, e.paths.WorkspaceFramePattern, probeInfo.Duration, 5)
}

func (e *LocalStageExecutor) parseSubtitle(stage pipeline_model.PipelineStage) error {
	if e.subtitleParser == nil {
		return fmt.Errorf("subtitle parser is required")
	}
	language := stage.Config["subtitle_language"]
	if language == "" {
		return fmt.Errorf("parse_subtitle requires subtitle_language")
	}
	for _, subtitle := range e.plan.SubtitleInputs {
		if subtitle.Language != language {
			continue
		}
		sourcePath := e.paths.WorkspaceSubtitleSourcePath(language, subtitle.Format)
		targetPath := e.paths.WorkspaceSubtitleVttPath(language)
		return e.subtitleParser.ParseToWebVTT(sourcePath, targetPath)
	}
	return fmt.Errorf("parse_subtitle language=%s not found in subtitle_inputs", language)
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
	if e.ffprobe == nil {
		return fmt.Errorf("ffprobe executor is required")
	}
	if e.limiter != nil {
		if err := e.limiter.Acquire(ctx); err != nil {
			return err
		}
		defer e.limiter.Release()
	}
	info, err := e.ffprobe.Probe(ctx, e.paths.WorkspaceSourcePath, e.paths.ProbeOutputPath)
	if err != nil {
		return err
	}
	if int64(math.Round(info.Duration*1000)) <= 0 {
		return fmt.Errorf("ffprobe duration missing or invalid")
	}
	return e.reporter.ReportStageMessage(stage.PipelineID, stage.StageID, fmt.Sprintf("source %dx%d %s", info.Width, info.Height, info.CodecName))
}

func (e *LocalStageExecutor) transcodeHls720p(ctx context.Context, stage pipeline_model.PipelineStage) error {
	if e.storage == nil {
		return fmt.Errorf("media storage is required")
	}
	if e.ffmpeg == nil {
		return fmt.Errorf("ffmpeg executor is required")
	}
	probeInfo, err := e.storage.ReadProbeInfo(ctx, e.plan)
	if err != nil {
		return err
	}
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
			DurationSeconds: probeInfo.Duration,
		},
		func(progress int) error {
			return e.reporter.ReportStageProgress(stage.PipelineID, stage.StageID, progress, fmt.Sprintf("%s progress %d", stage.Type, progress))
		},
	)
}
