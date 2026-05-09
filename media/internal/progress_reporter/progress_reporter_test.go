package progress_reporter

import "testing"

func TestProgressReporterCompile(t *testing.T) {
	var _ ProgressReporter = (*LocalProgressReporter)(nil)
	reporter := newProgressReporter()
	if reporter == nil {
		t.Fatal("newProgressReporter() returned nil")
	}
}
