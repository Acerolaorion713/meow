package media_rpc

import (
	"fmt"
	"sync"
	"time"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/ffmpeg_executor"
	"github.com/Aromatic05/Meow/media/internal/media_proto"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	"github.com/Aromatic05/Meow/media/internal/pipeline_recovery"
	"github.com/Aromatic05/Meow/media/internal/pipeline_runner"
	"github.com/Aromatic05/Meow/media/internal/pipeline_store"
	"github.com/Aromatic05/Meow/media/internal/progress_reporter"
	"github.com/Aromatic05/Meow/media/internal/stage_executor"
	"github.com/Aromatic05/Meow/media/internal/stage_scheduler"
)

const (
	OperationSubmitLocalHlsPipeline = "submit_local_hls_pipeline"
	OperationSubmitPipeline         = "submit_pipeline"
	OperationGetPipelineStatus      = "get_pipeline_status"
	OperationListPipelineEvents     = "list_pipeline_events"
	OperationRecoverPipelines       = "recover_pipelines"
)

type PipelineRunner interface {
	RunPipeline(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error)
}

type RunnerFactory func(plan pipeline_model.PipelinePlan, paths media_storage.MediaWorkspacePaths) PipelineRunner

type Handler struct {
	store         pipeline_store.PipelineStore
	reporter      progress_reporter.ProgressReporter
	scheduler     stage_scheduler.StageScheduler
	storageConfig config.StorageConfig
	newRunner     RunnerFactory
	now           func() time.Time
	submitMu      sync.Mutex
}

type HandlerConfig struct {
	Store         pipeline_store.PipelineStore
	Reporter      progress_reporter.ProgressReporter
	Scheduler     stage_scheduler.StageScheduler
	StorageConfig config.StorageConfig
	NewRunner     RunnerFactory
	Now           func() time.Time
}

func NewHandler(handlerConfig HandlerConfig) *Handler {
	handler := &Handler{
		store:         handlerConfig.Store,
		reporter:      handlerConfig.Reporter,
		scheduler:     handlerConfig.Scheduler,
		storageConfig: handlerConfig.StorageConfig,
		newRunner:     handlerConfig.NewRunner,
		now:           handlerConfig.Now,
	}
	if handler.scheduler == nil {
		handler.scheduler = stage_scheduler.NewStageScheduler()
	}
	if handler.now == nil {
		handler.now = func() time.Time { return time.Now().UTC() }
	}
	if handler.newRunner == nil {
		handler.newRunner = handler.defaultRunner
	}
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
	case OperationRecoverPipelines:
		return h.handleRecoverPipelines(response)
	default:
		return fail(response, fmt.Sprintf("unknown operation: %s", request.GetOperation()))
	}
}

func (h *Handler) handleSubmitLocalHlsPipeline(response *media_proto.MediaRpcResponse, request *media_proto.SubmitLocalHlsPipelineRequest) *media_proto.MediaRpcResponse {
	if request == nil {
		return fail(response, "submit_local_hls_pipeline request is required")
	}
	if request.GetVideoId() == "" {
		return fail(response, "video_id is required")
	}
	if request.GetMediaVersion() == "" {
		return fail(response, "media_version is required")
	}

	pipelineID := fmt.Sprintf("local-hls-%d", h.now().UnixNano())
	plan := pipeline_model.NewLocalHlsPipelinePlan(pipelineID, request.GetVideoId(), request.GetMediaVersion())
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
	h.submitMu.Lock()
	defer h.submitMu.Unlock()

	paths := media_storage.NewMediaWorkspacePaths(h.storageConfig, plan.PipelineID, plan.VideoID, plan.MediaVersion)
	runner := h.newRunner(plan, paths)
	pipeline, err := runner.RunPipeline(plan)
	if err != nil && pipeline.PipelineID == "" {
		return pipeline, err
	}
	if pipeline.PipelineID == "" {
		pipeline.PipelineID = plan.PipelineID
	}
	return pipeline, err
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

	response.Ok = true
	response.GetPipelineStatus = pipelineStatusResponse(pipeline, stages)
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

func (h *Handler) handleRecoverPipelines(response *media_proto.MediaRpcResponse) *media_proto.MediaRpcResponse {
	result, err := pipeline_recovery.RecoverInterrupted(h.store, h.reporter)
	if err != nil {
		return fail(response, err.Error())
	}

	response.Ok = true
	response.RecoverPipelines = &media_proto.RecoverPipelinesResponse{
		RecoveredPipelines: int32(result.PipelineCount),
		RecoveredStages:    int32(result.StageCount),
	}
	return response
}

func (h *Handler) defaultRunner(_ pipeline_model.PipelinePlan, paths media_storage.MediaWorkspacePaths) PipelineRunner {
	executor := stage_executor.NewLocalStageExecutor(h.store, h.reporter, stage_executor.LocalStageExecutorConfig{
		Paths:   paths,
		Ffprobe: ffmpeg_executor.NewFfprobeExecutor("ffprobe"),
		Ffmpeg:  ffmpeg_executor.NewFfmpegExecutor("ffmpeg"),
	})
	return pipeline_runner.NewPipelineRunner(h.store, h.scheduler, executor, h.reporter)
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
	if plan.GetMediaVersion() == "" {
		return pipeline_model.PipelinePlan{}, fmt.Errorf("plan.media_version is required")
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
		PipelineID:   plan.GetPipelineId(),
		VideoID:      plan.GetVideoId(),
		MediaVersion: plan.GetMediaVersion(),
		SourceObject: pipeline_model.ObjectRef{
			Bucket: sourceObject.GetBucket(),
			Key:    sourceObject.GetKey(),
		},
		OutputObject: pipeline_model.ObjectRef{
			Bucket: outputObject.GetBucket(),
			Prefix: outputObject.GetPrefix(),
		},
		Stages: stages,
	}, nil
}
