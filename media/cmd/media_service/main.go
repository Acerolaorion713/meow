package main

import (
	"errors"
	"fmt"
	"io"
	"net"
	"os"
	"path/filepath"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/ffmpeg_executor"
	"github.com/Aromatic05/Meow/media/internal/frame_rpc"
	"github.com/Aromatic05/Meow/media/internal/media_proto"
	"github.com/Aromatic05/Meow/media/internal/media_rpc"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_runner"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
	"github.com/Aromatic05/Meow/media/internal/stage_executor"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
)

func main() {
	if err := run(); err != nil {
		fmt.Fprintf(os.Stderr, "media service failed: %v\n", err)
		os.Exit(1)
	}
}

func run() error {
	mediaConfig := config.Load()
	localStorage, err := media_storage.Initialize(mediaConfig.Storage)
	if err != nil {
		return err
	}

	store, err := pipeline_store.OpenPipelineStore(mediaConfig.Runner.StatePath)
	if err != nil {
		return err
	}
	defer store.Close()

	if err := validateSocketPath(mediaConfig.Runner.SocketPath); err != nil {
		return err
	}
	if err := removeExistingSocket(mediaConfig.Runner.SocketPath); err != nil {
		return err
	}

	listener, err := listenUnixSocket(mediaConfig.Runner.SocketPath)
	if err != nil {
		return err
	}
	defer listener.Close()
	defer os.Remove(mediaConfig.Runner.SocketPath)

	reporter := progress_reporter.NewProgressReporter(store)
	queue := media_rpc.NewPipelineQueue(128)
	submitter := media_rpc.NewPipelineSubmitter(store, reporter, queue)
	cancelRegistry := media_rpc.NewPipelineCancelRegistry()
	canceler := media_rpc.NewPipelineCanceler(store, reporter, cancelRegistry)
	ffmpegLimiter := ffmpeg_executor.NewFfmpegProcessLimiter(mediaConfig.Runner.MaxFfmpegProcesses)
	worker := media_rpc.NewPipelineWorker(
		store,
		reporter,
		localStorage,
		func(plan pipeline_model.PipelinePlan, paths media_storage.MediaWorkspacePaths) media_rpc.QueuedPipelineRunner {
			executor := stage_executor.NewLocalStageExecutor(store, reporter, stage_executor.LocalStageExecutorConfig{
				Plan:    plan,
				Paths:   paths,
				Storage: localStorage,
				Ffprobe: ffmpeg_executor.NewFfprobeExecutor("ffprobe"),
				Ffmpeg:  ffmpeg_executor.NewFfmpegExecutor("ffmpeg"),
				Limiter: ffmpegLimiter,
			})
			return pipeline_runner.NewPipelineRunner(store, stage_scheduler.NewStageScheduler(), executor, reporter)
		},
	)
	dispatcher := media_rpc.NewPipelineDispatcher(queue, worker, cancelRegistry, mediaConfig.Runner.MaxRunningPipelines)
	dispatcher.Start()
	defer dispatcher.Stop()
	defer queue.Close()

	handler := media_rpc.NewHandler(media_rpc.HandlerConfig{
		Store:     store,
		Reporter:  reporter,
		Submitter: submitter,
		Canceler:  canceler,
	})

	fmt.Printf("media service listening on %s\n", mediaConfig.Runner.SocketPath)
	for {
		conn, err := listener.Accept()
		if err != nil {
			return err
		}
		go handleConnection(conn, handler)
	}
}

func removeExistingSocket(socketPath string) error {
	if _, err := os.Stat(socketPath); err != nil {
		if os.IsNotExist(err) {
			return nil
		}
		return err
	}
	if err := os.Remove(socketPath); err != nil {
		return fmt.Errorf("remove existing media socket %s: %w", socketPath, err)
	}
	return nil
}

func validateSocketPath(socketPath string) error {
	if socketPath == "" {
		return fmt.Errorf("media socket path is required")
	}
	socketDir := filepath.Dir(socketPath)
	info, err := os.Stat(socketDir)
	if err != nil {
		if os.IsNotExist(err) {
			return fmt.Errorf("media socket directory does not exist: %s", socketDir)
		}
		return err
	}
	if !info.IsDir() {
		return fmt.Errorf("media socket directory is not a directory: %s", socketDir)
	}
	return nil
}

func listenUnixSocket(socketPath string) (net.Listener, error) {
	return net.Listen("unix", socketPath)
}

func handleConnection(conn net.Conn, handler *media_rpc.Handler) {
	defer conn.Close()

	for {
		var request media_proto.MediaRpcRequest
		if err := frame_rpc.ReadMessage(conn, &request); err != nil {
			if errors.Is(err, io.EOF) || errors.Is(err, io.ErrUnexpectedEOF) {
				return
			}
			response := &media_proto.MediaRpcResponse{
				Ok:           false,
				ErrorMessage: err.Error(),
			}
			_ = frame_rpc.WriteMessage(conn, response)
			return
		}

		response := handler.Handle(&request)
		if err := frame_rpc.WriteMessage(conn, response); err != nil {
			return
		}
	}
}
