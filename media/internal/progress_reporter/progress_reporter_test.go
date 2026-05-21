package progress_reporter

import (
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

type memoryEventWriter struct {
	events []pipeline_model.PipelineEvent
}

func (w *memoryEventWriter) AppendPipelineEvent(event pipeline_model.PipelineEvent) error {
	w.events = append(w.events, event)
	return nil
}

func TestProgressReporterWritesPipelineAndStageEvents(t *testing.T) {
	writer := &memoryEventWriter{}
	reporter := NewProgressReporter(writer)

	if err := reporter.ReportPipelineStatus("pipeline-reporter", pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	if err := reporter.ReportStageProgress("pipeline-reporter", "stage-1", 50, "half"); err != nil {
		t.Fatal(err)
	}

	if len(writer.events) != 2 {
		t.Fatalf("len(events) = %d, want 2", len(writer.events))
	}
	if writer.events[0].StageID != "" {
		t.Fatalf("pipeline event StageID = %q, want empty", writer.events[0].StageID)
	}
	if writer.events[1].Progress != 50 {
		t.Fatalf("stage progress = %d, want 50", writer.events[1].Progress)
	}
}
