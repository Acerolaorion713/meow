package main

import (
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/Aromatic05/Meow/media/internal/media_storage"
	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

func TestBuildLocalHlsExecutorConfigInjectsPlanAndStorage(t *testing.T) {
	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-dev-1", "1111")
	storageConfig := config.StorageConfig{
		InputsPath:     filepath.Join(t.TempDir(), "inputs"),
		WorkspacesPath: filepath.Join(t.TempDir(), "workspaces"),
		ObjectsPath:    filepath.Join(t.TempDir(), "objects"),
	}
	paths := media_storage.NewMediaWorkspacePaths(storageConfig, plan.PipelineID, plan.VideoID)
	storage := media_storage.NewLocalMediaStorage(storageConfig)

	executorConfig := buildLocalHlsExecutorConfig(plan, paths, storage, nil)

	if executorConfig.Plan.PipelineID == "" {
		t.Fatal("executor config plan is empty")
	}
	if executorConfig.Storage == nil {
		t.Fatal("executor config storage is nil")
	}
	if executorConfig.Paths.WorkspacePath == "" {
		t.Fatal("executor config paths are empty")
	}
	if executorConfig.Ffprobe == nil || executorConfig.Ffmpeg == nil || executorConfig.SubtitleParser == nil {
		t.Fatal("executor config ffmpeg components are not fully injected")
	}
}
