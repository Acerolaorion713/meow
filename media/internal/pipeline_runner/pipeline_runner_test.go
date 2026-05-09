package pipeline_runner

import (
	"testing"

	"github.com/Aromatic05/Meow/media/internal/config"
)

func TestPipelineRunnerCompile(t *testing.T) {
	var _ PipelineRunner = (*LocalPipelineRunner)(nil)
	runner := newPipelineRunner(config.RunnerConfig{})
	if runner == nil {
		t.Fatal("newPipelineRunner() returned nil")
	}
}
