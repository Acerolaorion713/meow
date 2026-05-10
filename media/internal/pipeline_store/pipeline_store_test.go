package pipeline_store

import (
	"database/sql"
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	_ "modernc.org/sqlite"
)

func TestOpenPipelineStoreCreatesTables(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()

	db, err := sql.Open("sqlite", filepath.Join(t.TempDir(), "unused.db"))
	if err != nil {
		t.Fatal(err)
	}
	db.Close()

	for _, tableName := range []string{"pipelines", "pipeline_stages", "pipeline_events"} {
		var count int
		err := store.db.QueryRow(
			`SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = ?`,
			tableName,
		).Scan(&count)
		if err != nil {
			t.Fatal(err)
		}
		if count != 1 {
			t.Fatalf("table %s count = %d, want 1", tableName, count)
		}
	}
}

func TestSavePipelineAndGetPipeline(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewMockPipelinePlan("pipeline-save")
	savedPipeline, err := store.SavePipeline(plan)
	if err != nil {
		t.Fatal(err)
	}

	pipeline, err := store.GetPipeline(savedPipeline.PipelineID)
	if err != nil {
		t.Fatal(err)
	}

	if pipeline.PipelineID != "pipeline-save" {
		t.Fatalf("PipelineID = %q", pipeline.PipelineID)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_CREATED {
		t.Fatalf("Status = %q", pipeline.Status)
	}
}

func TestListStages(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewMockPipelinePlan("pipeline-stages")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}

	stages, err := store.ListStages("pipeline-stages")
	if err != nil {
		t.Fatal(err)
	}

	if len(stages) != 4 {
		t.Fatalf("len(stages) = %d, want 4", len(stages))
	}
	if stages[1].DependsOn[0] != stages[0].StageID {
		t.Fatalf("second stage dependency = %q, want %q", stages[1].DependsOn[0], stages[0].StageID)
	}
}

func TestUpdatePipelineStatus(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewMockPipelinePlan("pipeline-status")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}

	if err := store.UpdatePipelineStatus("pipeline-status", pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdatePipelineStatus("pipeline-status", pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}

	pipeline, err := store.GetPipeline("pipeline-status")
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.Status != pipeline_model.PIPELINE_STATUS_RUNNING {
		t.Fatalf("Status = %q", pipeline.Status)
	}
}

func TestUpdateStageStatus(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewMockPipelinePlan("pipeline-stage-status")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}

	stageID := plan.Stages[0].StageID
	if err := store.UpdateStageStatus(stageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdateStageStatus(stageID, pipeline_model.STAGE_STATUS_SUCCEEDED); err != nil {
		t.Fatal(err)
	}

	stages, err := store.ListStages("pipeline-stage-status")
	if err != nil {
		t.Fatal(err)
	}
	if stages[0].Status != pipeline_model.STAGE_STATUS_SUCCEEDED {
		t.Fatalf("Status = %q", stages[0].Status)
	}
}

func TestAppendPipelineEventAndListPipelineEvents(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewMockPipelinePlan("pipeline-events")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}

	event := pipeline_model.PipelineEvent{
		EventID:    "event-1",
		PipelineID: "pipeline-events",
		EventType:  "pipeline_status",
		Message:    string(pipeline_model.PIPELINE_STATUS_CREATED),
		Progress:   0,
	}
	if err := store.AppendPipelineEvent(event); err != nil {
		t.Fatal(err)
	}

	events, err := store.ListPipelineEvents("pipeline-events")
	if err != nil {
		t.Fatal(err)
	}
	if len(events) != 1 {
		t.Fatalf("len(events) = %d, want 1", len(events))
	}
	if events[0].StageID != "" {
		t.Fatalf("StageID = %q, want empty", events[0].StageID)
	}
}

func openTestStore(t *testing.T) *SQLitePipelineStore {
	t.Helper()

	store, err := OpenPipelineStore(filepath.Join(t.TempDir(), "media.db"))
	if err != nil {
		t.Fatal(err)
	}
	return store
}
