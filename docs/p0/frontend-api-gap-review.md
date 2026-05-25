# P0 Frontend API Gap Review

## Current Backend Baseline

The current `main` backend already has enough foundation for the P0 Home and playback API vertical slice:

- `DataGateway` exposes query and transaction entry points, keeping controllers and application services away from mapper/database details.
- Content schema includes `tutorials`, `videos`, `video_tracks`, `resources`, `resource_upload_sessions`, `comments`, and tutorial media publication fields.
- Record schema includes `likes`, `saves`, `user_follows`, and `user_tutorial_progress`.
- Identity schema includes `users.avatar_url`.
- The missing piece is not table design, but P0 business API implementation across Resource, Workspace, Progress, Continue Learning, Home feed, and publish-on-media-ready.

## Current Frontend Calls

Home currently expects:

- `GET /api/tutorials?sort=RECOMMENDED&page=1&size=20`
- `GET /api/tutorials?keyword=xxx&sort=RECOMMENDED&page=1&size=20`
- `GET /api/me/continue-learning`

Workspace/Canvas currently expects:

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

## This Branch Scope

This branch implements the first P0 closed loop:

- Resource upload support for tutorial source, tutorial cover, and user avatar.
- Full Workspace DTO for Canvas playback.
- Playback Progress API.
- Continue Learning API.
- Home feed API.
- Publish-on-media-ready.

The following mutation APIs remain P0 follow-up work:

- `POST/DELETE /api/tutorials/{tutorialId}/like`
- `POST/DELETE /api/tutorials/{tutorialId}/save`
- `POST/DELETE /api/users/{userId}/follow`
- `GET/POST /api/tutorials/{tutorialId}/comments`

Until those mutations land, Workspace/Home DTOs may return default or aggregated state:

- `likeCount`, `saveCount`, `commentCount`, and `followerCount` use real aggregation when available, otherwise `0`.
- `liked`, `saved`, and `followed` use real records when available; anonymous or missing records return `false` or `null` depending on the DTO.
- Backend naming remains `saved`, `followed`, `saveCount`, and `followerCount`. It must not introduce `favorited`, `subscribed`, `favoriteCount`, or `subscriberCount`.

## Frontend Integration Notes

- The axios request interceptor must read `accessToken` from `localStorage["meow-auth"]` and inject `Authorization: Bearer <token>` for API requests.
- Do not attach the user JWT to `/file/**` OSS write-token requests. Those requests use resource write tokens.
- If an endpoint permits anonymous access but the request carries an invalid `Authorization` header, backend must return `401`; it must not silently downgrade to anonymous.
- `Workspace.source.url` must be directly fetchable by the browser. It must not be a bare private `/file/private/**` path without a read token or signed URL.
- Comments replies must always be `[]`, never omitted or `null`, when comments are implemented.
- Backend response fields are `saved`, `followed`, `saveCount`, and `followerCount`; frontend adapters should not expect `favorited` or `subscribed`.

## Source URL Strategy

P0 uses the `public_source_url` strategy:

- `tutorials.source_url` keeps the canonical uploaded source URL.
- `tutorials.public_source_url` is the browser-fetchable URL returned by Workspace.
- For P0, tutorial DSL/markdown source uploaded with `upload_tutorial_source` is stored under a public `/file/public/tutorials/{tutorialId}/source/...` URL so the frontend can fetch it directly.
- A private-source read-token or signed access URL strategy can be added later using the existing storage read-signing foundation.

This means P0 does not require `POST /api/resources/{resourceId}/access-url` for Workspace source fetch. If access-url is added later, it must return a URL that can actually be fetched, not just a placeholder string.

## Test Strategy

This branch should prefer MockMvc and DataGateway/service integration tests:

- Home feed pagination and filtering should seed enough tutorials to verify page metadata.
- Workspace tests should verify DTO aggregation and that `source.url` is fetchable.
- Progress and Continue Learning tests should verify the user journey from progress write to Home resume card.
- Resource tests should keep existing source video/subtitle behavior passing while adding source/cover/avatar coverage.

Heavy real-media E2E remains manual for this branch. The media runtime path is already covered by backend-media work, and this branch mainly adds business aggregation APIs. If needed, real-media can be run manually in WSL with `backend/scripts/media-e2e --mode real-media`.
