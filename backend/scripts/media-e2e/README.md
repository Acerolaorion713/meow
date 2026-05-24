# Media E2E

This directory contains the Python black-box Media E2E suite. The path is:

```text
backend/scripts/media-e2e
```

The older OSS data-plane E2E remains under `backend/scripts/e2e`.

## Modes

- `fake`: real backend process and real HTTP APIs, with backend `FakeMediaClient`.
- `fake-uds`: Linux/WSL only, real backend `SocketMediaClient` talking to a Python fake media server over Unix Domain Socket.
- `real-media`: Linux/WSL only, real `media_service`, real `media.sock`, and real internal media file access.

The main path uses Auth API login, Resource API upload sessions, Resource-issued writeToken, real `/file/**` PUT, complete, review approve, media sync, and workspace playback checks.

## Commands

Fake mode:

```bash
python3 backend/scripts/media-e2e/run_e2e.py --mode fake --platform linux --start-db --start-backend --pg-user postgres --pg-password "$PGPASSWORD" --verbose
```

Fake UDS mode:

```bash
python3 -m venv backend/target/media-e2e-venv
backend/target/media-e2e-venv/bin/python -m pip install -r backend/scripts/e2e/requirements.txt grpcio-tools
backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py --mode fake-uds --platform linux --start-db --start-backend --pg-user postgres --pg-password "$PGPASSWORD" --verbose
```

Real media mode:

```bash
backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py --mode real-media --platform linux --start-db --start-backend --media-socket /tmp/meow-media.sock --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 --pg-user postgres --pg-password "$PGPASSWORD" --verbose
```

Auto-start real media mode:

```bash
backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py \
  --mode real-media \
  --platform linux \
  --start-db \
  --start-backend \
  --start-media \
  --media-socket "$(pwd)/backend/target/media-e2e/media.sock" \
  --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

`real-media` fails fast if the socket or fixture is missing. Do not mark it as passed unless a real `media_service` processed the pipeline and the public playback objects were readable through `/file/**`.

## Real Media Auto Start

`--start-media` starts the Go `media_service` from the repository `media/` directory. Manual socket mode remains available: without `--start-media`, `real-media` requires `--media-socket` to already exist and be connectable.

Real media parameters:

- `--start-media`: start real `media_service` automatically.
- `--media-command`: command run from `media/`; default is `go run ./cmd/media_service`.
- `--media-home`: `MEOW_MEDIA_HOME`; default is `backend/target/media-e2e/media-home`.
- `--media-state-path`: `MEOW_MEDIA_STATE_PATH`; default is `<media-home>/state/media.db`.
- `--media-storage-backend`: `MEOW_MEDIA_STORAGE_BACKEND`; default is `oss`. Only `oss` counts as real-media OSS acceptance.
- `--keep-media`: leave the auto-started media process running.
- `--keep-env`: preserve backend/media processes, storage, socket, logs, and runtime directories for debugging.
- `--media-start-timeout-seconds`: wait time for `media.sock` to become connectable; default is 60.
- `--media-log-dir`: optional log directory; default is `backend/target/media-e2e-reports`.

Auto-start preflight checks:

- Linux/WSL platform.
- `media/` directory exists.
- Go toolchain exists when the command starts with `go`.
- Existing socket is not already owned by another running media process.
- Fixture video exists, or `ffmpeg` is available so the script can generate it.

Auto-start env alignment:

- backend receives `MEOW_MEDIA_ENABLED=true`, `MEOW_MEDIA_SYNC_ENABLED=true`, and `MEOW_MEDIA_SOCKET_PATH=<media.sock>`.
- media receives `MEOW_MEDIA_HOME`, `MEOW_MEDIA_SOCKET_PATH`, `MEOW_MEDIA_STATE_PATH`, and `MEOW_MEDIA_STORAGE_BACKEND=oss`.
- media receives `MEOW_MEDIA_OSS_ENDPOINT=<backend-url>` and `MEOW_MEDIA_OSS_INTERNAL_BASE_URL=<backend-url>/internal/file`.
- Resource writeToken signing uses the e2e credential key.
- Media internal token signing uses a separate e2e media key: issuer `meow-media-e2e`, audience `meow-oss-internal`, kid `e2e-media-internal-key-1`.
- backend verifies `/internal/file/**` with the matching media internal JWKS.

Pass criteria:

- `media.sock` exists and accepts a Unix Domain Socket connection.
- backend uses `SocketMediaClient`.
- `submit_pipeline` succeeds against real media.
- media reads private raw source through `/internal/file/**`.
- media writes public HLS, poster, and WebVTT outputs.
- sync makes the DB video READY.
- workspace returns playback, poster, and subtitle URLs.
- public `/file/**` GET succeeds for playback, poster, and subtitle output.

Failure diagnosis:

- `go executable was not found`: install Go or pass a working `--media-command`.
- `media socket did not become connectable`: inspect `media.out.log` and `media.err.log`.
- internal token invalid: check issuer, audience, kid, private key, and backend media JWKS.
- storage mismatch: confirm media uses `oss`, backend URL is reachable, and `/internal/file/**` points to the same backend.
- fixture invalid or missing: provide `tiny.mp4` or install `ffmpeg`; the generator creates an 8-second 320x180 H.264/AAC MP4 so cover extraction and HLS generation are stable.
- pipeline failed or output missing: inspect backend logs, media logs, workspace response, and public output URLs.

## Dependencies

Install the existing OSS E2E Python dependencies:

```bash
python3 -m pip install -r backend/scripts/e2e/requirements.txt
```

`fake-uds` additionally needs protobuf generation through `grpcio-tools` or `protoc`. On Ubuntu/WSL, a venv is the safest path:

```bash
python3 -m venv backend/target/media-e2e-venv
backend/target/media-e2e-venv/bin/python -m pip install -r backend/scripts/e2e/requirements.txt grpcio-tools
```

## 2026-05-24 Real Media Status

Auto-start command was exercised in WSL/Linux with Go and ffmpeg on the PATH:

```bash
env PATH=/usr/local/go/bin:/usr/bin:/bin:/usr/sbin:/sbin backend/target/media-e2e-venv/bin/python backend/scripts/media-e2e/run_e2e.py --mode real-media --platform linux --start-db --start-backend --start-media --media-socket /home/funare/Meow/backend/target/media-e2e/media.sock --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 --pg-user postgres --pg-password funare --verbose
```

Result: PASS.

The run started a real backend and a real Go `media_service`, created a connectable `media.sock`, submitted a real pipeline, read private source/subtitle inputs through `/internal/file/**`, produced public HLS/poster/WebVTT outputs, synced the DB to READY, verified workspace playback URLs, and successfully fetched playback, poster, and subtitle output through public `/file/**`.
