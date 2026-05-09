package stage_executor

type StageExecutor interface {
	Execute() error
}

type LocalStageExecutor struct{}

func newStageExecutor() *LocalStageExecutor {
	return &LocalStageExecutor{}
}

func (e *LocalStageExecutor) Execute() error {
	return nil
}
