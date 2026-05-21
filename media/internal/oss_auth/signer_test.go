package oss_auth

import (
	"context"
	"crypto/rand"
	"crypto/rsa"
	"crypto/x509"
	"encoding/pem"
	"os"
	"path/filepath"
	"testing"
	"time"

	"github.com/Aromatic05/Meow/media/internal/config"
	"github.com/golang-jwt/jwt/v5"
)

func TestSignerSignsRS256WithExpectedClaimsAndHeader(t *testing.T) {
	key := generateKey(t)
	now := time.Date(2026, 5, 20, 10, 0, 0, 0, time.UTC)
	signer, err := NewMediaInternalTokenSigner(MediaInternalTokenSignerConfig{
		Issuer: "meow-media", Audience: "meow-oss-internal", KeyID: "kid-123", TTL: 15 * time.Minute, PrivateKey: key,
		Now: func() time.Time { return now },
	})
	if err != nil {
		t.Fatal(err)
	}

	tokenString, err := signer.SignToken(context.Background(), "oss:GetObject", "bucket-a", "videos/a.mp4")
	if err != nil {
		t.Fatal(err)
	}

	parsed, err := jwt.ParseWithClaims(tokenString, &MediaInternalTokenClaims{}, func(token *jwt.Token) (interface{}, error) {
		return &key.PublicKey, nil
	}, jwt.WithTimeFunc(func() time.Time { return now }))
	if err != nil {
		t.Fatal(err)
	}
	if parsed.Header["kid"] != "kid-123" {
		t.Fatalf("kid=%v", parsed.Header["kid"])
	}
	claims := parsed.Claims.(*MediaInternalTokenClaims)
	if claims.Issuer != "meow-media" || claims.Subject != "oss-media-worker" {
		t.Fatalf("claims issuer/subject invalid: %+v", claims.RegisteredClaims)
	}
	if claims.Audience[0] != "meow-oss-internal" {
		t.Fatalf("audience=%v", claims.Audience)
	}
	if claims.Action != "oss:GetObject" || claims.Bucket != "bucket-a" || claims.Key != "videos/a.mp4" {
		t.Fatalf("claims action scope mismatch: %+v", claims)
	}
	if !claims.IssuedAt.Time.Equal(now) || !claims.ExpiresAt.Time.Equal(now.Add(15*time.Minute)) {
		t.Fatalf("iat/exp mismatch: iat=%v exp=%v", claims.IssuedAt.Time, claims.ExpiresAt.Time)
	}
}

func TestSignerConfigValidation(t *testing.T) {
	key := generateKey(t)
	if _, err := NewMediaInternalTokenSigner(MediaInternalTokenSignerConfig{Issuer: "i", Audience: "a", KeyID: "k", TTL: 29 * time.Second, PrivateKey: key}); err == nil {
		t.Fatal("expected ttl validation error")
	}
	if _, err := NewMediaInternalTokenSigner(MediaInternalTokenSignerConfig{Issuer: "i", Audience: "a", KeyID: "k", TTL: 8 * 24 * time.Hour, PrivateKey: key}); err == nil {
		t.Fatal("expected ttl validation error")
	}
	if _, err := NewMediaInternalTokenSigner(MediaInternalTokenSignerConfig{Issuer: "i", Audience: "a", KeyID: "k", TTL: 15 * time.Minute}); err == nil {
		t.Fatal("expected private key validation error")
	}
}

func TestSignerActionAllowlist(t *testing.T) {
	key := generateKey(t)
	signer, err := NewMediaInternalTokenSigner(MediaInternalTokenSignerConfig{
		Issuer: "meow-media", Audience: "meow-oss-internal", KeyID: "kid-123", TTL: time.Minute, PrivateKey: key,
	})
	if err != nil {
		t.Fatal(err)
	}
	if _, err := signer.SignToken(context.Background(), "oss:ListObjects", "bucket-a", "videos/a.mp4"); err == nil {
		t.Fatal("expected action allowlist error")
	}
}

func TestSignerUsesExpectedActionsForPrivateReadAndPublicWrite(t *testing.T) {
	key := generateKey(t)
	now := time.Date(2026, 5, 20, 11, 0, 0, 0, time.UTC)
	signer, err := NewMediaInternalTokenSigner(MediaInternalTokenSignerConfig{
		Issuer: "meow-media", Audience: "meow-oss-internal", KeyID: "kid-1111", TTL: 120 * time.Second, PrivateKey: key,
		Now: func() time.Time { return now },
	})
	if err != nil {
		t.Fatal(err)
	}
	getToken, err := signer.SignToken(context.Background(), "oss:GetObject", "private", "videos/1111/raw/source.mp4")
	if err != nil {
		t.Fatal(err)
	}
	putToken, err := signer.SignToken(context.Background(), "oss:PutObject", "public", "videos/1111/hls/master.m3u8")
	if err != nil {
		t.Fatal(err)
	}
	for _, tc := range []struct {
		token  string
		action string
		bucket string
		key    string
	}{
		{getToken, "oss:GetObject", "private", "videos/1111/raw/source.mp4"},
		{putToken, "oss:PutObject", "public", "videos/1111/hls/master.m3u8"},
	} {
		claims := &MediaInternalTokenClaims{}
		parsed, parseErr := jwt.ParseWithClaims(tc.token, claims, func(token *jwt.Token) (interface{}, error) {
			return &key.PublicKey, nil
		}, jwt.WithTimeFunc(func() time.Time { return now }))
		if parseErr != nil || !parsed.Valid {
			t.Fatalf("parse token failed: %v", parseErr)
		}
		if claims.Action != tc.action || claims.Bucket != tc.bucket || claims.Key != tc.key {
			t.Fatalf("claims mismatch: %+v", claims)
		}
		if claims.ExpiresAt.Time.Sub(claims.IssuedAt.Time) > 5*time.Minute {
			t.Fatalf("token ttl too long: %s", claims.ExpiresAt.Time.Sub(claims.IssuedAt.Time))
		}
	}
}

func TestLoadPrivateKeyFromPEMAndFileViaConfig(t *testing.T) {
	key := generateKey(t)
	pemData := pem.EncodeToMemory(&pem.Block{Type: "RSA PRIVATE KEY", Bytes: x509.MarshalPKCS1PrivateKey(key)})
	cfg := config.OssConfig{PrivateKeyPEM: string(pemData)}
	if _, err := cfg.LoadPrivateKey(); err != nil {
		t.Fatalf("LoadPrivateKey pem error=%v", err)
	}
	path := filepath.Join(t.TempDir(), "private.pem")
	if err := os.WriteFile(path, pemData, 0o600); err != nil {
		t.Fatal(err)
	}
	cfg = config.OssConfig{PrivateKeyFile: path}
	if _, err := cfg.LoadPrivateKey(); err != nil {
		t.Fatalf("LoadPrivateKey file error=%v", err)
	}
}

func generateKey(t *testing.T) *rsa.PrivateKey {
	t.Helper()
	key, err := rsa.GenerateKey(rand.Reader, 2048)
	if err != nil {
		t.Fatal(err)
	}
	return key
}
