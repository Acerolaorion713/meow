package oss_client

import (
	"context"
	"errors"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"os"
	"path/filepath"
	"strings"

	"github.com/Aromatic05/Meow/media/internal/oss_auth"
)

var ErrObjectNotFound = errors.New("object not found")

type OssObjectClient interface {
	GetObject(ctx context.Context, bucket string, key string, targetPath string) error
	PutObject(ctx context.Context, bucket string, key string, sourcePath string) error
	HeadObject(ctx context.Context, bucket string, key string) error
	DeleteObject(ctx context.Context, bucket string, key string) error
}

type HttpOssObjectClient struct {
	baseURL    string
	httpClient *http.Client
	signer     *oss_auth.MediaInternalTokenSigner
}

func NewHttpOssObjectClient(baseURL string, httpClient *http.Client, signer *oss_auth.MediaInternalTokenSigner) (*HttpOssObjectClient, error) {
	if strings.TrimSpace(baseURL) == "" {
		return nil, fmt.Errorf("oss base url is required")
	}
	if httpClient == nil {
		httpClient = http.DefaultClient
	}
	if signer == nil {
		return nil, fmt.Errorf("media internal token signer is required")
	}
	return &HttpOssObjectClient{baseURL: strings.TrimRight(baseURL, "/"), httpClient: httpClient, signer: signer}, nil
}

func (c *HttpOssObjectClient) GetObject(ctx context.Context, bucket string, key string, targetPath string) error {
	if err := validateObjectRef(bucket, key); err != nil {
		return err
	}
	tmpPath := targetPath + ".tmp"
	if err := os.MkdirAll(filepath.Dir(targetPath), 0o755); err != nil {
		return err
	}
	if err := c.doRequestWithFile(ctx, http.MethodGet, "oss:GetObject", bucket, key, nil, tmpPath); err != nil {
		return err
	}
	if err := os.Rename(tmpPath, targetPath); err != nil {
		_ = os.Remove(tmpPath)
		return err
	}
	return nil
}

func (c *HttpOssObjectClient) PutObject(ctx context.Context, bucket string, key string, sourcePath string) error {
	if err := validateObjectRef(bucket, key); err != nil {
		return err
	}
	file, err := os.Open(sourcePath)
	if err != nil {
		return err
	}
	defer file.Close()
	return c.doRequestWithFile(ctx, http.MethodPut, "oss:PutObject", bucket, key, file, "")
}

func (c *HttpOssObjectClient) HeadObject(ctx context.Context, bucket string, key string) error {
	if err := validateObjectRef(bucket, key); err != nil {
		return err
	}
	return c.doRequestWithFile(ctx, http.MethodHead, "oss:HeadObject", bucket, key, nil, "")
}

func (c *HttpOssObjectClient) DeleteObject(ctx context.Context, bucket string, key string) error {
	if err := validateObjectRef(bucket, key); err != nil {
		return err
	}
	return c.doRequestWithFile(ctx, http.MethodDelete, "oss:DeleteObject", bucket, key, nil, "")
}

func (c *HttpOssObjectClient) doRequestWithFile(ctx context.Context, method string, action string, bucket string, key string, body io.Reader, downloadPath string) error {
	if err := ctx.Err(); err != nil {
		return err
	}
	requestURL := c.objectURL(bucket, key)
	token, err := c.signer.SignToken(ctx, action, bucket, key)
	if err != nil {
		return err
	}
	req, err := http.NewRequestWithContext(ctx, method, requestURL, body)
	if err != nil {
		return err
	}
	req.Header.Set("Authorization", "Bearer "+token)
	resp, err := c.httpClient.Do(req)
	if err != nil {
		if ctx.Err() != nil {
			return ctx.Err()
		}
		return err
	}
	defer resp.Body.Close()

	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		limited, _ := io.ReadAll(io.LimitReader(resp.Body, 2048))
		if resp.StatusCode == http.StatusNotFound && (method == http.MethodGet || method == http.MethodHead) {
			return fmt.Errorf("%w: %s/%s", ErrObjectNotFound, bucket, key)
		}
		return fmt.Errorf("oss %s %s failed: status=%d body=%q", method, requestURL, resp.StatusCode, string(limited))
	}

	if method == http.MethodGet {
		f, err := os.Create(downloadPath)
		if err != nil {
			return err
		}
		_, copyErr := io.Copy(f, resp.Body)
		closeErr := f.Close()
		if copyErr != nil {
			_ = os.Remove(downloadPath)
			if ctx.Err() != nil {
				return ctx.Err()
			}
			return copyErr
		}
		if closeErr != nil {
			_ = os.Remove(downloadPath)
			return closeErr
		}
	}
	if err := ctx.Err(); err != nil {
		return err
	}
	return nil
}

func (c *HttpOssObjectClient) objectURL(bucket string, key string) string {
	segments := strings.Split(key, "/")
	escaped := make([]string, 0, len(segments))
	for _, segment := range segments {
		escaped = append(escaped, url.PathEscape(segment))
	}
	return c.baseURL + "/internal/file/" + url.PathEscape(bucket) + "/" + strings.Join(escaped, "/")
}

func validateObjectRef(bucket string, key string) error {
	if strings.TrimSpace(bucket) == "" {
		return fmt.Errorf("bucket is required")
	}
	if strings.TrimSpace(key) == "" {
		return fmt.Errorf("key is required")
	}
	if strings.HasPrefix(key, "/") {
		return fmt.Errorf("key must not start with '/'")
	}
	segments := strings.Split(key, "/")
	for _, segment := range segments {
		if segment == "" {
			return fmt.Errorf("key must not contain empty segments")
		}
		if segment == "." || segment == ".." {
			return fmt.Errorf("key segment must not be '.' or '..'")
		}
	}
	return nil
}
