package media_storage

import (
	"os"
	"path/filepath"
	"testing"

	"github.com/Aromatic05/Meow/media/internal/config"
)

func TestInitializeCreatesRuntimeDirectories(t *testing.T) {
	mediaHome := t.TempDir()
	storageConfig := config.StorageConfig{
		MediaHome:      mediaHome,
		InputsPath:     filepath.Join(mediaHome, "inputs"),
		WorkspacesPath: filepath.Join(mediaHome, "workspaces"),
		ObjectsPath:    filepath.Join(mediaHome, "objects"),
		StatePath:      filepath.Join(mediaHome, "state"),
		SocketsPath:    filepath.Join(mediaHome, "sockets"),
	}

	if _, err := Initialize(storageConfig); err != nil {
		t.Fatalf("Initialize() error = %v", err)
	}

	for _, path := range []string{
		storageConfig.InputsPath,
		storageConfig.WorkspacesPath,
		storageConfig.ObjectsPath,
		storageConfig.StatePath,
		storageConfig.SocketsPath,
	} {
		info, err := os.Stat(path)
		if err != nil {
			t.Fatalf("Stat(%q) error = %v", path, err)
		}
		if !info.IsDir() {
			t.Fatalf("%q is not a directory", path)
		}
	}
}
