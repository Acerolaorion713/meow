package main

import (
	"os"
	"path/filepath"
	"strings"
	"testing"
)

func TestValidateSocketPath(t *testing.T) {
	socketDir := t.TempDir()
	if err := validateSocketPath(filepath.Join(socketDir, "media.sock")); err != nil {
		t.Fatalf("validateSocketPath() error = %v", err)
	}

	if err := validateSocketPath(""); err == nil || !strings.Contains(err.Error(), "socket path is required") {
		t.Fatalf("validateSocketPath(empty) error = %v", err)
	}

	missingPath := filepath.Join(t.TempDir(), "missing", "media.sock")
	if err := validateSocketPath(missingPath); err == nil || !strings.Contains(err.Error(), "does not exist") {
		t.Fatalf("validateSocketPath(missing dir) error = %v", err)
	}
}

func TestRemoveExistingSocket(t *testing.T) {
	socketPath := filepath.Join(t.TempDir(), "media.sock")
	if err := os.WriteFile(socketPath, []byte("stale"), 0o644); err != nil {
		t.Fatalf("WriteFile() error = %v", err)
	}

	if err := removeExistingSocket(socketPath); err != nil {
		t.Fatalf("removeExistingSocket() error = %v", err)
	}
	if _, err := os.Stat(socketPath); !os.IsNotExist(err) {
		t.Fatalf("socket file still exists, stat error = %v", err)
	}

	if err := removeExistingSocket(socketPath); err != nil {
		t.Fatalf("removeExistingSocket(missing) error = %v", err)
	}
}
