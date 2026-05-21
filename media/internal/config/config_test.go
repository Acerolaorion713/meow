package config

import (
	"crypto/rand"
	"crypto/rsa"
	"crypto/x509"
	"encoding/pem"
	"os"
	"path/filepath"
	"testing"
)

func TestLoadUsesDevelopmentDefaults(t *testing.T) {
	t.Setenv("MEOW_MEDIA_HOME", "")
	t.Setenv("MEOW_MEDIA_SOCKET_PATH", "")
	t.Setenv("MEOW_MEDIA_STATE_PATH", "")
	t.Setenv("MEOW_MEDIA_STORAGE_BACKEND", "")

	mediaConfig := Load()

	if mediaConfig.Runner.MediaHome != "./.runtime" {
		t.Fatalf("MediaHome = %q, want %q", mediaConfig.Runner.MediaHome, "./.runtime")
	}
	if mediaConfig.Runner.SocketPath != "./.runtime/sockets/media.sock" {
		t.Fatalf("SocketPath = %q, want %q", mediaConfig.Runner.SocketPath, "./.runtime/sockets/media.sock")
	}
	if mediaConfig.Runner.StatePath != "./.runtime/state/media.db" {
		t.Fatalf("StatePath = %q, want %q", mediaConfig.Runner.StatePath, "./.runtime/state/media.db")
	}
	if mediaConfig.Storage.Backend != StorageBackendLocal {
		t.Fatalf("Backend = %q", mediaConfig.Storage.Backend)
	}
}

func TestLoadUsesMediaHomeOverride(t *testing.T) {
	t.Setenv("MEOW_MEDIA_HOME", "/tmp/meow_media")
	t.Setenv("MEOW_MEDIA_SOCKET_PATH", "")
	t.Setenv("MEOW_MEDIA_STATE_PATH", "")

	mediaConfig := Load()

	if mediaConfig.Runner.MediaHome != "/tmp/meow_media" {
		t.Fatalf("MediaHome = %q, want %q", mediaConfig.Runner.MediaHome, "/tmp/meow_media")
	}
	if mediaConfig.Runner.SocketPath != "/tmp/meow_media/sockets/media.sock" {
		t.Fatalf("SocketPath = %q, want %q", mediaConfig.Runner.SocketPath, "/tmp/meow_media/sockets/media.sock")
	}
	if mediaConfig.Runner.StatePath != "/tmp/meow_media/state/media.db" {
		t.Fatalf("StatePath = %q, want %q", mediaConfig.Runner.StatePath, "/tmp/meow_media/state/media.db")
	}
}

func TestValidateLocalBackend(t *testing.T) {
	cfg := Load()
	cfg.Storage.Backend = StorageBackendLocal
	if err := cfg.Validate(); err != nil {
		t.Fatalf("Validate() error = %v", err)
	}
}

func TestValidateOssBackendRequiresFieldsAndTTLRange(t *testing.T) {
	cfg := Load()
	cfg.Storage.Backend = StorageBackendOss
	if err := cfg.Validate(); err == nil {
		t.Fatal("expected missing config error")
	}

	keyPEM := generateRSAPrivateKeyPEM(t)
	cfg.Oss.Endpoint = "https://oss.example"
	cfg.Oss.InternalBaseURL = "https://oss.example"
	cfg.Oss.TokenIssuer = "meow-media"
	cfg.Oss.TokenAudience = "meow-oss-internal"
	cfg.Oss.KeyID = "kid-1"
	cfg.Oss.PrivateKeyPEM = keyPEM
	cfg.Oss.PrivateKeyFile = ""
	cfg.Oss.TokenTTLSeconds = 29
	if err := cfg.Validate(); err == nil {
		t.Fatal("expected ttl low bound error")
	}
	cfg.Oss.TokenTTLSeconds = 7*24*3600 + 1
	if err := cfg.Validate(); err == nil {
		t.Fatal("expected ttl high bound error")
	}
	cfg.Oss.TokenTTLSeconds = 900
	if err := cfg.Validate(); err != nil {
		t.Fatalf("Validate() error = %v", err)
	}
}

func TestLoadPrivateKeyFromPEMAndFile(t *testing.T) {
	keyPEM := generateRSAPrivateKeyPEM(t)
	cfg := OssConfig{PrivateKeyPEM: keyPEM}
	if _, err := cfg.LoadPrivateKey(); err != nil {
		t.Fatalf("LoadPrivateKey pem error = %v", err)
	}

	path := filepath.Join(t.TempDir(), "key.pem")
	if err := os.WriteFile(path, []byte(keyPEM), 0o600); err != nil {
		t.Fatal(err)
	}
	cfg = OssConfig{PrivateKeyFile: path}
	if _, err := cfg.LoadPrivateKey(); err != nil {
		t.Fatalf("LoadPrivateKey file error = %v", err)
	}
}

func generateRSAPrivateKeyPEM(t *testing.T) string {
	t.Helper()
	key, err := rsa.GenerateKey(rand.Reader, 2048)
	if err != nil {
		t.Fatal(err)
	}
	data := x509.MarshalPKCS1PrivateKey(key)
	return string(pem.EncodeToMemory(&pem.Block{Type: "RSA PRIVATE KEY", Bytes: data}))
}
