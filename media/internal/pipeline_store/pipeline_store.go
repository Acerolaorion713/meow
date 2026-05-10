package pipeline_store

import (
	"database/sql"
	"encoding/json"
	"fmt"
	"time"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	_ "modernc.org/sqlite"
)

type PipelineStore interface {
	SavePipeline(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error)
	GetPipeline(pipelineID string) (pipeline_model.Pipeline, error)
	ListStages(pipelineID string) ([]pipeline_model.PipelineStage, error)
	UpdatePipelineStatus(pipelineID string, status pipeline_model.PipelineStatus) error
	UpdateStageStatus(stageID string, status pipeline_model.StageStatus) error
	AppendPipelineEvent(event pipeline_model.PipelineEvent) error
	ListPipelineEvents(pipelineID string) ([]pipeline_model.PipelineEvent, error)
	Close() error
}

type SQLitePipelineStore struct {
	db *sql.DB
}

func OpenPipelineStore(statePath string) (*SQLitePipelineStore, error) {
	db, err := sql.Open("sqlite", statePath)
	if err != nil {
		return nil, err
	}

	store := &SQLitePipelineStore{db: db}
	if err := store.createTables(); err != nil {
		db.Close()
		return nil, err
	}

	return store, nil
}

func (s *SQLitePipelineStore) Close() error {
	return s.db.Close()
}

