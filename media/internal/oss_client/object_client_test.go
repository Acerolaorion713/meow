package oss_client

import (
	"context"
	"crypto/rand"
	"crypto/rsa"
	"fmt"
	"io"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"

	"github.com/Aromatic05/Meow/media/internal/oss_auth"
	"github.com/golang-jwt/jwt/v5"
)

func TestHttpOssObjectClientCRUDAndAuth(t *testing.T) {
	key := generateKey(t)
	signer, _ := oss_auth.NewMediaInternalTokenSigner(oss_auth.MediaInternalTokenSignerConfig{Issuer: "iss", Audience: "aud", KeyID: "kid", TTL: time.Minute, PrivateKey: key})

	actions := make([]string, 0, 4)
	server := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		action, bucket, objectKey := assertAuthAndExtract(t, key, r)
		actions = append(actions, fmt.Sprintf("%s|%s|%s", action, bucket, objectKey))
		switch r.Method {
		case http.MethodGet:
			w.WriteHeader(http.StatusOK)
			_, _ = w.Write([]byte("video-data"))
		case http.MethodPut:
			body, _ := io.ReadAll(r.Body)
			if string(body) != "upload-data" {
				t.Fatalf("unexpected put body: %q", string(body))
			}
			w.WriteHeader(http.StatusOK)
		case http.MethodHead:
			w.WriteHeader(http.StatusOK)
		case http.MethodDelete:
			w.WriteHeader(http.StatusOK)
		}
	}))
	defer server.Close()

	client, err := NewHttpOssObjectClient(server.URL+"/internal/file", server.Client(), signer)
	if err != nil {
		t.Fatal(err)
	}

	tmp := t.TempDir()
	sourcePath := filepath.Join(tmp, "source.bin")
	targetPath := filepath.Join(tmp, "nested", "target.bin")
	if err := os.WriteFile(sourcePath, []byte("upload-data"), 0o644); err != nil {
		t.Fatal(err)
	}

	if err := client.GetObject(context.Background(), "bucket-a", "video/path.mp4", targetPath); err != nil {
		t.Fatal(err)
	}
	if got, _ := os.ReadFile(targetPath); string(got) != "video-data" {
		t.Fatalf("download data mismatch: %q", string(got))
	}
	if err := client.PutObject(context.Background(), "bucket-a", "video/path.mp4", sourcePath); err != nil {
		t.Fatal(err)
	}
	if err := client.HeadObject(context.Background(), "bucket-a", "video/path.mp4"); err != nil {
		t.Fatal(err)
	}
	if err := client.DeleteObject(context.Background(), "bucket-a", "video/path.mp4"); err != nil {
		t.Fatal(err)
	}

	want := []string{
		"oss:GetObject|bucket-a|video/path.mp4",
		"oss:PutObject|bucket-a|video/path.mp4",
		"oss:GetObject|bucket-a|video/path.mp4",
		"oss:DeleteObject|bucket-a|video/path.mp4",
	}
	for i := range want {
		if actions[i] != want[i] {
			t.Fatalf("actions[%d]=%q want=%q", i, actions[i], want[i])
		}
	}
}

func TestHttpOssObjectClientNotFoundAndCancel(t *testing.T) {
	key := generateKey(t)
	signer, _ := oss_auth.NewMediaInternalTokenSigner(oss_auth.MediaInternalTokenSignerConfig{Issuer: "iss", Audience: "aud", KeyID: "kid", TTL: time.Minute, PrivateKey: key})
	server := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if strings.Contains(r.URL.Path, "missing") {
			w.WriteHeader(http.StatusNotFound)
			_, _ = w.Write([]byte("not found"))
			return
		}
		<-r.Context().Done()
	}))
	defer server.Close()
	client, _ := NewHttpOssObjectClient(server.URL+"/internal/file", server.Client(), signer)

	err := client.HeadObject(context.Background(), "bucket", "missing")
	if err == nil || !strings.Contains(err.Error(), "object not found") {
		t.Fatalf("expected not found err, got %v", err)
	}

	ctx, cancel := context.WithCancel(context.Background())
	cancel()
	err = client.GetObject(ctx, "bucket", "slow", filepath.Join(t.TempDir(), "target"))
	if err != context.Canceled {
		t.Fatalf("expected context canceled, got %v", err)
	}
}

func TestHttpOssObjectClientValidatesObjectRef(t *testing.T) {
	key := generateKey(t)
	signer, _ := oss_auth.NewMediaInternalTokenSigner(oss_auth.MediaInternalTokenSignerConfig{Issuer: "iss", Audience: "aud", KeyID: "kid", TTL: time.Minute, PrivateKey: key})
	server := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusOK)
	}))
	defer server.Close()
	client, _ := NewHttpOssObjectClient(server.URL+"/internal/file", server.Client(), signer)
	targetPath := filepath.Join(t.TempDir(), "target")

	tests := []struct {
		bucket string
		key    string
	}{
		{"", "ok/path.mp4"},
		{"bucket", ""},
		{"bucket", "/leading/path.mp4"},
		{"bucket", "a//b.mp4"},
		{"bucket", "a/./b.mp4"},
		{"bucket", "a/../b.mp4"},
	}
	for _, tc := range tests {
		if err := client.GetObject(context.Background(), tc.bucket, tc.key, targetPath); err == nil {
			t.Fatalf("expected validation error for %q/%q", tc.bucket, tc.key)
		}
	}
}

func assertAuthAndExtract(t *testing.T, key *rsa.PrivateKey, r *http.Request) (string, string, string) {
	t.Helper()
	if !strings.HasPrefix(r.URL.Path, "/internal/file/") {
		t.Fatalf("request path must use /internal/file/**: %s", r.URL.Path)
	}
	if strings.HasPrefix(r.URL.Path, "/file/") {
		t.Fatalf("request path must not use /file/**: %s", r.URL.Path)
	}
	query := r.URL.RawQuery
	if strings.Contains(query, "tokenWrite=1") || strings.Contains(query, "signRead=1") {
		t.Fatalf("request must not use tokenWrite/signRead query: %s", query)
	}
	auth := r.Header.Get("Authorization")
	if auth == "" || !strings.HasPrefix(auth, "Bearer ") {
		t.Fatalf("missing auth header")
	}
	tokenString := strings.TrimPrefix(auth, "Bearer ")
	claims := &oss_auth.MediaInternalTokenClaims{}
	_, err := jwt.ParseWithClaims(tokenString, claims, func(token *jwt.Token) (interface{}, error) {
		return &key.PublicKey, nil
	})
	if err != nil {
		t.Fatal(err)
	}
	pathParts := strings.Split(strings.TrimPrefix(r.URL.Path, "/internal/file/"), "/")
	if len(pathParts) < 2 {
		t.Fatalf("invalid request path: %s", r.URL.Path)
	}
	requestBucket := pathParts[0]
	requestKey := strings.Join(pathParts[1:], "/")
	if claims.Bucket != requestBucket || claims.Key != requestKey {
		t.Fatalf("token scope mismatch with request path: claims=%s/%s path=%s/%s", claims.Bucket, claims.Key, requestBucket, requestKey)
	}
	return claims.Action, claims.Bucket, claims.Key
}

func generateKey(t *testing.T) *rsa.PrivateKey {
	t.Helper()
	key, err := rsa.GenerateKey(rand.Reader, 2048)
	if err != nil {
		t.Fatal(err)
	}
	return key
}
