package config

import (
	"os"
	"path/filepath"
	"strconv"
	"strings"
)

const (
	defaultMediaHome = "./.runtime"
	socketFileName   = "media.sock"
	stateFileName    = "media.db"
)

type Config struct {
	Runner  RunnerConfig
	Storage StorageConfig
}

type RunnerConfig struct {
	MediaHome           string
	SocketPath          string
	StatePath           string
	MaxRunningPipelines int
	MaxFfmpegProcesses  int
}

type StorageConfig struct {
	MediaHome      string
	InputsPath     string
	WorkspacesPath string
	ObjectsPath    string
	StatePath      string
	SocketsPath    string
}

func Load() Config {
	mediaHome := envOrDefault("MEOW_MEDIA_HOME", defaultMediaHome)
	socketPath := envOrDefault("MEOW_MEDIA_SOCKET_PATH", childPath(mediaHome, "sockets", socketFileName))
	statePath := envOrDefault("MEOW_MEDIA_STATE_PATH", childPath(mediaHome, "state", stateFileName))

	return Config{
		Runner: RunnerConfig{
			MediaHome:           mediaHome,
			SocketPath:          socketPath,
			StatePath:           statePath,
			MaxRunningPipelines: envIntOrDefault("MEOW_MEDIA_MAX_RUNNING_PIPELINES", 1),
			MaxFfmpegProcesses:  envIntOrDefault("MEOW_MEDIA_MAX_FFMPEG_PROCESSES", 1),
		},
		Storage: StorageConfig{
			MediaHome:      mediaHome,
			InputsPath:     childPath(mediaHome, "inputs"),
			WorkspacesPath: childPath(mediaHome, "workspaces"),
			ObjectsPath:    childPath(mediaHome, "objects"),
			StatePath:      childPath(mediaHome, "state"),
			SocketsPath:    childPath(mediaHome, "sockets"),
		},
	}
}

func envIntOrDefault(key string, defaultValue int) int {
	value := strings.TrimSpace(os.Getenv(key))
	if value == "" {
		return defaultValue
	}
	parsed, err := strconv.Atoi(value)
	if err != nil || parsed <= 0 {
		return defaultValue
	}
	return parsed
}

func envOrDefault(key string, defaultValue string) string {
	value := os.Getenv(key)
	if value == "" {
		return defaultValue
	}
	return value
}

func childPath(mediaHome string, parts ...string) string {
	if mediaHome == defaultMediaHome {
		return defaultMediaHome + "/" + strings.Join(parts, "/")
	}

	pathParts := append([]string{mediaHome}, parts...)
	return filepath.Join(pathParts...)
}
