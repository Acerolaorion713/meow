package pipeline_model

import "testing"

func TestCanTransitionPipelineStatus(t *testing.T) {
	allowed := [][2]PipelineStatus{
		{PIPELINE_STATUS_CREATED, PIPELINE_STATUS_QUEUED},
		{PIPELINE_STATUS_QUEUED, PIPELINE_STATUS_RUNNING},
		{PIPELINE_STATUS_QUEUED, PIPELINE_STATUS_CANCELED},
		{PIPELINE_STATUS_RUNNING, PIPELINE_STATUS_SUCCEEDED},
		{PIPELINE_STATUS_RUNNING, PIPELINE_STATUS_FAILED},
		{PIPELINE_STATUS_RUNNING, PIPELINE_STATUS_CANCELING},
		{PIPELINE_STATUS_CANCELING, PIPELINE_STATUS_CANCELED},
	}
	for _, transition := range allowed {
		if !CanTransitionPipelineStatus(transition[0], transition[1]) {
			t.Fatalf("CanTransitionPipelineStatus(%q, %q) = false", transition[0], transition[1])
		}
	}

	blocked := [][2]PipelineStatus{
		{PIPELINE_STATUS_FAILED, PIPELINE_STATUS_RUNNING},
		{PIPELINE_STATUS_SUCCEEDED, PIPELINE_STATUS_RUNNING},
		{PIPELINE_STATUS_CREATED, PIPELINE_STATUS_RUNNING},
		{PIPELINE_STATUS_QUEUED, PIPELINE_STATUS_FAILED},
	}
	for _, transition := range blocked {
		if CanTransitionPipelineStatus(transition[0], transition[1]) {
			t.Fatalf("CanTransitionPipelineStatus(%q, %q) = true", transition[0], transition[1])
		}
	}
}

func TestCanTransitionStageStatus(t *testing.T) {
	allowed := [][2]StageStatus{
		{STAGE_STATUS_PENDING, STAGE_STATUS_RUNNING},
		{STAGE_STATUS_PENDING, STAGE_STATUS_SKIPPED},
		{STAGE_STATUS_PENDING, STAGE_STATUS_CANCELED},
		{STAGE_STATUS_RUNNING, STAGE_STATUS_SUCCEEDED},
		{STAGE_STATUS_RUNNING, STAGE_STATUS_FAILED},
		{STAGE_STATUS_RUNNING, STAGE_STATUS_CANCELED},
	}
	for _, transition := range allowed {
		if !CanTransitionStageStatus(transition[0], transition[1]) {
			t.Fatalf("CanTransitionStageStatus(%q, %q) = false", transition[0], transition[1])
		}
	}

	blocked := [][2]StageStatus{
		{STAGE_STATUS_SUCCEEDED, STAGE_STATUS_RUNNING},
		{STAGE_STATUS_FAILED, STAGE_STATUS_RUNNING},
		{STAGE_STATUS_SKIPPED, STAGE_STATUS_RUNNING},
		{STAGE_STATUS_PENDING, STAGE_STATUS_SUCCEEDED},
	}
	for _, transition := range blocked {
		if CanTransitionStageStatus(transition[0], transition[1]) {
			t.Fatalf("CanTransitionStageStatus(%q, %q) = true", transition[0], transition[1])
		}
	}
}

func TestTerminalStatusChecks(t *testing.T) {
	if !IsTerminalPipelineStatus(PIPELINE_STATUS_SUCCEEDED) {
		t.Fatal("SUCCEEDED pipeline should be terminal")
	}
	if !IsTerminalPipelineStatus(PIPELINE_STATUS_FAILED) {
		t.Fatal("FAILED pipeline should be terminal")
	}
	if IsTerminalPipelineStatus(PIPELINE_STATUS_RUNNING) {
		t.Fatal("RUNNING pipeline should not be terminal")
	}
	if !IsTerminalPipelineStatus(PIPELINE_STATUS_CANCELED) {
		t.Fatal("CANCELED pipeline should be terminal")
	}

	if !IsTerminalStageStatus(STAGE_STATUS_SUCCEEDED) {
		t.Fatal("SUCCEEDED stage should be terminal")
	}
	if !IsTerminalStageStatus(STAGE_STATUS_FAILED) {
		t.Fatal("FAILED stage should be terminal")
	}
	if !IsTerminalStageStatus(STAGE_STATUS_SKIPPED) {
		t.Fatal("SKIPPED stage should be terminal")
	}
	if !IsTerminalStageStatus(STAGE_STATUS_CANCELED) {
		t.Fatal("CANCELED stage should be terminal")
	}
	if IsTerminalStageStatus(STAGE_STATUS_PENDING) {
		t.Fatal("PENDING stage should not be terminal")
	}
}
