package main

import (
	"errors"
	"fmt"
	"io"
	"net"
	"os"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/frame_rpc"
	"github.com/Aromatic05/Meow/media/internal/media_proto"
	"github.com/Aromatic05/Meow/media/internal/media_rpc"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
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
	if _, err := media_storage.Initialize(mediaConfig.Storage); err != nil {
		return err
	}

	store, err := pipeline_store.OpenPipelineStore(mediaConfig.Runner.StatePath)
	if err != nil {
		return err
	}
	defer store.Close()

	if err := removeExistingSocket(mediaConfig.Runner.SocketPath); err != nil {
		return err
	}

	listener, err := net.Listen("unix", mediaConfig.Runner.SocketPath)
	if err != nil {
		return err
	}
	defer listener.Close()

	reporter := progress_reporter.NewProgressReporter(store)
	handler := media_rpc.NewHandler(media_rpc.HandlerConfig{
		Store:         store,
		Reporter:      reporter,
		Scheduler:     stage_scheduler.NewStageScheduler(),
		StorageConfig: mediaConfig.Storage,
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
	return os.Remove(socketPath)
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
