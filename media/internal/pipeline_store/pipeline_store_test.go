package pipeline_store

import "testing"

func TestPipelineStoreCompile(t *testing.T) {
	var _ PipelineStore = (*LocalPipelineStore)(nil)
	store := newPipelineStore()
	if store == nil {
		t.Fatal("newPipelineStore() returned nil")
	}
}
