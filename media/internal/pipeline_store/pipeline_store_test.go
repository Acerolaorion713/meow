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

	for _, tableName := range []string{"pipelines", "pipeline_stages", "pipeline_events"} {
		var count int
		err := store.db.QueryRow(`SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = ?`, tableName).Scan(&count)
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

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-save", "1111")
	savedPipeline, err := store.SavePipeline(plan)
	if err != nil {
		t.Fatal(err)
	}

	pipeline, err := store.GetPipeline(savedPipeline.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.PipelineID != "pipeline-save" || pipeline.Status != pipeline_model.PIPELINE_STATUS_CREATED {
		t.Fatalf("pipeline=%+v", pipeline)
	}
}

func TestListStages(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-stages", "1111")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}

	stages, err := store.ListStages("pipeline-stages")
	if err != nil {
		t.Fatal(err)
	}
	if len(stages) != 7 {
		t.Fatalf("len(stages) = %d, want 7", len(stages))
	}
}

func TestUpdatePipelineStatus(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-status", "1111")
	_, _ = store.SavePipeline(plan)
	_ = store.UpdatePipelineStatus("pipeline-status", pipeline_model.PIPELINE_STATUS_QUEUED)
	_ = store.UpdatePipelineStatus("pipeline-status", pipeline_model.PIPELINE_STATUS_RUNNING)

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
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-stage-status", "1111")
	_, _ = store.SavePipeline(plan)
	stageID := plan.Stages[0].StageID
	_ = store.UpdateStageStatus(stageID, pipeline_model.STAGE_STATUS_RUNNING)
	_ = store.UpdateStageStatus(stageID, pipeline_model.STAGE_STATUS_SUCCEEDED)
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
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-events", "1111")
	_, _ = store.SavePipeline(plan)
	event := pipeline_model.PipelineEvent{EventID: "event-1", PipelineID: "pipeline-events", EventType: "pipeline_status", Message: string(pipeline_model.PIPELINE_STATUS_CREATED)}
	if err := store.AppendPipelineEvent(event); err != nil {
		t.Fatal(err)
	}
	events, err := store.ListPipelineEvents("pipeline-events")
	if err != nil || len(events) != 1 {
		t.Fatalf("events=%d err=%v", len(events), err)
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

func TestOpenPipelineStoreOnFreshDB(t *testing.T) {
	statePath := filepath.Join(t.TempDir(), "media.db")
	db, err := sql.Open("sqlite", statePath)
	if err != nil {
		t.Fatal(err)
	}
	db.Close()
	store, err := OpenPipelineStore(statePath)
	if err != nil {
		t.Fatal(err)
	}
	_ = store.Close()
}
