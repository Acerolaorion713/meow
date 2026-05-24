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

`real-media` fails fast if the socket or fixture is missing. Do not mark it as passed unless a real `media_service` processed the pipeline and the public playback objects were readable through `/file/**`.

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
