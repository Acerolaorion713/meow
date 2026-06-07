package media_rpc

import (
	"context"
	"fmt"
	"math"
	"time"

	"github.com/Aromatic05/Meow/media/internal/media_proto"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
)

const (
	OperationSubmitLocalHlsPipeline = "submit_local_hls_pipeline"
	OperationSubmitPipeline         = "submit_pipeline"
	OperationGetPipelineStatus      = "get_pipeline_status"
	OperationListPipelineEvents     = "list_pipeline_events"
	OperationCancelPipeline         = "cancel_pipeline"
)

type PipelineSubmitter interface {
	Submit(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error)
}

type Handler struct {
	store               pipeline_store.PipelineStore
	storage             media_storage.MediaStorage
	reporter            progress_reporter.ProgressReporter
	submitter           PipelineSubmitter
	canceler            *PipelineCanceler
	now                 func() time.Time
	allowSubmitLocalHls bool
}

type HandlerConfig struct {
	Store                 pipeline_store.PipelineStore
	Storage               media_storage.MediaStorage
	Reporter              progress_reporter.ProgressReporter
	Submitter             PipelineSubmitter
	Canceler              *PipelineCanceler
	Now                   func() time.Time
	DisableSubmitLocalHls bool
}

func NewHandler(handlerConfig HandlerConfig) *Handler {
	handler := &Handler{
		store:     handlerConfig.Store,
		storage:   handlerConfig.Storage,
		reporter:  handlerConfig.Reporter,
		submitter: handlerConfig.Submitter,
		canceler:  handlerConfig.Canceler,
		now:       handlerConfig.Now,
	}
	if handler.now == nil {
		handler.now = func() time.Time { return time.Now().UTC() }
	}
	handler.allowSubmitLocalHls = !handlerConfig.DisableSubmitLocalHls
	return handler
}

func (h *Handler) Handle(request *media_proto.MediaRpcRequest) *media_proto.MediaRpcResponse {
	if request == nil {
		return fail(&media_proto.MediaRpcResponse{}, "operation is required")
	}

	response := &media_proto.MediaRpcResponse{
		RequestId: request.GetRequestId(),
	}

	if request.GetOperation() == "" {
		return fail(response, "operation is required")
	}

	switch request.GetOperation() {
	case OperationSubmitLocalHlsPipeline:
		return h.handleSubmitLocalHlsPipeline(response, request.GetSubmitLocalHlsPipeline())
	case OperationSubmitPipeline:
		return h.handleSubmitPipeline(response, request.GetSubmitPipeline())
	case OperationGetPipelineStatus:
		return h.handleGetPipelineStatus(response, request.GetGetPipelineStatus())
	case OperationListPipelineEvents:
		return h.handleListPipelineEvents(response, request.GetListPipelineEvents())
	case OperationCancelPipeline:
		return h.handleCancelPipeline(response, request.GetCancelPipeline())
	default:
		return fail(response, fmt.Sprintf("unknown operation: %s", request.GetOperation()))
	}
}

func (h *Handler) handleCancelPipeline(response *media_proto.MediaRpcResponse, request *media_proto.CancelPipelineRequest) *media_proto.MediaRpcResponse {
	if request == nil {
		return fail(response, "cancel_pipeline request is required")
	}
	if request.GetPipelineId() == "" {
		return fail(response, "pipeline_id is required")
	}
	if h.canceler == nil {
		return fail(response, "pipeline canceler is required")
	}

	result, err := h.canceler.Cancel(request.GetPipelineId())
	if err != nil {
		return fail(response, fmt.Sprintf("cancel pipeline %s: %v", request.GetPipelineId(), err))
	}
	response.Ok = true
	response.CancelPipeline = &media_proto.CancelPipelineResponse{
		PipelineId: result.PipelineID,
		Status:     string(result.Status),
		Accepted:   result.Accepted,
		Message:    result.Message,
	}
	return response
}

func (h *Handler) handleSubmitLocalHlsPipeline(response *media_proto.MediaRpcResponse, request *media_proto.SubmitLocalHlsPipelineRequest) *media_proto.MediaRpcResponse {
	if !h.allowSubmitLocalHls {
		return fail(response, "submit_local_hls_pipeline requires local storage backend")
	}
	if request == nil {
		return fail(response, "submit_local_hls_pipeline request is required")
	}
	if request.GetVideoId() == "" {
		return fail(response, "video_id is required")
	}
	pipelineID := fmt.Sprintf("local-hls-%d", h.now().UnixNano())
	plan := pipeline_model.NewLocalHlsPipelinePlan(pipelineID, request.GetVideoId())
	pipeline, err := h.submitPipeline(plan)
	if err != nil {
		return fail(response, err.Error())
	}

	response.Ok = true
	response.SubmitLocalHlsPipeline = &media_proto.SubmitLocalHlsPipelineResponse{
		PipelineId: pipeline.PipelineID,
		Status:     string(pipeline.Status),
	}
	return response
}

