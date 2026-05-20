package pipeline_model

func CanTransitionPipelineStatus(from PipelineStatus, to PipelineStatus) bool {
	switch from {
	case PIPELINE_STATUS_CREATED:
		return to == PIPELINE_STATUS_QUEUED
	case PIPELINE_STATUS_QUEUED:
		return to == PIPELINE_STATUS_RUNNING || to == PIPELINE_STATUS_CANCELED
	case PIPELINE_STATUS_RUNNING:
		return to == PIPELINE_STATUS_SUCCEEDED || to == PIPELINE_STATUS_FAILED || to == PIPELINE_STATUS_CANCELING
	case PIPELINE_STATUS_CANCELING:
		return to == PIPELINE_STATUS_CANCELED
	case PIPELINE_STATUS_SUCCEEDED, PIPELINE_STATUS_FAILED, PIPELINE_STATUS_CANCELED:
		return false
	default:
		return false
	}
}

func CanTransitionStageStatus(from StageStatus, to StageStatus) bool {
	switch from {
	case STAGE_STATUS_PENDING:
		return to == STAGE_STATUS_RUNNING || to == STAGE_STATUS_SKIPPED || to == STAGE_STATUS_CANCELED
	case STAGE_STATUS_RUNNING:
		return to == STAGE_STATUS_SUCCEEDED || to == STAGE_STATUS_FAILED || to == STAGE_STATUS_CANCELED
	case STAGE_STATUS_SUCCEEDED, STAGE_STATUS_FAILED, STAGE_STATUS_SKIPPED, STAGE_STATUS_CANCELED:
		return false
	default:
		return false
	}
}

func IsTerminalPipelineStatus(status PipelineStatus) bool {
	return status == PIPELINE_STATUS_SUCCEEDED || status == PIPELINE_STATUS_FAILED || status == PIPELINE_STATUS_CANCELED
}

func IsTerminalStageStatus(status StageStatus) bool {
	return status == STAGE_STATUS_SUCCEEDED || status == STAGE_STATUS_FAILED || status == STAGE_STATUS_SKIPPED || status == STAGE_STATUS_CANCELED
}
