package pipeline_model

import "time"

type PipelineStatus string

const (
	PIPELINE_STATUS_CREATED   PipelineStatus = "PIPELINE_STATUS_CREATED"
	PIPELINE_STATUS_QUEUED    PipelineStatus = "PIPELINE_STATUS_QUEUED"
	PIPELINE_STATUS_RUNNING   PipelineStatus = "PIPELINE_STATUS_RUNNING"
	PIPELINE_STATUS_CANCELING PipelineStatus = "PIPELINE_STATUS_CANCELING"
	PIPELINE_STATUS_CANCELED  PipelineStatus = "PIPELINE_STATUS_CANCELED"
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
	STAGE_STATUS_CANCELED  StageStatus = "STAGE_STATUS_CANCELED"
)

type StageType string

const (
	STAGE_TYPE_PROBE_SOURCE    StageType = "probe_source"
	STAGE_TYPE_TRANSCODE_HLS   StageType = "transcode_hls"
	STAGE_TYPE_VERIFY_OUTPUTS  StageType = "verify_outputs"
	STAGE_TYPE_PUBLISH_OUTPUTS StageType = "publish_outputs"

	STAGE_TYPE_PREPARE_WORKSPACE       StageType = "prepare_workspace"
	STAGE_TYPE_TRANSCODE_HLS_720P      StageType = "transcode_hls_720p"
	STAGE_TYPE_EXTRACT_DEFAULT_COVER   StageType = "extract_default_cover"
	STAGE_TYPE_EXTRACT_TIMELINE_FRAMES StageType = "extract_timeline_frames"
	STAGE_TYPE_PARSE_SUBTITLE          StageType = "parse_subtitle"
	STAGE_TYPE_VERIFY_MEDIA_OUTPUTS    StageType = "verify_media_outputs"
)

type PipelinePlan struct {
	PipelineID     string
	VideoID        string
	SourceObject   ObjectRef
	OutputObject   ObjectRef
	SubtitleInputs []SubtitleInput
	Stages         []PipelineStage
}

type ObjectRef struct {
	Bucket string
	Key    string
	Prefix string
}

type SubtitleInput struct {
	Language string
	Bucket   string
	Key      string
	Format   string
}

type Pipeline struct {
	PipelineID   string
	Status       PipelineStatus
	ErrorMessage string
	CreatedAt    time.Time
	UpdatedAt    time.Time
	StartedAt    time.Time
	FinishedAt   time.Time
}

type PipelineStage struct {
	StageID      string
	PipelineID   string
	Type         StageType
	Status       StageStatus
	DependsOn    []string
	Config       map[string]string
	ErrorMessage string
	AttemptCount int
	CreatedAt    time.Time
	UpdatedAt    time.Time
	StartedAt    time.Time
	FinishedAt   time.Time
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
				Config:     map[string]string{},
			},
			{
				StageID:    pipelineID + "-transcode_hls",
				PipelineID: pipelineID,
				Type:       STAGE_TYPE_TRANSCODE_HLS,
				Status:     STAGE_STATUS_PENDING,
				DependsOn:  []string{pipelineID + "-probe_source"},
				Config:     map[string]string{},
			},
			{
				StageID:    pipelineID + "-verify_outputs",
				PipelineID: pipelineID,
				Type:       STAGE_TYPE_VERIFY_OUTPUTS,
				Status:     STAGE_STATUS_PENDING,
				DependsOn:  []string{pipelineID + "-transcode_hls"},
				Config:     map[string]string{},
			},
			{
				StageID:    pipelineID + "-publish_outputs",
				PipelineID: pipelineID,
				Type:       STAGE_TYPE_PUBLISH_OUTPUTS,
				Status:     STAGE_STATUS_PENDING,
				DependsOn:  []string{pipelineID + "-verify_outputs"},
				Config:     map[string]string{},
			},
		},
	}
}

func NewLocalHlsPipelinePlan(pipelineID string, videoID string) PipelinePlan {
	return NewLocalHlsPipelinePlanWithOptions(pipelineID, videoID, LocalHlsPipelinePlanOptions{})
}

