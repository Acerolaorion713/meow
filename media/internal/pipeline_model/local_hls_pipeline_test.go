package pipeline_model

import "testing"

func TestNewLocalHlsPipelinePlanUsesFixedStageOrder(t *testing.T) {
	plan := NewLocalHlsPipelinePlan("pipeline-local", "1111", "v1")
	if plan.MediaVersion != "v1" {
		t.Fatalf("plan.MediaVersion = %q, want v1", plan.MediaVersion)
	}
	if plan.SourceObject.Bucket == "" || plan.SourceObject.Key == "" {
		t.Fatalf("source object is empty: %+v", plan.SourceObject)
	}
	if plan.OutputObject.Bucket == "" || plan.OutputObject.Prefix == "" {
		t.Fatalf("output object is empty: %+v", plan.OutputObject)
	}
	if plan.SourceObject.Bucket != "private" || plan.SourceObject.Key != "videos/1111/raw/source.mp4" {
		t.Fatalf("source object = %+v", plan.SourceObject)
	}
	if plan.OutputObject.Bucket != "public" || plan.OutputObject.Prefix != "videos/1111/" {
		t.Fatalf("output object = %+v", plan.OutputObject)
	}

	wantTypes := []StageType{
		STAGE_TYPE_PREPARE_WORKSPACE,
		STAGE_TYPE_PROBE_SOURCE,
		STAGE_TYPE_TRANSCODE_HLS_720P,
		STAGE_TYPE_EXTRACT_DEFAULT_COVER,
		STAGE_TYPE_EXTRACT_TIMELINE_FRAMES,
		STAGE_TYPE_VERIFY_MEDIA_OUTPUTS,
		STAGE_TYPE_PUBLISH_MEDIA_VERSION,
	}
	wantDependsOn := [][]string{
		nil,
		{"pipeline-local-prepare_workspace"},
		{"pipeline-local-probe_source"},
		{"pipeline-local-probe_source"},
		{"pipeline-local-probe_source"},
		{"pipeline-local-transcode_hls_720p", "pipeline-local-extract_default_cover", "pipeline-local-extract_timeline_frames"},
		{"pipeline-local-verify_media_outputs"},
	}

	if len(plan.Stages) != len(wantTypes) {
		t.Fatalf("len(plan.Stages) = %d, want %d", len(plan.Stages), len(wantTypes))
	}
	for index, wantType := range wantTypes {
		if plan.Stages[index].Type != wantType {
			t.Fatalf("plan.Stages[%d].Type = %q, want %q", index, plan.Stages[index].Type, wantType)
		}
		gotDepends := plan.Stages[index].DependsOn
		want := wantDependsOn[index]
		if len(gotDepends) != len(want) {
			t.Fatalf("plan.Stages[%d].DependsOn = %#v, want %#v", index, gotDepends, want)
		}
		for i := range want {
			if gotDepends[i] != want[i] {
				t.Fatalf("plan.Stages[%d].DependsOn = %#v, want %#v", index, gotDepends, want)
			}
		}
	}
	for _, stage := range plan.Stages {
		if stage.Type == STAGE_TYPE_PARSE_SUBTITLE {
			t.Fatal("default local hls plan should not include parse_subtitle")
		}
	}
}

func TestNewLocalHlsPipelinePlanWithOptionsIncludesParseSubtitle(t *testing.T) {
	plan := NewLocalHlsPipelinePlanWithOptions("pipeline-local-sub", "1111", "v1", LocalHlsPipelinePlanOptions{IncludeParseSubtitle: true})
	foundSubtitle := false
	for _, stage := range plan.Stages {
		if stage.Type == STAGE_TYPE_PARSE_SUBTITLE {
			foundSubtitle = true
		}
		if stage.Type == STAGE_TYPE_VERIFY_MEDIA_OUTPUTS {
			if len(stage.DependsOn) != 4 {
				t.Fatalf("verify depends_on len = %d", len(stage.DependsOn))
			}
		}
	}
	if !foundSubtitle {
		t.Fatal("expected parse_subtitle stage")
	}
}
