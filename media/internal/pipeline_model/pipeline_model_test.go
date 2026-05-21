package pipeline_model

import "testing"

func TestPipelineModelStatusConstants(t *testing.T) {
	if PIPELINE_STATUS_CREATED != "PIPELINE_STATUS_CREATED" {
		t.Fatalf("PIPELINE_STATUS_CREATED = %q", PIPELINE_STATUS_CREATED)
	}
	if PIPELINE_STATUS_SUCCEEDED != "PIPELINE_STATUS_SUCCEEDED" {
		t.Fatalf("PIPELINE_STATUS_SUCCEEDED = %q", PIPELINE_STATUS_SUCCEEDED)
	}
	if STAGE_STATUS_PENDING != "STAGE_STATUS_PENDING" {
		t.Fatalf("STAGE_STATUS_PENDING = %q", STAGE_STATUS_PENDING)
	}
	if STAGE_STATUS_FAILED != "STAGE_STATUS_FAILED" {
		t.Fatalf("STAGE_STATUS_FAILED = %q", STAGE_STATUS_FAILED)
	}
	if STAGE_TYPE_TRANSCODE_HLS_720P != "transcode_hls_720p" {
		t.Fatalf("STAGE_TYPE_TRANSCODE_HLS_720P = %q", STAGE_TYPE_TRANSCODE_HLS_720P)
	}
}

func TestNewLocalHlsPipelinePlanUsesFixedStageOrderFromModelTest(t *testing.T) {
	plan := NewLocalHlsPipelinePlan("pipeline-test", "1111")

	wantTypes := []StageType{
		STAGE_TYPE_PREPARE_WORKSPACE,
		STAGE_TYPE_PROBE_SOURCE,
		STAGE_TYPE_TRANSCODE_HLS_720P,
		STAGE_TYPE_EXTRACT_DEFAULT_COVER,
		STAGE_TYPE_EXTRACT_TIMELINE_FRAMES,
		STAGE_TYPE_VERIFY_MEDIA_OUTPUTS,
		STAGE_TYPE_PUBLISH_OUTPUTS,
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
