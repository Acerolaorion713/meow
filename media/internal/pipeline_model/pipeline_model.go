package pipeline_model

import "time"

type PipelineStatus string

const (
	PIPELINE_STATUS_CREATED   PipelineStatus = "PIPELINE_STATUS_CREATED"
	PIPELINE_STATUS_QUEUED    PipelineStatus = "PIPELINE_STATUS_QUEUED"
	PIPELINE_STATUS_RUNNING   PipelineStatus = "PIPELINE_STATUS_RUNNING"
	PIPELINE_STATUS_SUCCEEDED PipelineStatus = "PIPELINE_STATUS_SUCCEEDED"
	PIPELINE_STATUS_FAILED    PipelineStatus = "PIPELINE_STATUS_FAILED"
)

type StageStatus string

const (
	STAGE_STATUS_PENDING   StageStatus = "STAGE_STATUS_PENDING"
	STAGE_STATUS_RUNNING   StageStatus = "STAGE_STATUS_RUNNING"
	STAGE_STATUS_SUCCEEDED StageStatus = "STAGE_STATUS_SUCCEEDED"
	STAGE_STATUS_FAILED    StageStatus = "STAGE_STATUS_FAILED"
	STAGE_STATUS_SKIPPED   StageStatus = "STAGE_STATUS_SKIPPED"
)

type StageType string

const (
	STAGE_TYPE_PROBE_SOURCE    StageType = "probe_source"
	STAGE_TYPE_TRANSCODE_HLS   StageType = "transcode_hls"
	STAGE_TYPE_VERIFY_OUTPUTS  StageType = "verify_outputs"
	STAGE_TYPE_PUBLISH_OUTPUTS StageType = "publish_outputs"
)

type PipelinePlan struct {
	PipelineID string
	Stages     []PipelineStage
}

type Pipeline struct {
	PipelineID string
	Status     PipelineStatus
	CreatedAt  time.Time
	UpdatedAt  time.Time
}

type PipelineStage struct {
	StageID    string
	PipelineID string
	Type       StageType
	Status     StageStatus
	DependsOn  []string
	CreatedAt  time.Time
	UpdatedAt  time.Time
}

type PipelineEvent struct {
	EventID    string
	PipelineID string
	StageID    string
	EventType  string
	Message    string
	Progress   int
	CreatedAt  time.Time
}

func NewMockPipelinePlan(pipelineID string) PipelinePlan {
	return PipelinePlan{
		PipelineID: pipelineID,
		Stages: []PipelineStage{
			{
				StageID:    pipelineID + "-probe_source",
				PipelineID: pipelineID,
				Type:       STAGE_TYPE_PROBE_SOURCE,
				Status:     STAGE_STATUS_PENDING,
			},
			{
				StageID:    pipelineID + "-transcode_hls",
				PipelineID: pipelineID,
				Type:       STAGE_TYPE_TRANSCODE_HLS,
				Status:     STAGE_STATUS_PENDING,
				DependsOn:  []string{pipelineID + "-probe_source"},
			},
			{
				StageID:    pipelineID + "-verify_outputs",
				PipelineID: pipelineID,
				Type:       STAGE_TYPE_VERIFY_OUTPUTS,
				Status:     STAGE_STATUS_PENDING,
				DependsOn:  []string{pipelineID + "-transcode_hls"},
			},
			{
				StageID:    pipelineID + "-publish_outputs",
				PipelineID: pipelineID,
				Type:       STAGE_TYPE_PUBLISH_OUTPUTS,
				Status:     STAGE_STATUS_PENDING,
				DependsOn:  []string{pipelineID + "-verify_outputs"},
			},
		},
	}
}
