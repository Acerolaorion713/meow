package config

import "testing"

func TestLoadUsesDevelopmentDefaults(t *testing.T) {
	t.Setenv("MEOW_MEDIA_HOME", "")
	t.Setenv("MEOW_MEDIA_SOCKET_PATH", "")
	t.Setenv("MEOW_MEDIA_STATE_PATH", "")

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
