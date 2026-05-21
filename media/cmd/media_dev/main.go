package main

import (
	"context"
	"fmt"
	"os"
	"strings"
	"time"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/ffmpeg_executor"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_recovery"
	"github.com/Aromatic05/Meow/media/internal/pipeline_runner"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
	"github.com/Aromatic05/Meow/media/internal/stage_executor"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
	"github.com/Aromatic05/Meow/media/internal/subtitle_parser"
)

func main() {
	if len(os.Args) < 2 {
		exitWithUsage()
	}

	switch os.Args[1] {
	case "run_mock_pipeline":
		if err := runMockPipeline(); err != nil {
			fmt.Fprintf(os.Stderr, "%v\n", err)
			os.Exit(1)
		}
	case "list_pipeline_events":
		if len(os.Args) != 3 {
			exitWithUsage()
		}
		if err := listPipelineEvents(os.Args[2]); err != nil {
			fmt.Fprintf(os.Stderr, "%v\n", err)
			os.Exit(1)
		}
	case "run_local_hls_pipeline":
		if len(os.Args) != 3 {
			exitWithUsage()
		}
		if err := runLocalHlsPipeline(os.Args[2]); err != nil {
			fmt.Fprintf(os.Stderr, "%v\n", err)
			os.Exit(1)
		}
	case "recover_pipelines":
		if err := recoverPipelines(); err != nil {
			fmt.Fprintf(os.Stderr, "%v\n", err)
			os.Exit(1)
		}
	default:
		exitWithUsage()
	}
}

func runMockPipeline() error {
	mediaConfig := config.Load()
	if _, err := media_storage.Initialize(mediaConfig.Storage); err != nil {
		return err
	}

	store, err := pipeline_store.OpenPipelineStore(mediaConfig.Runner.StatePath)
	if err != nil {
		return err
	}
	defer store.Close()

	pipelineID := fmt.Sprintf("mock-%d", time.Now().UTC().UnixNano())
	plan := pipeline_model.NewMockPipelinePlan(pipelineID)
	reporter := progress_reporter.NewProgressReporter(store)
	scheduler := stage_scheduler.NewStageScheduler()
	executor := stage_executor.NewMockStageExecutor(store, reporter, stage_executor.MockStageExecutorConfig{
		StepDelay: 10 * time.Millisecond,
	})
	runner := pipeline_runner.NewPipelineRunner(store, scheduler, executor, reporter)

	pipeline, err := runner.RunPipeline(context.Background(), plan)
	if err != nil {
		return err
	}

	fmt.Printf("pipeline id: %s\n", pipeline.PipelineID)
	events, err := store.ListPipelineEvents(pipeline.PipelineID)
	if err != nil {
		return err
	}
	for _, event := range events {
		line := eventLine(event)
		if line != "" {
			fmt.Println(line)
		}
	}

	if pipeline.Status == pipeline_model.PIPELINE_STATUS_SUCCEEDED {
		fmt.Println("pipeline succeeded")
	} else {
		fmt.Println("pipeline failed")
	}

	return nil
}

func runLocalHlsPipeline(videoID string) error {
	mediaConfig := config.Load()
	if _, err := media_storage.Initialize(mediaConfig.Storage); err != nil {
		return err
	}

	store, err := pipeline_store.OpenPipelineStore(mediaConfig.Runner.StatePath)
	if err != nil {
		return err
	}
	defer store.Close()

	pipelineID := fmt.Sprintf("local-hls-%d", time.Now().UTC().UnixNano())
	plan := pipeline_model.NewLocalHlsPipelinePlan(pipelineID, videoID)
	paths := media_storage.NewMediaWorkspacePaths(mediaConfig.Storage, pipelineID, videoID)
	storage := media_storage.NewLocalMediaStorage(mediaConfig.Storage)
	reporter := progress_reporter.NewProgressReporter(store)
	scheduler := stage_scheduler.NewStageScheduler()
	executor := stage_executor.NewLocalStageExecutor(store, reporter, buildLocalHlsExecutorConfig(plan, paths, storage, nil))
	runner := pipeline_runner.NewPipelineRunner(store, scheduler, executor, reporter)

	pipeline, err := runner.RunPipeline(context.Background(), plan)
	if err != nil && pipeline.PipelineID == "" {
		return err
	}

	fmt.Printf("pipeline id: %s\n", pipeline.PipelineID)
	events, listErr := store.ListPipelineEvents(pipeline.PipelineID)
	if listErr != nil {
		return listErr
	}
	for _, event := range events {
		line := eventLine(event)
		if line != "" {
			fmt.Println(line)
		}
	}

	if pipeline.Status == pipeline_model.PIPELINE_STATUS_SUCCEEDED {
		fmt.Println("pipeline succeeded")
	} else {
		fmt.Println("pipeline failed")
	}
	if err != nil {
		return err
	}

	return nil
}

