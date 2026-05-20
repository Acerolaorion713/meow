package config

import (
	"crypto/rsa"
	"crypto/x509"
	"encoding/pem"
	"fmt"
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"time"
)

const (
	defaultMediaHome = "./.runtime"
	socketFileName   = "media.sock"
	stateFileName    = "media.db"

	StorageBackendLocal = "local"
	StorageBackendOss   = "oss"

	defaultOssTokenIssuer   = "meow-media"
	defaultOssTokenAudience = "meow-oss-internal"
	defaultOssTokenTTL      = 900
	minOssTokenTTLSeconds   = 30
	maxOssTokenTTLSeconds   = 7 * 24 * 3600
)

type Config struct {
	Runner  RunnerConfig
	Storage StorageConfig
	Oss     OssConfig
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
	Backend        string
}

type OssConfig struct {
	Endpoint        string
	InternalBaseURL string
	TokenIssuer     string
	TokenAudience   string
	PrivateKeyPEM   string
	PrivateKeyFile  string
	KeyID           string
	TokenTTLSeconds int
}

func Load() Config {
	mediaHome := envOrDefault("MEOW_MEDIA_HOME", defaultMediaHome)
	socketPath := envOrDefault("MEOW_MEDIA_SOCKET_PATH", childPath(mediaHome, "sockets", socketFileName))
	statePath := envOrDefault("MEOW_MEDIA_STATE_PATH", childPath(mediaHome, "state", stateFileName))
	backend := strings.ToLower(strings.TrimSpace(envOrDefault("MEOW_MEDIA_STORAGE_BACKEND", StorageBackendLocal)))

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
			Backend:        backend,
		},
		Oss: OssConfig{
			Endpoint:        strings.TrimSpace(os.Getenv("MEOW_MEDIA_OSS_ENDPOINT")),
			InternalBaseURL: strings.TrimSpace(os.Getenv("MEOW_MEDIA_OSS_INTERNAL_BASE_URL")),
			TokenIssuer:     strings.TrimSpace(envOrDefault("MEOW_MEDIA_OSS_TOKEN_ISSUER", defaultOssTokenIssuer)),
			TokenAudience:   strings.TrimSpace(envOrDefault("MEOW_MEDIA_OSS_TOKEN_AUDIENCE", defaultOssTokenAudience)),
			PrivateKeyPEM:   strings.TrimSpace(os.Getenv("MEOW_MEDIA_OSS_PRIVATE_KEY_PEM")),
			PrivateKeyFile:  strings.TrimSpace(os.Getenv("MEOW_MEDIA_OSS_PRIVATE_KEY_FILE")),
			KeyID:           strings.TrimSpace(os.Getenv("MEOW_MEDIA_OSS_KEY_ID")),
			TokenTTLSeconds: envIntOrDefault("MEOW_MEDIA_OSS_TOKEN_TTL_SECONDS", defaultOssTokenTTL),
		},
	}
}

func (c Config) Validate() error {
	if c.Storage.Backend == "" {
		return nil
	}
	switch c.Storage.Backend {
	case StorageBackendLocal:
		return nil
	case StorageBackendOss:
		return c.Oss.Validate()
	default:
		return fmt.Errorf("invalid MEOW_MEDIA_STORAGE_BACKEND: %q", c.Storage.Backend)
	}
}

func (c OssConfig) Validate() error {
	if strings.TrimSpace(c.Endpoint) == "" {
		return fmt.Errorf("MEOW_MEDIA_OSS_ENDPOINT is required when storage backend is oss")
	}
	if strings.TrimSpace(c.InternalBaseURL) == "" {
		return fmt.Errorf("MEOW_MEDIA_OSS_INTERNAL_BASE_URL is required when storage backend is oss")
	}
	if strings.TrimSpace(c.TokenIssuer) == "" {
		return fmt.Errorf("MEOW_MEDIA_OSS_TOKEN_ISSUER is required when storage backend is oss")
	}
	if strings.TrimSpace(c.TokenAudience) == "" {
		return fmt.Errorf("MEOW_MEDIA_OSS_TOKEN_AUDIENCE is required when storage backend is oss")
	}
	if strings.TrimSpace(c.KeyID) == "" {
		return fmt.Errorf("MEOW_MEDIA_OSS_KEY_ID is required when storage backend is oss")
	}
	if c.TokenTTLSeconds < minOssTokenTTLSeconds || c.TokenTTLSeconds > maxOssTokenTTLSeconds {
		return fmt.Errorf("MEOW_MEDIA_OSS_TOKEN_TTL_SECONDS must be in [%ds, %ds]", minOssTokenTTLSeconds, maxOssTokenTTLSeconds)
	}
	_, err := c.LoadPrivateKey()
	return err
}

func (c OssConfig) TokenTTL() time.Duration {
	return time.Duration(c.TokenTTLSeconds) * time.Second
}

func (c OssConfig) LoadPrivateKey() (*rsa.PrivateKey, error) {
	keyPEM := strings.TrimSpace(c.PrivateKeyPEM)
	keyFile := strings.TrimSpace(c.PrivateKeyFile)
	if keyPEM == "" && keyFile == "" {
		return nil, fmt.Errorf("one of MEOW_MEDIA_OSS_PRIVATE_KEY_PEM or MEOW_MEDIA_OSS_PRIVATE_KEY_FILE is required")
	}
	if keyPEM != "" && keyFile != "" {
		return nil, fmt.Errorf("MEOW_MEDIA_OSS_PRIVATE_KEY_PEM and MEOW_MEDIA_OSS_PRIVATE_KEY_FILE cannot both be set")
	}
	if keyFile != "" {
		content, err := os.ReadFile(keyFile)
		if err != nil {
			return nil, fmt.Errorf("read MEOW_MEDIA_OSS_PRIVATE_KEY_FILE: %w", err)
		}
		keyPEM = strings.TrimSpace(string(content))
	}
	block, _ := pem.Decode([]byte(keyPEM))
	if block == nil {
		return nil, fmt.Errorf("invalid OSS private key PEM")
	}
	if key, err := x509.ParsePKCS1PrivateKey(block.Bytes); err == nil {
		return key, nil
	}
	parsed, err := x509.ParsePKCS8PrivateKey(block.Bytes)
	if err != nil {
		return nil, fmt.Errorf("parse OSS private key: %w", err)
	}
	key, ok := parsed.(*rsa.PrivateKey)
	if !ok {
		return nil, fmt.Errorf("OSS private key must be RSA")
	}
	return key, nil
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
