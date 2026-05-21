package pipeline_store

import (
	"database/sql"
	"encoding/json"
	"fmt"
	"strings"
	"time"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
	_ "modernc.org/sqlite"
)

type PipelineStore interface {
	SavePipeline(plan pipeline_model.PipelinePlan) (pipeline_model.Pipeline, error)
	GetPipelinePlan(pipelineID string) (pipeline_model.PipelinePlan, error)
	GetPipeline(pipelineID string) (pipeline_model.Pipeline, error)
	ListPipelinesByStatus(status pipeline_model.PipelineStatus) ([]pipeline_model.Pipeline, error)
	ListStages(pipelineID string) ([]pipeline_model.PipelineStage, error)
	ListStagesByStatus(status pipeline_model.StageStatus) ([]pipeline_model.PipelineStage, error)
	UpdatePipelineStatus(pipelineID string, status pipeline_model.PipelineStatus) error
	UpdatePipelineStatusWithError(pipelineID string, status pipeline_model.PipelineStatus, errorMessage string) error
	UpdateStageStatus(stageID string, status pipeline_model.StageStatus) error
	UpdateStageStatusWithError(stageID string, status pipeline_model.StageStatus, errorMessage string) error
	MarkPendingStagesCanceled(pipelineID string) error
	MarkRunningStageCanceled(pipelineID string) error
	SkipBlockedStages(pipelineID string, failedOrSkippedStageID string, errorMessage string) ([]pipeline_model.PipelineStage, error)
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
	if err := store.ensureSchemaColumns(); err != nil {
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

	sourceObjectJSON, err := marshalJSON(plan.SourceObject)
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}
	outputObjectJSON, err := marshalJSON(plan.OutputObject)
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}
	subtitleInputs := plan.SubtitleInputs
	if subtitleInputs == nil {
		subtitleInputs = make([]pipeline_model.SubtitleInput, 0)
	}
	subtitleInputsJSON, err := marshalJSON(subtitleInputs)
	if err != nil {
		return pipeline_model.Pipeline{}, err
	}

	_, err = tx.Exec(
		`INSERT INTO pipelines (pipeline_id, status, video_id, source_object, output_object, subtitle_inputs, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
		pipeline.PipelineID,
		pipeline.Status,
		plan.VideoID,
		sourceObjectJSON,
		outputObjectJSON,
		subtitleInputsJSON,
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
		stageConfigJSON, err := marshalJSON(stage.Config)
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
			`INSERT INTO pipeline_stages (stage_id, pipeline_id, stage_type, status, depends_on, config, stage_order, created_at, updated_at, attempt_count) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
			stage.StageID,
			plan.PipelineID,
			stage.Type,
			stageStatus,
			string(dependsOn),
			stageConfigJSON,
			index,
			formatTime(stageCreatedAt),
			formatTime(stageUpdatedAt),
			stage.AttemptCount,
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

func (s *SQLitePipelineStore) GetPipelinePlan(pipelineID string) (pipeline_model.PipelinePlan, error) {
	row := s.db.QueryRow(
		`SELECT pipeline_id, video_id, source_object, output_object, subtitle_inputs
		 FROM pipelines
		 WHERE pipeline_id = ?`,
		pipelineID,
	)

	var plan pipeline_model.PipelinePlan
	var sourceObjectJSON string
	var outputObjectJSON string
	var subtitleInputsJSON string
	if err := row.Scan(
		&plan.PipelineID,
		&plan.VideoID,
		&sourceObjectJSON,
		&outputObjectJSON,
		&subtitleInputsJSON,
	); err != nil {
		return pipeline_model.PipelinePlan{}, err
	}

	if err := json.Unmarshal([]byte(sourceObjectJSON), &plan.SourceObject); err != nil {
		return pipeline_model.PipelinePlan{}, err
	}
	if err := json.Unmarshal([]byte(outputObjectJSON), &plan.OutputObject); err != nil {
		return pipeline_model.PipelinePlan{}, err
	}
	if subtitleInputsJSON == "" {
		subtitleInputsJSON = "[]"
	}
	if err := json.Unmarshal([]byte(subtitleInputsJSON), &plan.SubtitleInputs); err != nil {
		return pipeline_model.PipelinePlan{}, err
	}
	if plan.SubtitleInputs == nil {
		plan.SubtitleInputs = []pipeline_model.SubtitleInput{}
	}

	stages, err := s.ListStages(pipelineID)
	if err != nil {
		return pipeline_model.PipelinePlan{}, err
	}
	plan.Stages = stages
	return plan, nil
}

func (s *SQLitePipelineStore) GetPipeline(pipelineID string) (pipeline_model.Pipeline, error) {
	row := s.db.QueryRow(
		`SELECT pipeline_id, status, error_message, created_at, updated_at, started_at, finished_at FROM pipelines WHERE pipeline_id = ?`,
		pipelineID,
	)
	return scanPipeline(row)
}

func (s *SQLitePipelineStore) ListPipelinesByStatus(status pipeline_model.PipelineStatus) ([]pipeline_model.Pipeline, error) {
	rows, err := s.db.Query(
		`SELECT pipeline_id, status, error_message, created_at, updated_at, started_at, finished_at
		 FROM pipelines
		 WHERE status = ?
		 ORDER BY created_at, pipeline_id`,
		status,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	var pipelines []pipeline_model.Pipeline
	for rows.Next() {
		pipeline, err := scanPipeline(rows)
		if err != nil {
			return nil, err
		}
		pipelines = append(pipelines, pipeline)
	}
	return pipelines, rows.Err()
}

func (s *SQLitePipelineStore) ListStages(pipelineID string) ([]pipeline_model.PipelineStage, error) {
	rows, err := s.db.Query(
		`SELECT stage_id, pipeline_id, stage_type, status, depends_on, config, error_message, attempt_count, created_at, updated_at, started_at, finished_at
		 FROM pipeline_stages
		 WHERE pipeline_id = ?
		 ORDER BY stage_order`,
		pipelineID,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	return scanStages(rows)
}

func (s *SQLitePipelineStore) ListStagesByStatus(status pipeline_model.StageStatus) ([]pipeline_model.PipelineStage, error) {
	rows, err := s.db.Query(
		`SELECT stage_id, pipeline_id, stage_type, status, depends_on, config, error_message, attempt_count, created_at, updated_at, started_at, finished_at
		 FROM pipeline_stages
		 WHERE status = ?
		 ORDER BY pipeline_id, stage_order`,
		status,
	)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	return scanStages(rows)
}

func (s *SQLitePipelineStore) UpdatePipelineStatus(pipelineID string, status pipeline_model.PipelineStatus) error {
	return s.UpdatePipelineStatusWithError(pipelineID, status, "")
}

func (s *SQLitePipelineStore) UpdatePipelineStatusWithError(pipelineID string, status pipeline_model.PipelineStatus, errorMessage string) error {
	current, err := s.GetPipeline(pipelineID)
	if err != nil {
		return err
	}
	if current.Status == status {
		return nil
	}
	if !pipeline_model.CanTransitionPipelineStatus(current.Status, status) {
		return fmt.Errorf("invalid pipeline status transition %s -> %s", current.Status, status)
	}

	now := time.Now().UTC()
	startedAt := nullableTime(current.StartedAt)
	finishedAt := nullableTime(current.FinishedAt)
	if status == pipeline_model.PIPELINE_STATUS_RUNNING && current.StartedAt.IsZero() {
		startedAt = formatTime(now)
	}
	if pipeline_model.IsTerminalPipelineStatus(status) && current.FinishedAt.IsZero() {
		finishedAt = formatTime(now)
	}
	result, err := s.db.Exec(
		`UPDATE pipelines
		 SET status = ?, updated_at = ?, started_at = ?, finished_at = ?, error_message = ?
		 WHERE pipeline_id = ?`,
		status,
		formatTime(now),
		startedAt,
		finishedAt,
		nullableString(errorMessage),
		pipelineID,
	)
	if err != nil {
		return err
	}
	return requireAffectedRow(result, "pipeline", pipelineID)
}

func (s *SQLitePipelineStore) UpdateStageStatus(stageID string, status pipeline_model.StageStatus) error {
	return s.UpdateStageStatusWithError(stageID, status, "")
}

func (s *SQLitePipelineStore) UpdateStageStatusWithError(stageID string, status pipeline_model.StageStatus, errorMessage string) error {
	current, err := s.getStage(stageID)
	if err != nil {
		return err
	}
	if current.Status == status {
		return nil
	}
	if !pipeline_model.CanTransitionStageStatus(current.Status, status) {
		return fmt.Errorf("invalid stage status transition %s -> %s", current.Status, status)
	}

	now := time.Now().UTC()
	startedAt := nullableTime(current.StartedAt)
	finishedAt := nullableTime(current.FinishedAt)
	attemptCount := current.AttemptCount
	if status == pipeline_model.STAGE_STATUS_RUNNING {
		startedAt = formatTime(now)
		attemptCount++
	}
	if pipeline_model.IsTerminalStageStatus(status) && current.FinishedAt.IsZero() {
		finishedAt = formatTime(now)
	}

	result, err := s.db.Exec(
		`UPDATE pipeline_stages
		 SET status = ?, updated_at = ?, started_at = ?, finished_at = ?, error_message = ?, attempt_count = ?
		 WHERE stage_id = ?`,
		status,
		formatTime(now),
		startedAt,
		finishedAt,
		nullableString(errorMessage),
		attemptCount,
		stageID,
	)
	if err != nil {
		return err
	}
	return requireAffectedRow(result, "stage", stageID)
}

func (s *SQLitePipelineStore) MarkPendingStagesCanceled(pipelineID string) error {
	stages, err := s.ListStages(pipelineID)
	if err != nil {
		return err
	}
	for _, stage := range stages {
		if stage.Status != pipeline_model.STAGE_STATUS_PENDING {
			continue
		}
		if err := s.UpdateStageStatusWithError(stage.StageID, pipeline_model.STAGE_STATUS_CANCELED, "stage canceled"); err != nil {
			return err
		}
	}
	return nil
}

func (s *SQLitePipelineStore) MarkRunningStageCanceled(pipelineID string) error {
	stages, err := s.ListStages(pipelineID)
	if err != nil {
		return err
	}
	for _, stage := range stages {
		if stage.Status != pipeline_model.STAGE_STATUS_RUNNING {
			continue
		}
		if err := s.UpdateStageStatusWithError(stage.StageID, pipeline_model.STAGE_STATUS_CANCELED, "stage canceled"); err != nil {
			return err
		}
	}
	return nil
}

func (s *SQLitePipelineStore) SkipBlockedStages(pipelineID string, failedOrSkippedStageID string, errorMessage string) ([]pipeline_model.PipelineStage, error) {
	var skippedStages []pipeline_model.PipelineStage
	for {
		stages, err := s.ListStages(pipelineID)
		if err != nil {
			return nil, err
		}
		blockedIDs := blockedPendingStageIDs(stages, failedOrSkippedStageID)
		if len(blockedIDs) == 0 {
			return skippedStages, nil
		}
		for _, stageID := range blockedIDs {
			message := errorMessage
			if message == "" {
				message = "skipped because dependency failed: " + failedOrSkippedStageID
			}
			if err := s.UpdateStageStatusWithError(stageID, pipeline_model.STAGE_STATUS_SKIPPED, message); err != nil {
				return nil, err
			}
			stage, err := s.getStage(stageID)
			if err != nil {
				return nil, err
			}
			skippedStages = append(skippedStages, stage)
		}
	}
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
			video_id TEXT NOT NULL DEFAULT '',
			source_object TEXT NOT NULL DEFAULT '{}',
			output_object TEXT NOT NULL DEFAULT '{}',
			subtitle_inputs TEXT NOT NULL DEFAULT '[]',
			created_at TEXT NOT NULL,
			updated_at TEXT NOT NULL,
			started_at TEXT,
			finished_at TEXT,
			error_message TEXT
		);

		CREATE TABLE IF NOT EXISTS pipeline_stages (
			stage_id TEXT PRIMARY KEY,
			pipeline_id TEXT NOT NULL,
			stage_type TEXT NOT NULL,
			status TEXT NOT NULL,
			depends_on TEXT NOT NULL,
			config TEXT NOT NULL DEFAULT '{}',
			stage_order INTEGER NOT NULL,
			created_at TEXT NOT NULL,
			updated_at TEXT NOT NULL,
			started_at TEXT,
			finished_at TEXT,
			error_message TEXT,
			attempt_count INTEGER NOT NULL DEFAULT 0,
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

func (s *SQLitePipelineStore) ensureSchemaColumns() error {
	pipelineColumns := map[string]string{
		"video_id":        "TEXT NOT NULL DEFAULT ''",
		"source_object":   "TEXT NOT NULL DEFAULT '{}'",
		"output_object":   "TEXT NOT NULL DEFAULT '{}'",
		"subtitle_inputs": "TEXT NOT NULL DEFAULT '[]'",
		"started_at":      "TEXT",
		"finished_at":     "TEXT",
		"error_message":   "TEXT",
	}
	stageColumns := map[string]string{
		"config":        "TEXT NOT NULL DEFAULT '{}'",
		"started_at":    "TEXT",
		"finished_at":   "TEXT",
		"error_message": "TEXT",
		"attempt_count": "INTEGER NOT NULL DEFAULT 0",
	}

	if err := s.ensureColumns("pipelines", pipelineColumns); err != nil {
		return err
	}
	return s.ensureColumns("pipeline_stages", stageColumns)
}

func (s *SQLitePipelineStore) ensureColumns(tableName string, columns map[string]string) error {
	existingColumns, err := s.listColumns(tableName)
	if err != nil {
		return err
	}
	for columnName, columnType := range columns {
		if existingColumns[columnName] {
			continue
		}
		query := fmt.Sprintf("ALTER TABLE %s ADD COLUMN %s %s", tableName, columnName, columnType)
		if _, err := s.db.Exec(query); err != nil {
			if strings.Contains(strings.ToLower(err.Error()), "duplicate column") {
				continue
			}
			return err
		}
	}
	return nil
}

func (s *SQLitePipelineStore) listColumns(tableName string) (map[string]bool, error) {
	rows, err := s.db.Query("PRAGMA table_info(" + tableName + ")")
	if err != nil {
		return nil, err
	}
	defer rows.Close()

	columns := map[string]bool{}
	for rows.Next() {
		var cid int
		var name string
		var columnType string
		var notNull int
		var defaultValue sql.NullString
		var primaryKey int
		if err := rows.Scan(&cid, &name, &columnType, &notNull, &defaultValue, &primaryKey); err != nil {
			return nil, err
		}
		columns[name] = true
	}
	return columns, rows.Err()
}

func (s *SQLitePipelineStore) getStage(stageID string) (pipeline_model.PipelineStage, error) {
	row := s.db.QueryRow(
		`SELECT stage_id, pipeline_id, stage_type, status, depends_on, config, error_message, attempt_count, created_at, updated_at, started_at, finished_at
		 FROM pipeline_stages
		 WHERE stage_id = ?`,
		stageID,
	)
	return scanStage(row)
}

func scanPipelines(rows *sql.Rows) ([]pipeline_model.Pipeline, error) {
	var pipelines []pipeline_model.Pipeline
	for rows.Next() {
		pipeline, err := scanPipeline(rows)
		if err != nil {
			return nil, err
		}
		pipelines = append(pipelines, pipeline)
	}
	return pipelines, rows.Err()
}

func scanPipeline(scanner interface {
	Scan(dest ...any) error
}) (pipeline_model.Pipeline, error) {
	var pipeline pipeline_model.Pipeline
	var errorMessage sql.NullString
	var createdAt string
	var updatedAt string
	var startedAt sql.NullString
	var finishedAt sql.NullString
	if err := scanner.Scan(
		&pipeline.PipelineID,
		&pipeline.Status,
		&errorMessage,
		&createdAt,
		&updatedAt,
		&startedAt,
		&finishedAt,
	); err != nil {
		return pipeline_model.Pipeline{}, err
	}
	if errorMessage.Valid {
		pipeline.ErrorMessage = errorMessage.String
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
	if startedAt.Valid {
		pipeline.StartedAt, err = parseTime(startedAt.String)
		if err != nil {
			return pipeline_model.Pipeline{}, err
		}
	}
	if finishedAt.Valid {
		pipeline.FinishedAt, err = parseTime(finishedAt.String)
		if err != nil {
			return pipeline_model.Pipeline{}, err
		}
	}
	return pipeline, nil
}

func scanStages(rows *sql.Rows) ([]pipeline_model.PipelineStage, error) {
	var stages []pipeline_model.PipelineStage
	for rows.Next() {
		stage, err := scanStage(rows)
		if err != nil {
			return nil, err
		}
		stages = append(stages, stage)
	}
	return stages, rows.Err()
}

func scanStage(scanner interface {
	Scan(dest ...any) error
}) (pipeline_model.PipelineStage, error) {
	var stage pipeline_model.PipelineStage
	var dependsOn string
	var configJSON string
	var errorMessage sql.NullString
	var createdAt string
	var updatedAt string
	var startedAt sql.NullString
	var finishedAt sql.NullString
	if err := scanner.Scan(
		&stage.StageID,
		&stage.PipelineID,
		&stage.Type,
		&stage.Status,
		&dependsOn,
		&configJSON,
		&errorMessage,
		&stage.AttemptCount,
		&createdAt,
		&updatedAt,
		&startedAt,
		&finishedAt,
	); err != nil {
		return pipeline_model.PipelineStage{}, err
	}

	if err := json.Unmarshal([]byte(dependsOn), &stage.DependsOn); err != nil {
		return pipeline_model.PipelineStage{}, err
	}
	if err := json.Unmarshal([]byte(configJSON), &stage.Config); err != nil {
		return pipeline_model.PipelineStage{}, err
	}
	if stage.Config == nil {
		stage.Config = map[string]string{}
	}
	if errorMessage.Valid {
		stage.ErrorMessage = errorMessage.String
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
	if startedAt.Valid {
		stage.StartedAt, err = parseTime(startedAt.String)
		if err != nil {
			return pipeline_model.PipelineStage{}, err
		}
	}
	if finishedAt.Valid {
		stage.FinishedAt, err = parseTime(finishedAt.String)
		if err != nil {
			return pipeline_model.PipelineStage{}, err
		}
	}

	return stage, nil
}

func blockedPendingStageIDs(stages []pipeline_model.PipelineStage, failedOrSkippedStageID string) []string {
	blockingIDs := map[string]bool{failedOrSkippedStageID: true}
	for _, stage := range stages {
		if stage.Status == pipeline_model.STAGE_STATUS_FAILED || stage.Status == pipeline_model.STAGE_STATUS_SKIPPED {
			blockingIDs[stage.StageID] = true
		}
	}

	var blockedIDs []string
	for _, stage := range stages {
		if stage.Status != pipeline_model.STAGE_STATUS_PENDING {
			continue
		}
		for _, dependencyID := range stage.DependsOn {
			if blockingIDs[dependencyID] {
				blockedIDs = append(blockedIDs, stage.StageID)
				break
			}
		}
	}
	return blockedIDs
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

func nullableTime(value time.Time) any {
	if value.IsZero() {
		return nil
	}
	return formatTime(value)
}

func nullableString(value string) any {
	if value == "" {
		return nil
	}
	return value
}

func formatTime(value time.Time) string {
	return value.UTC().Format(time.RFC3339Nano)
}

func parseTime(value string) (time.Time, error) {
	return time.Parse(time.RFC3339Nano, value)
}

func marshalJSON(value any) (string, error) {
	data, err := json.Marshal(value)
	if err != nil {
		return "", err
	}
	return string(data), nil
}