func buildLocalHlsExecutorConfig(
	plan pipeline_model.PipelinePlan,
	paths media_storage.MediaWorkspacePaths,
	storage media_storage.MediaStorage,
	limiter *ffmpeg_executor.FfmpegProcessLimiter,
) stage_executor.LocalStageExecutorConfig {
	return stage_executor.LocalStageExecutorConfig{
		Plan:           plan,
		Paths:          paths,
		Storage:        storage,
		Ffprobe:        ffmpeg_executor.NewFfprobeExecutor("ffprobe"),
		Ffmpeg:         ffmpeg_executor.NewFfmpegExecutor("ffmpeg"),
		SubtitleParser: subtitle_parser.NewSubtitleParser(),
		Limiter:        limiter,
	}
}

func recoverPipelines() error {
	mediaConfig := config.Load()
	if _, err := media_storage.Initialize(mediaConfig.Storage); err != nil {
		return err
	}

	store, err := pipeline_store.OpenPipelineStore(mediaConfig.Runner.StatePath)
	if err != nil {
		return err
	}
	defer store.Close()

	reporter := progress_reporter.NewProgressReporter(store)
	result, err := pipeline_recovery.RecoverInterrupted(store, reporter)
	if err != nil {
		return err
	}

	fmt.Printf("recovered pipelines: %d\n", result.PipelineCount)
	fmt.Printf("recovered stages: %d\n", result.StageCount)
	return nil
}

func listPipelineEvents(pipelineID string) error {
	mediaConfig := config.Load()
	if _, err := media_storage.Initialize(mediaConfig.Storage); err != nil {
		return err
	}

	store, err := pipeline_store.OpenPipelineStore(mediaConfig.Runner.StatePath)
	if err != nil {
		return err
	}
	defer store.Close()

	events, err := store.ListPipelineEvents(pipelineID)
	if err != nil {
		return err
	}

	for _, event := range events {
		stageID := event.StageID
		if stageID == "" {
			stageID = "-"
		}
		fmt.Printf("%s %s %s %s %d %s\n",
			event.CreatedAt.Format(time.RFC3339Nano),
			event.PipelineID,
			stageID,
			event.EventType,
			event.Progress,
			event.Message,
		)
	}

	return nil
}

func eventLine(event pipeline_model.PipelineEvent) string {
	switch event.EventType {
	case "pipeline_status":
		return pipelineStatusLine(event.Message)
	case "stage_status":
		stageName := stageNameFromID(event.StageID)
		return fmt.Sprintf("%s %s", stageName, stageStatusWord(event.Message))
	case "stage_progress":
		stageName := stageNameFromID(event.StageID)
		return fmt.Sprintf("%s progress %d", stageName, event.Progress)
	default:
		return ""
	}
}

func pipelineStatusLine(message string) string {
	switch pipeline_model.PipelineStatus(message) {
	case pipeline_model.PIPELINE_STATUS_CREATED:
		return "pipeline created"
	case pipeline_model.PIPELINE_STATUS_QUEUED:
		return "pipeline queued"
	case pipeline_model.PIPELINE_STATUS_RUNNING:
		return "pipeline running"
	case pipeline_model.PIPELINE_STATUS_SUCCEEDED:
		return ""
	case pipeline_model.PIPELINE_STATUS_FAILED:
		return ""
	default:
		return ""
	}
}

func stageStatusWord(message string) string {
	switch pipeline_model.StageStatus(message) {
	case pipeline_model.STAGE_STATUS_RUNNING:
		return "running"
	case pipeline_model.STAGE_STATUS_SUCCEEDED:
		return "succeeded"
	case pipeline_model.STAGE_STATUS_FAILED:
		return "failed"
	case pipeline_model.STAGE_STATUS_SKIPPED:
		return "skipped"
	default:
		return strings.ToLower(message)
	}
}

func stageNameFromID(stageID string) string {
	for _, stageType := range []pipeline_model.StageType{
		pipeline_model.STAGE_TYPE_PROBE_SOURCE,
		pipeline_model.STAGE_TYPE_TRANSCODE_HLS,
		pipeline_model.STAGE_TYPE_VERIFY_OUTPUTS,
		pipeline_model.STAGE_TYPE_PUBLISH_OUTPUTS,
		pipeline_model.STAGE_TYPE_PREPARE_WORKSPACE,
		pipeline_model.STAGE_TYPE_TRANSCODE_HLS_720P,
		pipeline_model.STAGE_TYPE_VERIFY_MEDIA_OUTPUTS,
		pipeline_model.STAGE_TYPE_PUBLISH_OUTPUTS,
	} {
		suffix := "-" + string(stageType)
		if strings.HasSuffix(stageID, suffix) {
			return string(stageType)
		}
	}
	return stageID
}

func exitWithUsage() {
	fmt.Fprintln(os.Stderr, "usage:")
	fmt.Fprintln(os.Stderr, "  go run ./cmd/media_dev run_mock_pipeline")
	fmt.Fprintln(os.Stderr, "  go run ./cmd/media_dev list_pipeline_events <pipeline_id>")
	fmt.Fprintln(os.Stderr, "  go run ./cmd/media_dev run_local_hls_pipeline <video_id>")
	fmt.Fprintln(os.Stderr, "  go run ./cmd/media_dev recover_pipelines")
	os.Exit(2)
}
