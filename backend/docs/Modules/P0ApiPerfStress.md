# P0 API Perf / Stress

P0 perf and stress tests live outside the default test suite:

- Perf: `src/perfTest`, tagged `@Tag("perf")`, run with `-Pperf-tests`.
- Stress: `src/stressTest`, tagged `@Tag("stress")`, run with `-Pstress-tests`.
- Default `./mvnw test` excludes `perf,stress`.

## Commands

```bash
./mvnw test
./mvnw test -Pperf-tests -Dtest=HomeFeedPerformanceTest
./mvnw test -Pperf-tests -Dtest=WorkspacePerformanceTest
./mvnw test -Pstress-tests -Dtest=TutorialProgressStressTest,ResourceStableUrlStressTest,InteractionStressTest,CommentsStressTest
```

## Perf Coverage

`HomeFeedPerformanceTest`

- Seeds at least `p0.home.feed.size` published READY tutorials, default `500`.
- Exercises anonymous feed, logged-in viewerState feed, keyword search, pagination, and `LATEST` / `HOT` / `RECOMMENDED`.
- Config: `-Dp0.home.feed.size=1000 -Dp0.home.feed.iterations=100 -Dp0.home.feed.pageSize=20`.

`WorkspacePerformanceTest`

- Seeds published READY tutorials with author avatar, cover, source, playback, tracks, likes, saves, comments, follows, and progress.
- Exercises anonymous, logged-in, and author workspace reads.
- Config: `-Dp0.workspace.tutorials=20 -Dp0.workspace.iterations=100`.

Perf output is printed as `P0_METRIC` with `avg`, `p50`, `p95`, `p99`, `max`, `throughput`, and `errors`. Perf tests assert zero errors and basic response sanity only; they avoid fixed latency thresholds.

## Stress Coverage

`TutorialProgressStressTest`

- Concurrent PATCH progress for same user/tutorial, many users/same tutorial, and same user/many tutorials.
- Verifies no 500, final progress is readable, and `unique(user_id, tutorial_id)` remains intact.
- Config: `-Dp0.progress.concurrency=50 -Dp0.progress.requests=200`.

`ResourceStableUrlStressTest`

- Concurrent upload-session creation for `upload_tutorial_source`, `upload_cover`, and `upload_avatar`.
- Verifies stable URL resource reuse, multiple sessions, no DuplicateKey 500, and READY metadata is not overwritten by later session creation.
- Config: `-Dp0.resource.concurrency=50 -Dp0.resource.requests=200`.

`InteractionStressTest`

- Concurrent like/save/follow enable, disable, and mixed toggles.
- Verifies no 500, counts do not inflate, and Home/Workspace remain readable.
- Config: `-Dp0.interaction.concurrency=50 -Dp0.interaction.requests=200`.

`CommentsStressTest`

- Concurrent top-level comments, replies, nested replies, list/create mix, and invalid parent/content checks.
- Verifies no 500, `root_id` consistency, `replyCount`, hidden comments filtering, and `replies` arrays.
- Config: `-Dp0.comments.concurrency=30 -Dp0.comments.requests=100`.

## Black-Box P0 E2E

Run:

```bash
backend/target/p0-e2e-venv/bin/python backend/scripts/p0-e2e/run_e2e.py \
  --start-db \
  --start-backend \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

The P0 E2E suite covers register/login, avatar/source/cover upload through `/file/**`, seeded READY playback, Home, Workspace, progress, continue-learning, like/save/follow, comments, Resource Control Plane, and invalid Authorization behavior.

It reuses `backend/scripts/e2e` PostgreSQL schema/server helpers and writes reports to `backend/target/p0-e2e-reports/`. It does not replace OSS E2E or Media E2E; Media readiness is seeded directly so this stage does not re-validate real media runtime.

## Notes

- HOT and RECOMMENDED remain P0 fallback ordering and are not recommendation-algorithm acceptance tests.
- `DELETE /api/resources/{id}` soft deletes resource metadata only. It does not physically delete OSS objects and does not clear business URL references such as tutorial cover/source or user avatar fields.
- Perf/stress jobs are intended for manual local or CI execution and should not block default CI unless explicitly requested.
