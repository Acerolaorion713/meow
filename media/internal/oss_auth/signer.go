package oss_auth

import (
	"context"
	"crypto/rsa"
	"fmt"
	"slices"
	"time"

	"github.com/golang-jwt/jwt/v5"
)

var allowedActions = []string{"oss:GetObject", "oss:PutObject", "oss:HeadObject", "oss:DeleteObject"}

type MediaInternalTokenClaims struct {
	Action string `json:"action"`
	Bucket string `json:"bucket"`
	Key    string `json:"key"`
	jwt.RegisteredClaims
}

type MediaInternalTokenSigner struct {
	issuer     string
	audience   string
	keyID      string
	subject    string
	ttl        time.Duration
	privateKey *rsa.PrivateKey
	now        func() time.Time
}

type MediaInternalTokenSignerConfig struct {
	Issuer     string
	Audience   string
	KeyID      string
	TTL        time.Duration
	PrivateKey *rsa.PrivateKey
	Now        func() time.Time
}

func NewMediaInternalTokenSigner(config MediaInternalTokenSignerConfig) (*MediaInternalTokenSigner, error) {
	if config.PrivateKey == nil {
		return nil, fmt.Errorf("media internal token signer requires private key")
	}
	if config.Issuer == "" {
		return nil, fmt.Errorf("media internal token signer requires issuer")
	}
	if config.Audience == "" {
		return nil, fmt.Errorf("media internal token signer requires audience")
	}
	if config.KeyID == "" {
		return nil, fmt.Errorf("media internal token signer requires key id")
	}
	if config.TTL < 30*time.Second || config.TTL > 7*24*time.Hour {
		return nil, fmt.Errorf("media internal token ttl must be in [30s, 168h]")
	}
	nowFn := config.Now
	if nowFn == nil {
		nowFn = func() time.Time { return time.Now().UTC() }
	}
	return &MediaInternalTokenSigner{
		issuer: config.Issuer, audience: config.Audience, keyID: config.KeyID, subject: "oss-media-worker", ttl: config.TTL,
		privateKey: config.PrivateKey, now: nowFn,
	}, nil
}

func (s *MediaInternalTokenSigner) SignToken(ctx context.Context, action string, bucket string, key string) (string, error) {
	if err := ctx.Err(); err != nil {
		return "", err
	}
	if action == "" || bucket == "" || key == "" {
		return "", fmt.Errorf("action, bucket, and key are required")
	}
	if !slices.Contains(allowedActions, action) {
		return "", fmt.Errorf("action %q is not allowed", action)
	}
	now := s.now()
	claims := MediaInternalTokenClaims{
		Action: action,
		Bucket: bucket,
		Key:    key,
		RegisteredClaims: jwt.RegisteredClaims{
			Issuer:    s.issuer,
			Subject:   s.subject,
			Audience:  jwt.ClaimStrings{s.audience},
			IssuedAt:  jwt.NewNumericDate(now),
			ExpiresAt: jwt.NewNumericDate(now.Add(s.ttl)),
		},
	}
	token := jwt.NewWithClaims(jwt.SigningMethodRS256, claims)
	token.Header["kid"] = s.keyID
	return token.SignedString(s.privateKey)
}
