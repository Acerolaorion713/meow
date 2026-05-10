package progress_reporter

import (
	"fmt"
	"time"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

const (
	eventTypePipelineStatus = "pipeline_status"
	eventTypeStageStatus    = "stage_status"
	eventTypeStageProgress  = "stage_progress"
	eventTypeStageMessage   = "stage_message"
)

type PipelineEventWriter interface {
	AppendPipelineEvent(event pipeline_model.PipelineEvent) error
}

type ProgressReporter interface {
	ReportPipelineStatus(pipelineID string, status pipeline_model.PipelineStatus) error
	ReportStageStatus(pipelineID string, stageID string, status pipeline_model.StageStatus) error
	ReportStageProgress(pipelineID string, stageID string, progress int, message string) error
	ReportStageMessage(pipelineID string, stageID string, message string) error
}

type StoreProgressReporter struct {
	eventWriter PipelineEventWriter
}

func NewProgressReporter(eventWriter PipelineEventWriter) *StoreProgressReporter {
	return &StoreProgressReporter{eventWriter: eventWriter}
}

func (r *StoreProgressReporter) ReportPipelineStatus(pipelineID string, status pipeline_model.PipelineStatus) error {
	return r.appendPipelineEvent(pipeline_model.PipelineEvent{
		EventID:    newEventID(pipelineID, ""),
		PipelineID: pipelineID,
		EventType:  eventTypePipelineStatus,
		Message:    string(status),
		Progress:   0,
	})
}

func (r *StoreProgressReporter) ReportStageStatus(pipelineID string, stageID string, status pipeline_model.StageStatus) error {
	return r.appendPipelineEvent(pipeline_model.PipelineEvent{
		EventID:    newEventID(pipelineID, stageID),
		PipelineID: pipelineID,
		StageID:    stageID,
		EventType:  eventTypeStageStatus,
		Message:    string(status),
		Progress:   0,
	})
}

func (r *StoreProgressReporter) ReportStageProgress(pipelineID string, stageID string, progress int, message string) error {
	return r.appendPipelineEvent(pipeline_model.PipelineEvent{
		EventID:    newEventID(pipelineID, stageID),
		PipelineID: pipelineID,
		StageID:    stageID,
		EventType:  eventTypeStageProgress,
		Message:    message,
		Progress:   progress,
	})
}

func (r *StoreProgressReporter) ReportStageMessage(pipelineID string, stageID string, message string) error {
	return r.appendPipelineEvent(pipeline_model.PipelineEvent{
		EventID:    newEventID(pipelineID, stageID),
		PipelineID: pipelineID,
		StageID:    stageID,
		EventType:  eventTypeStageMessage,
		Message:    message,
		Progress:   0,
	})
}

func (r *StoreProgressReporter) appendPipelineEvent(event pipeline_model.PipelineEvent) error {
	if event.CreatedAt.IsZero() {
		event.CreatedAt = time.Now().UTC()
	}
	return r.eventWriter.AppendPipelineEvent(event)
}

func newEventID(pipelineID string, stageID string) string {
	if stageID == "" {
		return fmt.Sprintf("%s-%d", pipelineID, time.Now().UTC().UnixNano())
	}
	return fmt.Sprintf("%s-%s-%d", pipelineID, stageID, time.Now().UTC().UnixNano())
}
