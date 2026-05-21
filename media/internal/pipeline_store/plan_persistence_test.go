package pipeline_store

import (
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/pipeline_model"
)

func TestSaveAndGetPipelinePlanPersistsMetadata(t *testing.T) {
	store, err := OpenPipelineStore(filepath.Join(t.TempDir(), "media.db"))
	if err != nil {
		t.Fatal(err)
	}
	defer store.Close()

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-plan-1", "1111")
	plan.SourceObject = pipeline_model.ObjectRef{Bucket: "private", Key: "videos/1111/raw/source.mp4"}
	plan.OutputObject = pipeline_model.ObjectRef{Bucket: "public", Prefix: "videos/1111/"}
	plan.Stages[0].Config = map[string]string{"probe_mode": "quick"}

	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatalf("SavePipeline() error = %v", err)
	}

	restored, err := store.GetPipelinePlan(plan.PipelineID)
	if err != nil {
		t.Fatalf("GetPipelinePlan() error = %v", err)
	}
	if restored.VideoID != plan.VideoID {
		t.Fatalf("restored identity mismatch: %+v", restored)
	}
	if restored.SourceObject.Bucket != "private" || restored.SourceObject.Key != "videos/1111/raw/source.mp4" {
		t.Fatalf("restored source object mismatch: %+v", restored.SourceObject)
	}
	if restored.OutputObject.Bucket != "public" || restored.OutputObject.Prefix != "videos/1111/" {
		t.Fatalf("restored output object mismatch: %+v", restored.OutputObject)
	}
	if restored.Stages[0].Config["probe_mode"] != "quick" {
		t.Fatalf("stage config not persisted: %+v", restored.Stages[0].Config)
	}
}

func TestSaveAndGetPipelinePlanPersistsSubtitleInputs(t *testing.T) {
	store, err := OpenPipelineStore(filepath.Join(t.TempDir(), "media.db"))
	if err != nil {
		t.Fatal(err)
	}
	defer store.Close()

	plan := pipeline_model.NewLocalHlsPipelinePlanWithOptions("pipeline-plan-subtitle-1", "1111", pipeline_model.LocalHlsPipelinePlanOptions{
		SubtitleInputs: []pipeline_model.SubtitleInput{
			{Language: "zh", Bucket: "private", Key: "videos/1111/raw/subtitles/zh.srt", Format: "srt"},
		},
	})
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatalf("SavePipeline() error = %v", err)
	}

	restored, err := store.GetPipelinePlan(plan.PipelineID)
	if err != nil {
		t.Fatalf("GetPipelinePlan() error = %v", err)
	}
	if len(restored.SubtitleInputs) != 1 {
		t.Fatalf("len(restored.SubtitleInputs) = %d, want 1", len(restored.SubtitleInputs))
	}
	if restored.SubtitleInputs[0] != plan.SubtitleInputs[0] {
		t.Fatalf("restored subtitle input mismatch: got=%+v want=%+v", restored.SubtitleInputs[0], plan.SubtitleInputs[0])
	}

	parseSubtitleFound := false
	for _, stage := range restored.Stages {
		if stage.StageID != "pipeline-plan-subtitle-1-parse_subtitle-zh" {
			continue
		}
		parseSubtitleFound = true
		if got := stage.Config["subtitle_language"]; got != "zh" {
			t.Fatalf("parse_subtitle config subtitle_language = %q, want zh", got)
		}
		if _, exists := stage.Config["subtitle_source_path"]; exists {
			t.Fatalf("parse_subtitle config should not contain subtitle_source_path: %+v", stage.Config)
		}
	}
	if !parseSubtitleFound {
		t.Fatal("parse_subtitle-zh stage not found")
	}
}

func TestSaveAndGetPipelinePlanWithoutSubtitleInputs(t *testing.T) {
	store, err := OpenPipelineStore(filepath.Join(t.TempDir(), "media.db"))
	if err != nil {
		t.Fatal(err)
	}
	defer store.Close()

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-plan-no-subtitle-1", "1111")
	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatalf("SavePipeline() error = %v", err)
	}

	restored, err := store.GetPipelinePlan(plan.PipelineID)
	if err != nil {
		t.Fatalf("GetPipelinePlan() error = %v", err)
	}
	if len(restored.SubtitleInputs) != 0 {
		t.Fatalf("len(restored.SubtitleInputs) = %d, want 0", len(restored.SubtitleInputs))
	}
}