func (s *SQLitePipelineStore) SavePipeline(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error) {
	now := time.Now().UTC()
	pipeline := pipeline_model.Pipeline{
		PipelineID: plan.PipelineID,
		Status:     pipeline_model.PIPELINE_STATUS_CREATED,
		CreatedAt:  now,
		UpdatedAt:  now,
	}

	tx, err := s.db.Begin()
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}
	defer tx.Rollback()

	_, err = tx.Exec(
		`INSERT INTO pipelines (pipeline_id, status, created_at, updated_at) VALUES (?, ?, ?, ?)`,
		pipeline.PipelineID,
		pipeline.Status,
		formatTime(pipeline.CreatedAt),
		formatTime(pipeline.UpdatedAt),
	)
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}

	for index, stage := range plan.Stages {
		dependsOn, err := json.Marshal(stage.DependsOn)
		if err != nil {
			return pipeline_model.Pipeline{}, err
		}

		stageCreatedAt := now
		if !stage.CreatedAt.IsZero() {
			stageCreatedAt = stage.CreatedAt.UTC()
		}
		stageUpdatedAt := now
		if !stage.UpdatedAt.IsZero() {
			stageUpdatedAt = stage.UpdatedAt.UTC()
		}
		stageStatus := stage.Status
		if stageStatus == "" {
			stageStatus = pipeline_model.STAGE_STATUS_PENDING
		}

		_, err = tx.Exec(
			`INSERT INTO pipeline_stages (stage_id, pipeline_id, stage_type, status, depends_on, stage_order, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
			stage.StageID,
			plan.PipelineID,
			stage.Type,
			stageStatus,
			string(dependsOn),
			index,
			formatTime(stageCreatedAt),
			formatTime(stageUpdatedAt),
		)
		if err != nil {
			return pipeline_model.Pipeline{}, err
		}
	}

	if err := tx.Commit(); err != nil {
		return pipeline_model.Pipeline{}, err
	}

	return pipeline, nil
}

func (s *SQLitePipelineStore) GetPipeline(pipelineID string) (pipeline_model.Pipeline, error) {
	row := s.db.QueryRow(
		`SELECT pipeline_id, status, created_at, updated_at FROM pipelines WHERE pipeline_id = ?`,
		pipelineID,
	)

	var pipeline pipeline_model.Pipeline
	var createdAt string
	var updatedAt string
	if err := row.Scan(&pipeline.PipelineID, &pipeline.Status, &createdAt, &updatedAt); err != nil {
		return pipeline_model.Pipeline{}, err
	}

	parsedCreatedAt, err := parseTime(createdAt)
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}
	parsedUpdatedAt, err := parseTime(updatedAt)
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}
	pipeline.CreatedAt = parsedCreatedAt
	pipeline.UpdatedAt = parsedUpdatedAt

	return pipeline, nil
}

func (s *SQLitePipelineStore) ListStages(pipelineID string) ([]pipeline_model.PipelineStage, error) {
	rows, err := s.db.Query(
		`SELECT stage_id, pipeline_id, stage_type, status, depends_on, created_at, updated_at
		 FROM pipeline_stages
		 WHERE pipeline_id = ?
		 ORDER BY stage_order`,
		pipelineID,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var stages []pipeline_model.PipelineStage
	for rows.Next() {
		stage, err := scanStage(rows)
		if err != nil {
			return nil, err
		}
		stages = append(stages, stage)
	}
	if err := rows.Err(); err != nil {
		return nil, err
	}

	return stages, nil
}

func (s *SQLitePipelineStore) UpdatePipelineStatus(pipelineID string, status pipeline_model.PipelineStatus) error {
	result, err := s.db.Exec(
		`UPDATE pipelines SET status = ?, updated_at = ? WHERE pipeline_id = ?`,
		status,
		formatTime(time.Now().UTC()),
		pipelineID,
	)
	if err != nil {
		return err
	}
	return requireAffectedRow(result, "pipeline", pipelineID)
}

func (s *SQLitePipelineStore) UpdateStageStatus(stageID string, status pipeline_model.StageStatus) error {
	result, err := s.db.Exec(
		`UPDATE pipeline_stages SET status = ?, updated_at = ? WHERE stage_id = ?`,
		status,
		formatTime(time.Now().UTC()),
		stageID,
	)
	if err != nil {
		return err
	}
	return requireAffectedRow(result, "stage", stageID)
}

func (s *SQLitePipelineStore) AppendPipelineEvent(event pipeline_model.PipelineEvent) error {
	createdAt := event.CreatedAt
	if createdAt.IsZero() {
		createdAt = time.Now().UTC()
	}

	var stageID any
	if event.StageID != "" {
		stageID = event.StageID
	}

	_, err := s.db.Exec(
		`INSERT INTO pipeline_events (event_id, pipeline_id, stage_id, event_type, message, progress, created_at)
		 VALUES (?, ?, ?, ?, ?, ?, ?)`,
		event.EventID,
		event.PipelineID,
		stageID,
		event.EventType,
		event.Message,
		event.Progress,
		formatTime(createdAt),
	)
	return err
}

func (s *SQLitePipelineStore) ListPipelineEvents(pipelineID string) ([]pipeline_model.PipelineEvent, error) {
	rows, err := s.db.Query(
		`SELECT event_id, pipeline_id, stage_id, event_type, message, progress, created_at
		 FROM pipeline_events
		 WHERE pipeline_id = ?
		 ORDER BY created_at, event_id`,
		pipelineID,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var events []pipeline_model.PipelineEvent
	for rows.Next() {
		var event pipeline_model.PipelineEvent
		var createdAt string
		var stageID sql.NullString
		if err := rows.Scan(
			&event.EventID,
			&event.PipelineID,
			&stageID,
			&event.EventType,
			&event.Message,
			&event.Progress,
			&createdAt,
		); err != nil {
			return nil, err
		}

		if stageID.Valid {
			event.StageID = stageID.String
		}

		parsedCreatedAt, err := parseTime(createdAt)
		if err != nil {
			return nil, err
		}
		event.CreatedAt = parsedCreatedAt
		events = append(events, event)
	}
	if err := rows.Err(); err != nil {
		return nil, err
	}

	return events, nil
}

func (s *SQLitePipelineStore) createTables() error {
	_, err := s.db.Exec(`
		CREATE TABLE IF NOT EXISTS pipelines (
			pipeline_id TEXT PRIMARY KEY,
			status TEXT NOT NULL,
			created_at TEXT NOT NULL,
			updated_at TEXT NOT NULL
		);

		CREATE TABLE IF NOT EXISTS pipeline_stages (
			stage_id TEXT PRIMARY KEY,
			pipeline_id TEXT NOT NULL,
			stage_type TEXT NOT NULL,
			status TEXT NOT NULL,
			depends_on TEXT NOT NULL,
			stage_order INTEGER NOT NULL,
			created_at TEXT NOT NULL,
			updated_at TEXT NOT NULL,
			FOREIGN KEY (pipeline_id) REFERENCES pipelines(pipeline_id)
		);

		CREATE TABLE IF NOT EXISTS pipeline_events (
			event_id TEXT PRIMARY KEY,
			pipeline_id TEXT NOT NULL,
			stage_id TEXT,
			event_type TEXT NOT NULL,
			message TEXT NOT NULL,
			progress INTEGER NOT NULL,
			created_at TEXT NOT NULL,
			FOREIGN KEY (pipeline_id) REFERENCES pipelines(pipeline_id)
		);
	`)
	return err
}

func scanStage(rows *sql.Rows) (pipeline_model.PipelineStage, error) {
	var stage pipeline_model.PipelineStage
	var dependsOn string
	var createdAt string
	var updatedAt string
	if err := rows.Scan(
		&stage.StageID,
		&stage.PipelineID,
		&stage.Type,
		&stage.Status,
		&dependsOn,
		&createdAt,
		&updatedAt,
	); err != nil {
		return pipeline_model.PipelineStage{}, err
	}

	if err := json.Unmarshal([]byte(dependsOn), &stage.DependsOn); err != nil {
		return pipeline_model.PipelineStage{}, err
	}

	parsedCreatedAt, err := parseTime(createdAt)
	if err != nil {
		return pipeline_model.PipelineStage{}, err
	}
	parsedUpdatedAt, err := parseTime(updatedAt)
	if err != nil {
		return pipeline_model.PipelineStage{}, err
	}
	stage.CreatedAt = parsedCreatedAt
	stage.UpdatedAt = parsedUpdatedAt

	return stage, nil
}

func requireAffectedRow(result sql.Result, entityName string, entityID string) error {
	rowsAffected, err := result.RowsAffected()
	if err != nil {
		return err
	}
	if rowsAffected == 0 {
		return fmt.Errorf("%s %q not found", entityName, entityID)
	}
	return nil
}

func formatTime(value time.Time) string {
	return value.UTC().Format(time.RFC3339Nano)
}

func parseTime(value string) (time.Time, error) {
	return time.Parse(time.RFC3339Nano, value)
}