func (h *Handler) handleSubmitPipeline(response *media_proto.MediaRpcResponse, request *media_proto.SubmitPipelineRequest) *media_proto.MediaRpcResponse {
	if request == nil {
		return fail(response, "submit_pipeline request is required")
	}
	if request.GetPlan() == nil {
		return fail(response, "plan is required")
	}

	plan, err := pipelinePlanFromProto(request.GetPlan())
	if err != nil {
		return fail(response, err.Error())
	}
	pipeline, err := h.submitPipeline(plan)
	if err != nil {
		return fail(response, err.Error())
	}

	response.Ok = true
	response.SubmitPipeline = &media_proto.SubmitPipelineResponse{
		PipelineId: pipeline.PipelineID,
		Status:     string(pipeline.Status),
	}
	return response
}

func (h *Handler) submitPipeline(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
	if h.submitter == nil {
		return pipeline_model.Pipeline{}, fmt.Errorf("pipeline submitter is required")
	}
	pipeline, err := h.submitter.Submit(plan)
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if pipeline.PipelineID == "" {
		return pipeline_model.Pipeline{}, fmt.Errorf("submitted pipeline is missing pipeline_id")
	}
	return pipeline, nil
}

func (h *Handler) handleGetPipelineStatus(response *media_proto.MediaRpcResponse, request *media_proto.GetPipelineStatusRequest) *media_proto.MediaRpcResponse {
	if request == nil {
		return fail(response, "get_pipeline_status request is required")
	}
	pipelineID := request.GetPipelineId()
	if pipelineID == "" {
		return fail(response, "pipeline_id is required")
	}

	pipeline, err := h.store.GetPipeline(pipelineID)
	if err != nil {
		return fail(response, fmt.Sprintf("pipeline %s not found: %v", pipelineID, err))
	}
	stages, err := h.store.ListStages(pipelineID)
	if err != nil {
		return fail(response, err.Error())
	}

	statusResponse := pipelineStatusResponse(pipeline, stages)
	if pipeline.Status == pipeline_model.PIPELINE_STATUS_SUCCEEDED && h.storage != nil {
		plan, err := h.store.GetPipelinePlan(pipelineID)
		if err != nil {
			statusResponse.ErrorMessage = fmt.Sprintf("pipeline %s plan not found: %v", pipelineID, err)
			response.Ok = true
			response.GetPipelineStatus = statusResponse
			return response
		}
		probeInfo, err := h.storage.ReadProbeInfo(context.Background(), plan)
		if err != nil {
			statusResponse.ErrorMessage = fmt.Sprintf("pipeline %s probe metadata not found: %v", pipelineID, err)
			response.Ok = true
			response.GetPipelineStatus = statusResponse
			return response
		}
		durationMs := int64(math.Round(probeInfo.Duration * 1000))
		if durationMs <= 0 {
			statusResponse.ErrorMessage = fmt.Sprintf("pipeline %s probe duration invalid", pipelineID)
			response.Ok = true
			response.GetPipelineStatus = statusResponse
			return response
		}
		statusResponse.DurationMs = durationMs
		statusResponse.Width = int32(probeInfo.Width)
		statusResponse.Height = int32(probeInfo.Height)
	}

	response.Ok = true
	response.GetPipelineStatus = statusResponse
	return response
}

func (h *Handler) handleListPipelineEvents(response *media_proto.MediaRpcResponse, request *media_proto.ListPipelineEventsRequest) *media_proto.MediaRpcResponse {
	if request == nil {
		return fail(response, "list_pipeline_events request is required")
	}
	pipelineID := request.GetPipelineId()
	if pipelineID == "" {
		return fail(response, "pipeline_id is required")
	}
	if _, err := h.store.GetPipeline(pipelineID); err != nil {
		return fail(response, fmt.Sprintf("pipeline %s not found: %v", pipelineID, err))
	}

	events, err := h.store.ListPipelineEvents(pipelineID)
	if err != nil {
		return fail(response, err.Error())
	}

	response.Ok = true
	response.ListPipelineEvents = &media_proto.ListPipelineEventsResponse{
		Events: eventResponses(events),
	}
	return response
}

func fail(response *media_proto.MediaRpcResponse, message string) *media_proto.MediaRpcResponse {
	response.Ok = false
	response.ErrorMessage = message
	return response
}

