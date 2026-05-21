package stage_scheduler

import "github.com/Aromatic05/Meow/media/internal/pipeline_model"

type StageScheduler interface {
	FindRunnableStages(stages []pipeline_model.PipelineStage) []pipeline_model.PipelineStage
	HasFailedStage(stages []pipeline_model.PipelineStage) bool
	AllStagesSucceeded(stages []pipeline_model.PipelineStage) bool
}

type DependencyStageScheduler struct{}

func NewStageScheduler() *DependencyStageScheduler {
	return &DependencyStageScheduler{}
}

func (s *DependencyStageScheduler) FindRunnableStages(stages []pipeline_model.PipelineStage) []pipeline_model.PipelineStage {
	stageByID := map[string]pipeline_model.PipelineStage{}
	for _, stage := range stages {
		stageByID[stage.StageID] = stage
	}

	var runnableStages []pipeline_model.PipelineStage
	for _, stage := range stages {
		if stage.Status != pipeline_model.STAGE_STATUS_PENDING {
			continue
		}
		if dependenciesSucceeded(stage, stageByID) {
			runnableStages = append(runnableStages, stage)
		}
	}

	return runnableStages
}

func (s *DependencyStageScheduler) HasFailedStage(stages []pipeline_model.PipelineStage) bool {
	for _, stage := range stages {
		if stage.Status == pipeline_model.STAGE_STATUS_FAILED {
			return true
		}
	}
	return false
}

func (s *DependencyStageScheduler) AllStagesSucceeded(stages []pipeline_model.PipelineStage) bool {
	if len(stages) == 0 {
		return false
	}
	for _, stage := range stages {
		if stage.Status != pipeline_model.STAGE_STATUS_SUCCEEDED {
			return false
		}
	}
	return true
}

func dependenciesSucceeded(stage pipeline_model.PipelineStage, stageByID map[string]pipeline_model.PipelineStage) bool {
	for _, dependencyID := range stage.DependsOn {
		dependency, exists := stageByID[dependencyID]
		if !exists {
			return false
		}
		if dependency.Status != pipeline_model.STAGE_STATUS_SUCCEEDED {
			return false
		}
	}
	return true
}
