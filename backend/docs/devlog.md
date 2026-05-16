# OSS Devlog

This directory records OSS and credential migration changes.

## Index

1. [2026-04-17 - OSS V1 bootstrap](./devlog/2026-04-17-oss-v1-bootstrap.md)
2. [2026-04-24 - OSS hardening and test expansion](./devlog/2026-04-24-oss-hardening-and-test-expansion.md)
3. [2026-04-25 - OSS test layering and benchmark samples](./devlog/2026-04-25-oss-test-layering-and-bench-samples.md)
4. [2026-05-05 - OSS large file streaming tests](./devlog/2026-05-05-oss-large-file-streaming-tests.md)
5. [2026-05-05 - OSS write token JWKS](./devlog/2026-05-05-oss-write-token-jwks.md)
6. [2026-05-10 - OSS manifest streaming](./devlog/2026-05-10-oss-manifest-streaming.md)
7. [2026-05-11 - OSS manifest alignment](./devlog/2026-05-11-oss-manifest-alignment.md)
8. [2026-05-12 - OSS resume and GC](./devlog/2026-05-12-oss-resume-gc.md)
9. [2026-05-13 - OSS e2e integrity and persistence](./devlog/2026-05-13-oss-e2e-integrity-persistence.md)
10. [2026-05-14 - OSS JWKS delete lock manifest security](./devlog/2026-05-14-oss-jwks-delete-lock-manifest-security.md)
11. [2026-05-15 - Credential resource signing migration](./devlog/2026-05-15-credential-resource-signing.md)
12. [2026-05-16 - OSS GitLab CI/CD](./devlog/2026-05-16-oss-gitlab-ci-cd.md)

## Current Note

The credential migration entry has been updated for the corrected boundary: generic `tokenWrite` and `signRead` HTTP signing endpoints are removed, credential is internal-only, and OSS is data-plane verification plus object operations.
