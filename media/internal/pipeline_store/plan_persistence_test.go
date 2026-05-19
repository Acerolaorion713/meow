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

	plan := pipeline_model.NewLocalHlsPipelinePlan("pipeline-plan-1", "video_001", "v1")
	plan.SourceObject = pipeline_model.ObjectRef{Bucket: "source-bucket", Key: "videos/video_001/source.mp4"}
	plan.OutputObject = pipeline_model.ObjectRef{Bucket: "output-bucket", Prefix: "videos/video_001/media/v1/"}
	plan.Stages[0].Config = map[string]string{"probe_mode": "quick"}

	if _, err := store.SavePipeline(plan); err != nil {
		t.Fatalf("SavePipeline() error = %v", err)
	}

	restored, err := store.GetPipelinePlan(plan.PipelineID)
	if err != nil {
		t.Fatalf("GetPipelinePlan() error = %v", err)
	}
	if restored.VideoID != plan.VideoID || restored.MediaVersion != plan.MediaVersion {
		t.Fatalf("restored identity mismatch: %+v", restored)
	}
	if restored.SourceObject.Bucket != "source-bucket" || restored.SourceObject.Key != "videos/video_001/source.mp4" {
		t.Fatalf("restored source object mismatch: %+v", restored.SourceObject)
	}
	if restored.OutputObject.Bucket != "output-bucket" || restored.OutputObject.Prefix != "videos/video_001/media/v1/" {
		t.Fatalf("restored output object mismatch: %+v", restored.OutputObject)
	}
	if restored.Stages[0].Config["probe_mode"] != "quick" {
		t.Fatalf("stage config not persisted: %+v", restored.Stages[0].Config)
	}
}