type LocalHlsPipelinePlanOptions struct {
	SubtitleInputs []SubtitleInput
}

func NewLocalHlsPipelinePlanWithOptions(pipelineID string, videoID string, options LocalHlsPipelinePlanOptions) PipelinePlan {
	stages := []PipelineStage{
		{
			StageID:    pipelineID + "-prepare_workspace",
			PipelineID: pipelineID,
			Type:       STAGE_TYPE_PREPARE_WORKSPACE,
			Status:     STAGE_STATUS_PENDING,
			Config:     map[string]string{},
		},
		{
			StageID:    pipelineID + "-probe_source",
			PipelineID: pipelineID,
			Type:       STAGE_TYPE_PROBE_SOURCE,
			Status:     STAGE_STATUS_PENDING,
			DependsOn:  []string{pipelineID + "-prepare_workspace"},
			Config:     map[string]string{},
		},
		{
			StageID:    pipelineID + "-transcode_hls_720p",
			PipelineID: pipelineID,
			Type:       STAGE_TYPE_TRANSCODE_HLS_720P,
			Status:     STAGE_STATUS_PENDING,
			DependsOn:  []string{pipelineID + "-probe_source"},
			Config:     map[string]string{},
		},
		{
			StageID:    pipelineID + "-extract_default_cover",
			PipelineID: pipelineID,
			Type:       STAGE_TYPE_EXTRACT_DEFAULT_COVER,
			Status:     STAGE_STATUS_PENDING,
			DependsOn:  []string{pipelineID + "-probe_source"},
			Config:     map[string]string{},
		},
		{
			StageID:    pipelineID + "-extract_timeline_frames",
			PipelineID: pipelineID,
			Type:       STAGE_TYPE_EXTRACT_TIMELINE_FRAMES,
			Status:     STAGE_STATUS_PENDING,
			DependsOn:  []string{pipelineID + "-probe_source"},
			Config:     map[string]string{},
		},
	}
	verifyDependsOn := []string{
		pipelineID + "-transcode_hls_720p",
		pipelineID + "-extract_default_cover",
		pipelineID + "-extract_timeline_frames",
	}
	subtitleInputs := make([]SubtitleInput, 0, len(options.SubtitleInputs))
	for _, subtitle := range options.SubtitleInputs {
		subtitleInputs = append(subtitleInputs, subtitle)
		subtitleID := pipelineID + "-parse_subtitle-" + subtitle.Language
		stages = append(stages, PipelineStage{
			StageID:    subtitleID,
			PipelineID: pipelineID,
			Type:       STAGE_TYPE_PARSE_SUBTITLE,
			Status:     STAGE_STATUS_PENDING,
			DependsOn:  []string{pipelineID + "-prepare_workspace"},
			Config: map[string]string{
				"subtitle_language": subtitle.Language,
			},
		})
		verifyDependsOn = append(verifyDependsOn, subtitleID)
	}
	stages = append(stages,
		PipelineStage{
			StageID:    pipelineID + "-verify_media_outputs",
			PipelineID: pipelineID,
			Type:       STAGE_TYPE_VERIFY_MEDIA_OUTPUTS,
			Status:     STAGE_STATUS_PENDING,
			DependsOn:  verifyDependsOn,
			Config:     map[string]string{},
		},
		PipelineStage{
			StageID:    pipelineID + "-publish_outputs",
			PipelineID: pipelineID,
			Type:       STAGE_TYPE_PUBLISH_OUTPUTS,
			Status:     STAGE_STATUS_PENDING,
			DependsOn:  []string{pipelineID + "-verify_media_outputs"},
			Config:     map[string]string{},
		},
	)
	return PipelinePlan{
		PipelineID: pipelineID,
		VideoID:    videoID,
		SourceObject: ObjectRef{
			Bucket: "private",
			Key:    "videos/" + videoID + "/raw/source.mp4",
		},
		OutputObject: ObjectRef{
			Bucket: "public",
			Prefix: "videos/" + videoID + "/",
		},
		SubtitleInputs: subtitleInputs,
		Stages:         stages,
	}
}
