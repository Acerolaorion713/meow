package stage_executor

import (
	"context"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

type memoryStageStore struct {
	statusByStageID map[string]pipeline_model.StageStatus
}

func (s *memoryStageStore) UpdateStageStatus(stageID string, status pipeline_model.StageStatus) error {
	s.statusByStageID[stageID] = status
	return nil
}

type memoryStageReporter struct {
	statuses []pipeline_model.StageStatus
	messages []string
}

func (r *memoryStageReporter) ReportStageStatus(pipelineID string, stageID string, status pipeline_model.StageStatus) error {
	r.statuses = append(r.statuses, status)
	return nil
}

func (r *memoryStageReporter) ReportStageProgress(pipelineID string, stageID string, progress int, message string) error {
	return nil
}

func (r *memoryStageReporter) ReportStageMessage(pipelineID string, stageID string, message string) error {
	r.messages = append(r.messages, message)
	return nil
}

func TestMockStageExecutorFailurePath(t *testing.T) {
	plan := pipeline_model.NewMockPipelinePlan("pipeline-executor")
	stage := plan.Stages[1]
	store := &memoryStageStore{statusByStageID: map[string]pipeline_model.StageStatus{}}
	reporter := &memoryStageReporter{}
	executor := NewMockStageExecutor(store, reporter, MockStageExecutorConfig{
		FailStageType: pipeline_model.STAGE_TYPE_TRANSCODE_HLS,
	})

	if err := executor.RunStage(context.Background(), stage); err != nil {
		t.Fatal(err)
	}

	if store.statusByStageID[stage.StageID] != pipeline_model.STAGE_STATUS_FAILED {
		t.Fatalf("stage status = %q", store.statusByStageID[stage.StageID])
	}
	if reporter.statuses[len(reporter.statuses)-1] != pipeline_model.STAGE_STATUS_FAILED {
		t.Fatalf("last reported status = %q", reporter.statuses[len(reporter.statuses)-1])
	}
	if len(reporter.messages) != 1 {
		t.Fatalf("len(messages) = %d, want 1", len(reporter.messages))
	}
}
