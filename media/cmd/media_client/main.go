package main

import (
	"fmt"
	"net"
	"os"
	"time"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/frame_rpc"
	"github.com/Aromatic05/Meow/media/internal/media_proto"
	"github.com/Aromatic05/Meow/media/internal/media_rpc"
)

func main() {
	if err := run(os.Args); err != nil {
		fmt.Fprintf(os.Stderr, "%v\n", err)
		os.Exit(1)
	}
}

func run(args []string) error {
	if len(args) < 2 {
		return usage()
	}

	request, err := buildRequest(args)
	if err != nil {
		return err
	}

	mediaConfig := config.Load()
	conn, err := net.Dial("unix", mediaConfig.Runner.SocketPath)
	if err != nil {
		return err
	}
	defer conn.Close()

	if err := frame_rpc.WriteMessage(conn, request); err != nil {
		return err
	}

	var response media_proto.MediaRpcResponse
	if err := frame_rpc.ReadMessage(conn, &response); err != nil {
		return err
	}
	printResponse(&response)
	return nil
}

func buildRequest(args []string) (*media_proto.MediaRpcRequest, error) {
	request := &media_proto.MediaRpcRequest{
		RequestId: fmt.Sprintf("media-client-%d", time.Now().UTC().UnixNano()),
	}

	switch args[1] {
	case "submit_local_hls":
		if len(args) != 4 {
			return nil, usage()
		}
		request.Operation = media_rpc.OperationSubmitLocalHlsPipeline
		request.SubmitLocalHlsPipeline = &media_proto.SubmitLocalHlsPipelineRequest{
			VideoId:      args[2],
			MediaVersion: args[3],
		}
	case "get_pipeline_status":
		if len(args) != 3 {
			return nil, usage()
		}
		request.Operation = media_rpc.OperationGetPipelineStatus
		request.GetPipelineStatus = &media_proto.GetPipelineStatusRequest{
			PipelineId: args[2],
		}
	case "list_pipeline_events":
		if len(args) != 3 {
			return nil, usage()
		}
		request.Operation = media_rpc.OperationListPipelineEvents
		request.ListPipelineEvents = &media_proto.ListPipelineEventsRequest{
			PipelineId: args[2],
		}
	case "recover_pipelines":
		if len(args) != 2 {
			return nil, usage()
		}
		request.Operation = media_rpc.OperationRecoverPipelines
		request.RecoverPipelines = &media_proto.RecoverPipelinesRequest{}
	default:
		return nil, usage()
	}

	return request, nil
}

func printResponse(response *media_proto.MediaRpcResponse) {
	if !response.GetOk() {
		fmt.Printf("error: %s\n", response.GetErrorMessage())
		return
	}

	switch {
	case response.GetSubmitLocalHlsPipeline() != nil:
		submit := response.GetSubmitLocalHlsPipeline()
		fmt.Printf("pipeline id: %s\n", submit.GetPipelineId())
		fmt.Printf("status: %s\n", submit.GetStatus())
	case response.GetGetPipelineStatus() != nil:
		status := response.GetGetPipelineStatus()
		fmt.Printf("pipeline id: %s\n", status.GetPipelineId())
		fmt.Printf("status: %s\n", status.GetStatus())
		if status.GetErrorMessage() != "" {
			fmt.Printf("error: %s\n", status.GetErrorMessage())
		}
		for _, stage := range status.GetStages() {
			fmt.Printf("stage: %s %s %s attempts=%d\n",
				stage.GetStageId(),
				stage.GetStageType(),
				stage.GetStatus(),
				stage.GetAttemptCount(),
			)
			if stage.GetErrorMessage() != "" {
				fmt.Printf("stage error: %s\n", stage.GetErrorMessage())
			}
		}
	case response.GetListPipelineEvents() != nil:
		for _, event := range response.GetListPipelineEvents().GetEvents() {
			stageID := event.GetStageId()
			if stageID == "" {
				stageID = "-"
			}
			fmt.Printf("%s %s %s %d %s\n",
				event.GetCreatedAt(),
				stageID,
				event.GetEventType(),
				event.GetProgress(),
				event.GetMessage(),
			)
		}
	case response.GetRecoverPipelines() != nil:
		recovery := response.GetRecoverPipelines()
		fmt.Printf("recovered pipelines: %d\n", recovery.GetRecoveredPipelines())
		fmt.Printf("recovered stages: %d\n", recovery.GetRecoveredStages())
	default:
		fmt.Println("ok")
	}
}

func usage() error {
	return fmt.Errorf(`usage:
  go run ./cmd/media_client submit_local_hls video_001 v1
  go run ./cmd/media_client get_pipeline_status <pipeline_id>
  go run ./cmd/media_client list_pipeline_events <pipeline_id>
  go run ./cmd/media_client recover_pipelines`)
}