func pipelineStatusResponse(pipeline pipeline_model.Pipeline, stages []pipeline_model.PipelineStage) *media_proto.GetPipelineStatusResponse {
	stageInfos := make([]*media_proto.PipelineStageInfo, 0, len(stages))
	for _, stage := range stages {
		stageInfos = append(stageInfos, &media_proto.PipelineStageInfo{
			StageId:      stage.StageID,
			StageType:    string(stage.Type),
			Status:       string(stage.Status),
			ErrorMessage: stage.ErrorMessage,
			AttemptCount: int32(stage.AttemptCount),
			CreatedAt:    formatTime(stage.CreatedAt),
			UpdatedAt:    formatTime(stage.UpdatedAt),
			StartedAt:    formatTime(stage.StartedAt),
			FinishedAt:   formatTime(stage.FinishedAt),
		})
	}

	return &media_proto.GetPipelineStatusResponse{
		PipelineId:   pipeline.PipelineID,
		Status:       string(pipeline.Status),
		ErrorMessage: pipeline.ErrorMessage,
		CreatedAt:    formatTime(pipeline.CreatedAt),
		UpdatedAt:    formatTime(pipeline.UpdatedAt),
		StartedAt:    formatTime(pipeline.StartedAt),
		FinishedAt:   formatTime(pipeline.FinishedAt),
		Stages:       stageInfos,
	}
}

func eventResponses(events []pipeline_model.PipelineEvent) []*media_proto.PipelineEventInfo {
	responses := make([]*media_proto.PipelineEventInfo, 0, len(events))
	for _, event := range events {
		responses = append(responses, &media_proto.PipelineEventInfo{
			EventId:    event.EventID,
			PipelineId: event.PipelineID,
			StageId:    event.StageID,
			EventType:  event.EventType,
			Message:    event.Message,
			Progress:   int32(event.Progress),
			CreatedAt:  formatTime(event.CreatedAt),
		})
	}
	return responses
}

func formatTime(value time.Time) string {
	if value.IsZero() {
		return ""
	}
	return value.UTC().Format(time.RFC3339Nano)
}

func pipelinePlanFromProto(plan *media_proto.PipelinePlan) (pipeline_model.PipelinePlan, error) {
	if plan.GetPipelineId() == "" {
		return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.pipeline_id is required")
	}
	if plan.GetVideoId() == "" {
		return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.video_id is required")
	}
	sourceObject := plan.GetSourceObject()
	if sourceObject == nil {
		return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.source_object is required")
	}
	if sourceObject.GetBucket() == "" {
		return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.source_object.bucket is required")
	}
	if sourceObject.GetKey() == "" {
		return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.source_object.key is required")
	}
	outputObject := plan.GetOutputObject()
	if outputObject == nil {
		return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.output_object is required")
	}
	if outputObject.GetBucket() == "" {
		return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.output_object.bucket is required")
	}
	if outputObject.GetPrefix() == "" {
		return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.output_object.prefix is required")
	}
	if len(plan.GetStages()) == 0 {
		return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.stages is required")
	}

	stages := make([]pipeline_model.PipelineStage, 0, len(plan.GetStages()))
	for _, stage := range plan.GetStages() {
		if stage.GetStageId() == "" {
			return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.stages.stage_id is required")
		}
		if stage.GetStageType() == "" {
			return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.stages.stage_type is required")
		}
		stageConfig := map[string]string{}
		if stage.GetConfig() != nil {
			for key, value := range stage.GetConfig().GetFields() {
				stageConfig[key] = value
			}
		}
		stages = append(stages, pipeline_model.PipelineStage{
			StageID:    stage.GetStageId(),
			PipelineID: plan.GetPipelineId(),
			Type:       pipeline_model.StageType(stage.GetStageType()),
			Status:     pipeline_model.STAGE_STATUS_PENDING,
			DependsOn:  stage.GetDependsOn(),
			Config:     stageConfig,
		})
	}

	return pipeline_model.PipelinePlan{
		PipelineID: plan.GetPipelineId(),
		VideoID:    plan.GetVideoId(),
		SourceObject: pipeline_model.ObjectRef{
			Bucket: sourceObject.GetBucket(),
			Key:    sourceObject.GetKey(),
		},
		OutputObject: pipeline_model.ObjectRef{
			Bucket: outputObject.GetBucket(),
			Prefix: outputObject.GetPrefix(),
		},
		Stages:         stages,
		SubtitleInputs: subtitleInputsFromProto(plan.GetSubtitleInputs()),
	}, nil
}

func subtitleInputsFromProto(protoInputs []*media_proto.SubtitleInput) []pipeline_model.SubtitleInput {
	inputs := make([]pipeline_model.SubtitleInput, 0, len(protoInputs))
	for _, item := range protoInputs {
		if item == nil {
			continue
		}
		inputs = append(inputs, pipeline_model.SubtitleInput{
			Language: item.GetLanguage(),
			Bucket:   item.GetBucket(),
			Key:      item.GetKey(),
			Format:   item.GetFormat(),
		})
	}
	return inputs
}
