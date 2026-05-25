# P0 Frontend API Gap Review

## Backend Baseline

The current backend foundation is enough for the first P0 home/playback API loop:

- `DataGateway` already exposes query and transaction entry points, so controllers and application services do not need to import mappers directly.
- Content schema has `tutorials`, `videos`, `video_tracks`, `resources`, `resource_upload_sessions`, media pipeline fields, and tutorial source/cover fields.
- Record schema has `likes`, `saves`, `user_follows`, `user_tutorial_progress`, and `comments`.
- Identity schema has `users.avatar_url`.
- The missing work is vertical P0 API implementation for Resource, Workspace, Progress, Continue Learning, Home feed, and publish-on-media-ready.

## Current Frontend Calls

Home currently calls:

- `GET /api/tutorials?sort=RECOMMENDED&page=1&size=20`
- `GET /api/tutorials?keyword=xxx&sort=RECOMMENDED&page=1&size=20`
- `GET /api/me/continue-learning`

Workspace/Canvas currently calls:

- `GET /api/tutorials/{tutorialId}/workspace`
- `PATCH /api/tutorials/{tutorialId}/progress`
- `GET /api/tutorials/{tutorialId}/comments`
- `POST /api/tutorials/{tutorialId}/comments`
- `POST /api/tutorials/{tutorialId}/like`
- `DELETE /api/tutorials/{tutorialId}/like`
- `POST /api/tutorials/{tutorialId}/save`
- `DELETE /api/tutorials/{tutorialId}/save`
- `POST /api/users/{userId}/follow`
- `DELETE /api/users/{userId}/follow`

## Branch Scope

This branch implements only the first P0 loop:

- Resource upload support for tutorial source, tutorial cover, and user avatar.
- Full Workspace DTO for the playback canvas.
- Playback progress PATCH API.
- Continue Learning API.
- Home tutorial feed API.
- Publish-on-media-ready when an approved primary video becomes ready.

The following mutation APIs remain P0 follow-up work:

- `POST/DELETE /api/tutorials/{tutorialId}/like`
- `POST/DELETE /api/tutorials/{tutorialId}/save`
- `POST/DELETE /api/users/{userId}/follow`
- `GET/POST /api/tutorials/{tutorialId}/comments`

Until those mutations land, Workspace/Home DTOs may return default or aggregated state:

- `likeCount`, `saveCount`, `commentCount`, and `followerCount` use real aggregation when available; otherwise they return `0`.
- `liked`, `saved`, and `followed` use real viewer records when available; anonymous or missing records return `false` or `null` according to the DTO.
- Backend naming stays `saved`, `followed`, `saveCount`, and `followerCount`. Do not introduce `favorited`, `subscribed`, `favoriteCount`, or `subscriberCount`.

## Source File URL Strategy

P0 currently uses a public source strategy.

- `upload_tutorial_source` uploads directly to `/file/public/tutorials/{tutorialId}/source/{fileName}`.
- In this P0 implementation, `tutorials.source_url` and `tutorials.public_source_url` are both written to the same public URL.
- `Workspace.source.url` reads only `public_source_url`.
- If `public_source_url` is empty, Workspace does not fall back to `source_url` and must not expose a bare `/file/private/**` path.
- Browser `fetchText` must be able to GET `Workspace.source.url` directly.
- A normal P0 published tutorial should have source data. If legacy or abnormal data has no `public_source_url`, the backend omits `source`; the frontend should treat that as source unavailable.
- Private canonical source is a later enhancement. It should use either a private `source_url` plus public copy, or `POST /api/resources/{resourceId}/access-url` / read-token signed URL support.
- This branch does not implement `POST /api/resources/{resourceId}/access-url`.

## Frontend Integration Notes

- The axios request interceptor must read `accessToken` from `localStorage["meow-auth"]` and inject `Authorization: Bearer <token>` for API requests.
- Do not attach the user JWT to `/file/**` OSS write-token requests. Those requests use resource write credentials.
- If an endpoint allows anonymous access but the request carries an invalid `Authorization` header, the backend must return `401` instead of silently downgrading to anonymous.
- `Workspace.source.url` must be browser-fetchable and must not be a bare private `/file/private/**` URL.
- Comment replies must be `[]` after comments are implemented; they must not be omitted or returned as `null`.
- Backend responses use `saved`, `followed`, `saveCount`, and `followerCount`; frontend adapters should not expect `favorited` or `subscribed`.

## Home Sort Semantics

P0 accepts only these `sort` values:

- `RECOMMENDED`
- `LATEST`
- `HOT`

For P0, all three are allowed but currently degrade to latest published order. Recommendation and hot-score ranking are follow-up optimizations. Invalid sort values return `40002`.

## Test Strategy

This branch should rely on MockMvc and DataGateway/service integration tests:

- Home feed tests cover pagination, keyword filtering, anonymous access, invalid authorization, and DTO completeness.
- Workspace tests cover DTO aggregation and verify that `source.url` is fetchable when public source exists and hidden when only private source exists.
- Progress and Continue Learning tests cover the full user path from progress write to the continue-learning card.
- Resource tests keep existing source-video/subtitle behavior intact and add source/cover/avatar positive and permission-negative coverage.
- Publish tests cover media transaction behavior when approved primary video completion should or should not publish a tutorial.

Heavy real-media E2E stays manual for this branch because backend-media already covers the media runtime path. If needed, run it manually from WSL with `backend/scripts/media-e2e --mode real-media`.
