package pipeline_store

type PipelineStore interface {
	Open() error
}

type LocalPipelineStore struct{}

func newPipelineStore() *LocalPipelineStore {
	return &LocalPipelineStore{}
}

func (s *LocalPipelineStore) Open() error {
	return nil
}
