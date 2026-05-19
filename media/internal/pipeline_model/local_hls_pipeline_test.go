package pipeline_model

import "testing"

func TestNewLocalHlsPipelinePlanUsesFixedStageOrder(t *testing.T) {
	plan := NewLocalHlsPipelinePlan("pipeline-local", "video_001", "v1")
	if plan.MediaVersion != "v1" {
		t.Fatalf("plan.MediaVersion = %q, want v1", plan.MediaVersion)
	}
	if plan.SourceObject.Bucket == "" || plan.SourceObject.Key == "" {
		t.Fatalf("source object is empty: %+v", plan.SourceObject)
	}
	if plan.OutputObject.Bucket == "" || plan.OutputObject.Prefix == "" {
		t.Fatalf("output object is empty: %+v", plan.OutputObject)
	}

	wantTypes := []StageType{
		STAGE_TYPE_PROBE_SOURCE,
		STAGE_TYPE_PREPARE_WORKSPACE,
		STAGE_TYPE_TRANSCODE_HLS_720P,
		STAGE_TYPE_VERIFY_MEDIA_OUTPUTS,
		STAGE_TYPE_PUBLISH_MEDIA_VERSION,
	}

	if len(plan.Stages) != len(wantTypes) {
		t.Fatalf("len(plan.Stages) = %d, want %d", len(plan.Stages), len(wantTypes))
	}
	for index, wantType := range wantTypes {
		if plan.Stages[index].Type != wantType {
			t.Fatalf("plan.Stages[%d].Type = %q, want %q", index, plan.Stages[index].Type, wantType)
		}
	}
}
