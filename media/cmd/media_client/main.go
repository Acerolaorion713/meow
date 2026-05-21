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
		return fmt.Errorf("connect media socket %s: %w", mediaConfig.Runner.SocketPath, err)
	}
	defer conn.Close()

	if err := frame_rpc.WriteMessage(conn, request); err != nil {
		return err
	}

	var response media_proto.MediaRpcResponse
	if err := frame_rpc.ReadMessage(conn, &response); err != nil {
		return err
	}
	return printResponse(&response)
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
	case "submit_pipeline":
		if len(args) != 8 {
			return nil, usage()
		}
		videoID := args[2]
		mediaVersion := args[3]
		sourceBucket := args[4]
		sourceKey := args[5]
		outputBucket := args[6]
		outputPrefix := args[7]
		pipelineID := fmt.Sprintf("pipeline-%d", time.Now().UTC().UnixNano())
		request.Operation = media_rpc.OperationSubmitPipeline
		request.SubmitPipeline = &media_proto.SubmitPipelineRequest{
			Plan: &media_proto.PipelinePlan{
				PipelineId:   pipelineID,
				VideoId:      videoID,
				MediaVersion: mediaVersion,
				SourceObject: &media_proto.ObjectRef{
					Bucket: sourceBucket,
					Key:    sourceKey,
				},
				OutputObject: &media_proto.ObjectRef{
					Bucket: outputBucket,
					Prefix: outputPrefix,
				},
				Stages: []*media_proto.PipelineStagePlan{
					{
						StageId:   pipelineID + "-prepare_workspace",
						StageType: "prepare_workspace",
						Config:    &media_proto.StageConfig{Fields: map[string]string{}},
					},
					{
						StageId:   pipelineID + "-probe_source",
						StageType: "probe_source",
						DependsOn: []string{pipelineID + "-prepare_workspace"},
						Config:    &media_proto.StageConfig{Fields: map[string]string{}},
					},
					{
						StageId:   pipelineID + "-transcode_hls_720p",
						StageType: "transcode_hls_720p",
						DependsOn: []string{pipelineID + "-probe_source"},
						Config:    &media_proto.StageConfig{Fields: map[string]string{}},
					},
					{
						StageId:   pipelineID + "-extract_default_cover",
						StageType: "extract_default_cover",
						DependsOn: []string{pipelineID + "-probe_source"},
						Config:    &media_proto.StageConfig{Fields: map[string]string{}},
					},
					{
						StageId:   pipelineID + "-extract_timeline_frames",
						StageType: "extract_timeline_frames",
						DependsOn: []string{pipelineID + "-probe_source"},
						Config:    &media_proto.StageConfig{Fields: map[string]string{}},
					},
					{
						StageId:   pipelineID + "-verify_media_outputs",
						StageType: "verify_media_outputs",
						DependsOn: []string{pipelineID + "-transcode_hls_720p", pipelineID + "-extract_default_cover", pipelineID + "-extract_timeline_frames"},
						Config:    &media_proto.StageConfig{Fields: map[string]string{}},
					},
					{
						StageId:   pipelineID + "-publish_media_version",
						StageType: "publish_media_version",
						DependsOn: []string{pipelineID + "-verify_media_outputs"},
						Config:    &media_proto.StageConfig{Fields: map[string]string{}},
					},
				},
			},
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
	case "cancel_pipeline":
		if len(args) != 3 {
			return nil, usage()
		}
		request.Operation = media_rpc.OperationCancelPipeline
		request.CancelPipeline = &media_proto.CancelPipelineRequest{
			PipelineId: args[2],
		}
	default:
		return nil, usage()
	}

	return request, nil
}

func printResponse(response *media_proto.MediaRpcResponse) error {
	if !response.GetOk() {
		return fmt.Errorf("error: %s", response.GetErrorMessage())
	}

	switch {
	case response.GetSubmitLocalHlsPipeline() != nil:
		submit := response.GetSubmitLocalHlsPipeline()
		fmt.Printf("pipeline id: %s\n", submit.GetPipelineId())
		fmt.Printf("status: %s\n", submit.GetStatus())
		if submit.GetStatus() == "PIPELINE_STATUS_QUEUED" {
			fmt.Println("queued: use get_pipeline_status/list_pipeline_events to observe async execution")
		}
		if response.GetErrorMessage() != "" {
			fmt.Printf("error: %s\n", response.GetErrorMessage())
		}
	case response.GetSubmitPipeline() != nil:
		submit := response.GetSubmitPipeline()
		fmt.Printf("pipeline id: %s\n", submit.GetPipelineId())
		fmt.Printf("status: %s\n", submit.GetStatus())
		if submit.GetStatus() == "PIPELINE_STATUS_QUEUED" {
			fmt.Println("queued: use get_pipeline_status/list_pipeline_events to observe async execution")
		}
		if response.GetErrorMessage() != "" {
			fmt.Printf("error: %s\n", response.GetErrorMessage())
		}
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
			fmt.Printf("%s %s %s %s %d %s\n",
				event.GetCreatedAt(),
				event.GetPipelineId(),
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
	case response.GetCancelPipeline() != nil:
		cancel := response.GetCancelPipeline()
		fmt.Printf("pipeline id: %s\n", cancel.GetPipelineId())
		fmt.Printf("status: %s\n", cancel.GetStatus())
		fmt.Printf("accepted: %t\n", cancel.GetAccepted())
		fmt.Printf("message: %s\n", cancel.GetMessage())
	default:
		fmt.Println("ok")
	}
	return nil
}

func usage() error {
	return fmt.Errorf(`usage:
 go run ./cmd/media_client submit_local_hls video_001 v1
  go run ./cmd/media_client submit_pipeline video_001 v1 local-inputs videos/video_001/source.mp4 local-objects videos/video_001/media/v1/
  go run ./cmd/media_client get_pipeline_status <pipeline_id>
  go run ./cmd/media_client list_pipeline_events <pipeline_id>
  go run ./cmd/media_client recover_pipelines
  go run ./cmd/media_client cancel_pipeline <pipeline_id>`)
}
