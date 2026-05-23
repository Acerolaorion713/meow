# Media E2E

`backend/scripts/media-e2e` is the Python black-box E2E suite for the Media upload-to-workspace closure. It is intentionally separate from `backend/scripts/e2e`, which remains the OSS data-plane E2E suite.

## Coverage

Modes:

- `fake`: Windows/CI friendly. Starts the real backend, uses real HTTP APIs and a backend `FakeMediaClient`. It validates Resource upload sessions, real `/file/**` PUT with backend-issued writeToken, complete, review approve, media sync, and workspace playback DTO. Fake media registers DB outputs but does not write public HLS/poster objects.
- `fake-uds`: Linux/WSL only. Starts a Python Unix Domain Socket fake media server and configures the backend to use the real `SocketMediaClient` with protobuf frame transport.
- `real-media`: Linux/WSL only. Uses a real `media_service`, real `media.sock`, real `/internal/file/**` media internal token flow, and verifies public playback objects are readable.

Main path:

```text
POST /api/auth/login
POST /api/resources/upload-sessions
PUT  /file/**
POST /api/resources/upload-sessions/{uploadSessionId}/complete
POST /api/tutorials/{tutorialId}/review/approve
POST /api/media/pipelines/{pipelineId}/sync
GET  /api/tutorials/{tutorialId}/workspace
```

Negative checks include invalid `Authorization` on public workspace (`401`), non-owner upload session creation (`403`), non-admin review approve (`403`), and non-admin media sync (`403`).

## Run

Install Python dependencies used by the OSS E2E suite:

```bash
python -m pip install -r backend/scripts/e2e/requirements.txt
```

Windows fake:

```powershell
python backend/scripts/media-e2e/run_e2e.py --mode fake --platform windows --start-db --start-backend --pg-user postgres --pg-password <password>
```

WSL/Linux fake UDS:

```bash
python backend/scripts/media-e2e/run_e2e.py --mode fake-uds --platform linux --start-db --start-backend --pg-user postgres --pg-password "$PGPASSWORD"
```

WSL/Linux real media:

```bash
python backend/scripts/media-e2e/fixtures/generate_tiny_video.py backend/scripts/media-e2e/fixtures/tiny.mp4
python backend/scripts/media-e2e/run_e2e.py --mode real-media --platform linux --start-db --start-backend --media-socket /tmp/meow-media.sock --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 --pg-user postgres --pg-password "$PGPASSWORD"
```

Wrapper scripts are also provided:

- `scripts/run_windows_fake.ps1`
- `scripts/run_linux_fake_uds.sh`
- `scripts/run_linux_real_media.sh`

## Parameters

`run_e2e.py` supports:

- `--mode fake|fake-uds|real-media`
- `--platform auto|windows|linux`
- `--backend-url`, default `http://localhost:18080`
- `--start-db`, recreate and initialize e2e PostgreSQL databases
- `--start-backend`, start Spring Boot from `backend/`
- `--skip-build`, skip `mvnw -DskipTests package`
- `--media-socket`, required for `real-media`, optional for `fake-uds`
- `--fixture-video`, required for `real-media`
- `--fixture-subtitle`, default `fixtures/zh.srt`
- `--keep-running`, leave backend running after the test
- `--verbose`
- `--timeout-seconds`, default `180`
- `--profile`, default `e2e`
- `--pg-host`, `--pg-port`, `--pg-user`, `--pg-password`

## Database

There is no docker compose file in this repository. `--start-db` follows the existing OSS E2E style: PostgreSQL must already be running and reachable by `psql`; the script recreates these databases and applies schemas:

- `meow_e2e`: identity schema
- `meow_content_e2e`: content/media/resource schema plus PostgreSQL partial indexes
- `meow_record_e2e`: record schema
- `meow_storage_e2e`: OSS storage schema

The backend receives matching `MEOW_E2E_*_DB_URL` environment variables. Storage files are written under `backend/target/media-e2e-storage` and temp files under `backend/target/media-e2e-temp`. Backend logs are written to `backend/target/media-e2e-reports`.

## Auth And Credentials

The Media E2E main path does not construct user JWTs and does not construct OSS writeTokens.

- Users are created through `POST /api/auth/register`.
- Access tokens are obtained through `POST /api/auth/login`.
- Test users use password `123456`.
- Default usernames are unique per run with prefixes `media_author_`, `media_admin_`, and `media_other_`.
- The admin account is promoted by seed SQL before logging in again, so the access token contains `ADMIN`.
- Resource writeTokens are obtained only from `POST /api/resources/upload-sessions`.
- `/file/**` PUT uses `Authorization: Bearer <writeToken>` returned by Resource API.
- In `real-media`, `/internal/file/**` access is performed by the real `media_service`; the Python E2E does not call `/internal/file/**` as the main path.

The e2e profile uses a local test RSA credential key pair under `backend/e2e/keys`. If missing, the script generates:

- `credential-private-encrypted.pem`
- `credential-jwks.json`

The test private key is for local/e2e only. Production private keys must not be committed. The e2e issuer, audience, purpose, and action are configured so `CredentialService` signs RS256 writeTokens accepted by the OSS verifier.

The existing OSS E2E scripts may still construct low-level tokens because they test the OSS verifier directly. Media E2E deliberately does not reuse that pattern.

## Fake UDS

`fake-uds` generates Python protobuf from `media/proto/media_service.proto` into `backend/target/media-e2e-python-proto`. It requires either `grpcio-tools` or `protoc`.

The frame protocol is:

```text
4-byte big-endian length + protobuf MediaRpcRequest/MediaRpcResponse bytes
```

The fake UDS server supports:

- `submit_pipeline` -> `QUEUED`
- `get_pipeline_status` -> `SUCCEEDED`
- `list_pipeline_events`
- `cancel_pipeline`

## Real Media

`real-media` fails fast if the socket or fixture video is missing. Prepare:

- WSL/Linux
- running real `media_service`
- reachable `media.sock`
- backend configured with `MEOW_MEDIA_ENABLED=true`, `MEOW_MEDIA_SYNC_ENABLED=true`, `MEOW_MEDIA_SOCKET_PATH=<media.sock>`
- working `/internal/file/**` media internal token setup
- local OSS storage readable/writable by backend and media_service
- a real tiny MP4 fixture

The run verifies workspace URLs and attempts public GETs for playback, poster, and subtitle outputs.

## Troubleshooting

- `psql` missing or connection refused: start PostgreSQL and pass `--pg-*` parameters.
- Backend not ready: check `target/media-e2e-reports/backend.out.log` and `backend.err.log`.
- Auth failed: verify e2e schemas were recreated and the backend is using profile `e2e`.
- Complete upload HEAD failed: check that `/file/**` PUT used the Resource API writeToken and returned HTTP 200.
- Invalid token 401: expected for public workspace when an invalid `Authorization` header is supplied.
- `media.sock` missing: required for `real-media`; optional fake-UDS socket is created by the script.
- Protobuf generation failed: install `grpcio-tools` or `protoc`.
- Media internal token invalid: real `media_service` and backend internal-auth JWKS/issuer/audience must match.
- Workspace has no playbackUrl: inspect media pipeline status and backend logs.

## Relationship To JUnit

JUnit tests cover service, DataGateway, MockMvc, and fake service-level behavior. This Python suite covers real backend process + real HTTP + real `/file/**` PUT. `real-media` is intentionally opt-in and is not part of normal `mvnw test`.
