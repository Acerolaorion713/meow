package stage_executor

import "github.com/Aromatic05/Meow/media/internal/pipeline_model"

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
