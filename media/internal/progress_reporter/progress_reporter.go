package progress_reporter

type ProgressReporter interface {
	Report() error
}

type LocalProgressReporter struct{}

func newProgressReporter() *LocalProgressReporter {
	return &LocalProgressReporter{}
}

func (r *LocalProgressReporter) Report() error {
	return nil
}
