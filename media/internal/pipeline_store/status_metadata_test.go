package pipeline_store

import (
	"database/sql"
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	_ "modernc.org/sqlite"
)

func TestOpenPipelineStoreAddsMissingStatusMetadataColumns(t *testing.T) {
	statePath := filepath.Join(t.TempDir(), "media.db")
	db, err := sql.Open("sqlite", statePath)
	if err != nil {
		t.Fatal(err)
	}
	_, err = db.Exec(`
		CREATE TABLE pipelines (
			pipeline_id TEXT PRIMARY KEY,
			status TEXT NOT NULL,
			created_at TEXT NOT NULL,
			updated_at TEXT NOT NULL
		);
		CREATE TABLE pipeline_stages (
			stage_id TEXT PRIMARY KEY,
			pipeline_id TEXT NOT NULL,
			stage_type TEXT NOT NULL,
			status TEXT NOT NULL,
			depends_on TEXT NOT NULL,
			stage_order INTEGER NOT NULL,
			created_at TEXT NOT NULL,
			updated_at TEXT NOT NULL
		);
		CREATE TABLE pipeline_events (
			event_id TEXT PRIMARY KEY,
			pipeline_id TEXT NOT NULL,
			stage_id TEXT,
			event_type TEXT NOT NULL,
			message TEXT NOT NULL,
			progress INTEGER NOT NULL,
			created_at TEXT NOT NULL
		);
	`)
	if err != nil {
		t.Fatal(err)
	}
	db.Close()

	store, err := OpenPipelineStore(statePath)
	if err != nil {
		t.Fatal(err)
	}
	defer store.Close()

	assertColumnExists(t, store, "pipelines", "started_at")
	assertColumnExists(t, store, "pipelines", "finished_at")
	assertColumnExists(t, store, "pipelines", "error_message")
	assertColumnExists(t, store, "pipeline_stages", "started_at")
	assertColumnExists(t, store, "pipeline_stages", "finished_at")
	assertColumnExists(t, store, "pipeline_stages", "error_message")
	assertColumnExists(t, store, "pipeline_stages", "attempt_count")
}

func TestStageRunningIncrementsAttemptCount(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewMockPipelinePlan("pipeline-attempt")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}

	if err := store.UpdateStageStatus(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	stages, err := store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if stages[0].AttemptCount != 1 {
		t.Fatalf("AttemptCount = %d, want 1", stages[0].AttemptCount)
	}
	if stages[0].StartedAt.IsZero() {
		t.Fatal("StartedAt is zero")
	}
}

func TestStageSuccessWritesFinishedAt(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewMockPipelinePlan("pipeline-finished")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}

	if err := store.UpdateStageStatus(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdateStageStatus(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_SUCCEEDED); err != nil {
		t.Fatal(err)
	}
	stages, err := store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if stages[0].FinishedAt.IsZero() {
		t.Fatal("FinishedAt is zero")
	}
}

func TestStageFailureWritesErrorMessage(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewMockPipelinePlan("pipeline-stage-error")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}

	if err := store.UpdateStageStatus(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdateStageStatusWithError(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_FAILED, "stage failed"); err != nil {
		t.Fatal(err)
	}
	stages, err := store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if stages[0].ErrorMessage != "stage failed" {
		t.Fatalf("ErrorMessage = %q", stages[0].ErrorMessage)
	}
}

func TestPipelineFailureWritesErrorMessage(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewMockPipelinePlan("pipeline-error-message")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}

	if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_QUEUED); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdatePipelineStatus(plan.PipelineID, pipeline_model.PIPELINE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdatePipelineStatusWithError(plan.PipelineID, pipeline_model.PIPELINE_STATUS_FAILED, "pipeline failed"); err != nil {
		t.Fatal(err)
	}

	pipeline, err := store.GetPipeline(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	if pipeline.ErrorMessage != "pipeline failed" {
		t.Fatalf("ErrorMessage = %q", pipeline.ErrorMessage)
	}
}

func TestSkipBlockedStagesMarksDependencyChainSkipped(t *testing.T) {
	store := openTestStore(t)
	defer store.Close()
	plan := pipeline_model.NewMockPipelinePlan("pipeline-skip")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatal(err)
	}

	if err := store.UpdateStageStatus(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_RUNNING); err != nil {
		t.Fatal(err)
	}
	if err := store.UpdateStageStatusWithError(plan.Stages[0].StageID, pipeline_model.STAGE_STATUS_FAILED, "failed"); err != nil {
		t.Fatal(err)
	}
	skipped, err := store.SkipBlockedStages(plan.PipelineID, plan.Stages[0].StageID, "")
	if err != nil {
		t.Fatal(err)
	}
	if len(skipped) != 3 {
		t.Fatalf("len(skipped) = %d, want 3", len(skipped))
	}

	stages, err := store.ListStages(plan.PipelineID)
	if err != nil {
		t.Fatal(err)
	}
	for index := 1; index < len(stages); index++ {
		if stages[index].Status != pipeline_model.STAGE_STATUS_SKIPPED {
			t.Fatalf("stage %d status = %q", index, stages[index].Status)
		}
		if stages[index].ErrorMessage == "" {
			t.Fatalf("stage %d ErrorMessage is empty", index)
		}
	}
}

func assertColumnExists(t *testing.T, store *SQLitePipelineStore, tableName string, columnName string) {
	t.Helper()

	columns, err := store.listColumns(tableName)
	if err != nil {
		t.Fatal(err)
	}
	if !columns[columnName] {
		t.Fatalf("column %s.%s missing", tableName, columnName)
	}
}
