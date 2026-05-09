package media_storage

import (
	"os"

	"github.com/Aromatic05/Meow/media/internal/config"
)

type LocalMediaStorage struct {
	config config.StorageConfig
}

func newLocalMediaStorage(config config.StorageConfig) *LocalMediaStorage {
	return &LocalMediaStorage{config: config}
}

func Initialize(config config.StorageConfig) (*LocalMediaStorage, error) {
	storage := newLocalMediaStorage(config)
	if err := storage.createRuntimeDirs(); err != nil {
		return nil, err
	}
	return storage, nil
}

func (s *LocalMediaStorage) createRuntimeDirs() error {
	for _, path := range []string{
		s.config.InputsPath,
		s.config.WorkspacesPath,
		s.config.ObjectsPath,
		s.config.StatePath,
		s.config.SocketsPath,
	} {
		if err := os.MkdirAll(path, 0o755); err != nil {
			return err
		}
	}
	return nil
}
