# P0 Test Plan

## Correctness

Default correctness coverage remains in `src/test` and runs with:

```bash
cd backend
./mvnw test
```

This suite covers API contracts, error codes, DataGateway integration, Resource Control Plane, Home/Workspace DTOs, progress, interactions, and comments. Perf and stress tests are explicitly excluded from default Surefire by tags.

## Perf

Perf tests live in `backend/src/perfTest` and use `@Tag("perf")`.

```bash
./mvnw test -Pperf-tests -Dtest=HomeFeedPerformanceTest
./mvnw test -Pperf-tests -Dtest=WorkspacePerformanceTest
```

Metrics printed as `P0_METRIC`:

- `avg`: average latency.
- `p50`: median latency.
- `p95`: 95th percentile latency.
- `p99`: 99th percentile latency.
- `max`: slowest request.
- `throughput`: completed calls per second.
- `errors`: non-2xx response count.

Perf tests avoid fixed latency gates. The sanity gate is no errors plus valid response shape.

## Stress

Stress tests live in `backend/src/stressTest` and use `@Tag("stress")`.

```bash
./mvnw test -Pstress-tests -Dtest=TutorialProgressStressTest,ResourceStableUrlStressTest,InteractionStressTest,CommentsStressTest
```

Coverage:

- progress concurrent upsert and unique `(user_id, tutorial_id)`.
- stable Resource URL upload-session reuse.
- like/save/follow concurrent idempotency.
- comments/replies concurrent create and list behavior.

## Black-Box P0 E2E

```bash
python3 -m venv backend/target/p0-e2e-venv
backend/target/p0-e2e-venv/bin/python -m pip install --upgrade pip
backend/target/p0-e2e-venv/bin/python -m pip install -r backend/scripts/e2e/requirements.txt

backend/target/p0-e2e-venv/bin/python backend/scripts/p0-e2e/run_e2e.py \
  --start-db \
  --start-backend \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

The suite runs a real backend process, real HTTP requests, PostgreSQL schemas, and `/file/**` upload paths. It covers register/login, avatar/source/cover upload, Home, Workspace, progress, continue-learning, like/save/follow, comments, Resource Control Plane, and invalid Authorization.

It does not duplicate Media E2E. It seeds READY playback records directly and leaves real media runtime validation to `backend/scripts/media-e2e`.

## CI

Perf, stress, and P0 E2E are manual suites. They should not be added to blocking default CI unless explicitly requested.
