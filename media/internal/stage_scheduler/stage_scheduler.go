package stage_scheduler

type StageScheduler interface {
	Schedule() error
}

type LocalStageScheduler struct{}

func newStageScheduler() *LocalStageScheduler {
	return &LocalStageScheduler{}
}

func (s *LocalStageScheduler) Schedule() error {
	return nil
}
