package pipeline_runner

import "github.com/Aromatic05/Meow/media/internal/config"

type PipelineRunner interface {
	Run() error
}

type LocalPipelineRunner struct {
	config config.RunnerConfig
}

func newPipelineRunner(config config.RunnerConfig) *LocalPipelineRunner {
	return &LocalPipelineRunner{config: config}
}

func (r *LocalPipelineRunner) Run() error {
	return nil
}
