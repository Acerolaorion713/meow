# Admin Review API

Admin Review provides the backend read side for the review center. It reuses the existing tutorial-level review actions and does not persist step-level review state.

## API List

Implemented:

- `GET /api/admin/reviews/overview`
- `GET /api/admin/reviews`
- `GET /api/admin/reviews/{tutorialId}`
- `GET /api/admin/reviews/{tutorialId}/structure-check`
- `GET /api/admin/reviews/{tutorialId}/records`

Reused existing actions:

- `POST /api/tutorials/{tutorialId}/review/approve`
- `POST /api/tutorials/{tutorialId}/review/reject`

Not implemented in this module:

- admin duplicate approve/reject routes
- step approve/reject/note routes
- source edit, subtitle upload, transcode, assign, lock routes under `/api/admin/reviews/**`

## Permissions

All `/api/admin/**` review endpoints require login and `ROLE_ADMIN`.

- Missing/invalid token returns existing `401xx` authentication errors.
- Authenticated non-admin users return `40300`.
- Service methods still explicitly check admin role even when controller methods use `@PreAuthorize`.

## Query Scope

Overview counts non-deleted tutorials by `review_status`:

- `PENDING_REVIEW`
- `APPROVED`
- `REJECTED`

It does not count `DRAFT`, `WITHDRAWN`, or deleted tutorials.

List returns tutorials with:

- `deleted_at IS NULL`
- `review_status IN (PENDING_REVIEW, APPROVED, REJECTED)`
- `status NOT IN (ARCHIVED, DELETED)`
- primary video `READY`
- `playback_url` present
- `duration_ms` present
- source URL present and source resource `READY`

Invalid video/source rows are skipped in list, while overview still follows the status-count rule.

## DTO

Responses follow the review center contract:

- `AdminReviewOverviewDTO`
- `AdminReviewListItemDTO`
- `AdminReviewDetailDTO`
- `AdminReviewVideoDTO`
- `AdminVideoTrackDTO`
- `AdminStructureCheckDTO`
- `AdminStructureIssueDTO`
- `AdminParsedStepDTO`
- `AdminReviewRecordDTO`

Pagination uses the existing `PageResponse<T>` shape:

- `items`
- `page`
- `size`
- `total`
- `hasNext`

## Structure Check

`GET /structure-check` and detail use the same analyzer. The analyzer reads Markdown through `StorageObjectClient` in service code and does not write database state.

Rules:

- `markdown.status` is `SUCCESS` unless an ERROR issue exists.
- Steps are parsed from `##` headings.
- Metadata blocks before a step can contain timestamps and `>- brief <-`.
- Legacy `[00:00 - 00:01]` timestamps are accepted.
- Gaps over 5000 ms produce `STEP_TIMESTAMP_GAP`.
- Missing READY VTT track returns subtitle `NOT_UPLOADED` INFO.
- Missing cover returns `COVER_NOT_UPLOADED` INFO.

Step-level review status remains frontend memory only.

## URL Signing

Admin detail returns fetchable URLs:

- `/file/private/**` source URLs are signed with `expires` and `sign`.
- private VTT URLs are signed.
- public playback URLs are returned unchanged.

The frontend must not construct `/file/**` URLs itself.

## Error Codes

- `40002`: invalid query parameter or invalid reject reason
- `401xx`: missing, invalid, or expired token
- `40300`: authenticated user is not admin
- `40400`: tutorial not found, deleted, or outside review scope
- `40936`: source/video/playback/duration not ready
- `40937`: unexpected processing state

## Review Actions

Approve/reject continue to use the existing tutorial review routes and transactions. Approve additionally validates:

- tutorial is `PENDING_REVIEW`
- primary video is `READY`
- playback URL exists
- duration exists
- source URL exists and source resource is `READY`

Approve publishes directly and writes an `APPROVE` record. Reject moves the tutorial back to draft/rejected state and writes a `REJECT` record.

## E2E

```bash
python3 backend/scripts/admin-review-e2e/run_e2e.py \
  --start-db \
  --start-backend \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

Report:

```text
backend/target/admin-review-e2e-reports/admin-review-api-e2e-report.json
```

## Module Boundaries

- Creator prepares drafts, source, video, subtitle, and submit-review.
- Admin Review exposes the read-only review workbench and tutorial-level approve/reject.
- Search reads published public results only. It does not depend on Admin Review read APIs.
