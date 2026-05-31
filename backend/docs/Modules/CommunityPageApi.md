# Community Page API

This module provides the backend contract for the frontend community directory and community detail pages.

## APIs

- `GET /api/communities/overview`
  - Public, optional auth.
  - Returns `CommunityOverviewDto`.
- `GET /api/communities?view=ALL&page=1&size=24`
  - Public, optional auth.
  - `view` supports `ALL`, `HOT`, `LATEST`, `FOLLOWED`.
  - `FOLLOWED` requires login.
- `POST /api/communities`
  - Requires login.
  - Only `CREATOR` and `ADMIN` can create.
  - Returns `CommunityDetailDto`.
- `GET /api/communities/{communityIdOrSlug}`
  - Public, optional auth.
  - Supports numeric id or slug.
- `GET /api/communities/{communityIdOrSlug}/tutorials?page=1&size=20`
  - Public, optional auth.
  - Returns `PageResponse<CommunityTutorialDto>`.
- `POST /api/communities/{communityIdOrSlug}/follow`
  - Requires login.
  - Idempotent.
  - Returns `CommunityFollowStateDto`.
- `DELETE /api/communities/{communityIdOrSlug}/follow`
  - Requires login.
  - Idempotent.
  - Returns `CommunityFollowStateDto`.

## DTOs

```kotlin
data class CommunityOverviewDto(
    val communityCount: Long,
    val tutorialCount: Long,
    val followCount: Long,
)

data class CommunitySummaryDto(
    val id: Long,
    val slug: String,
    val name: String,
    val description: String?,
    val coverUrl: String?,
    val status: String,
    val followerCount: Long,
    val tutorialCount: Long,
    val followed: Boolean,
    val createdAt: OffsetDateTime,
    val updatedAt: OffsetDateTime,
    val latestTutorialPublishedAt: OffsetDateTime?,
)

typealias CommunityDetailDto = CommunitySummaryDto

data class CommunityFollowStateDto(
    val communityId: Long,
    val followed: Boolean,
    val followerCount: Long,
)

data class CommunityPageResponse(
    val items: List<CommunitySummaryDto>,
    val page: Int,
    val size: Int,
    val total: Long,
    val hasNext: Boolean,
)
```

`CommunityTutorialDto` is compatible with the home tutorial card shape and adds `community`.

```kotlin
data class CommunityTutorialDto(
    val id: Long,
    val title: String,
    val summary: String?,
    val cover: ResourceRefDto?,
    val durationMs: Long?,
    val publishedAt: String?,
    val author: HomeAuthorDto,
    val stats: TutorialStatsDto,
    val viewerState: HomeViewerStateDto?,
    val community: CommunityTutorialCommunityDto,
)
```

## Views

- `ALL`: active communities ordered by `created_at DESC, id DESC`.
- `LATEST`: same ordering as `ALL`.
- `HOT`: active communities ordered by follower count, tutorial count, latest tutorial publish time, created time, and id.
- `FOLLOWED`: active communities followed by the current user.

All public community reads only expose `status = ACTIVE` and `deleted_at IS NULL`.

## Id Or Slug

`communityIdOrSlug` is parsed as id when every character is numeric. Otherwise it is treated as a slug.

Archived, deleted, missing, or otherwise non-public communities return `40400`.

## Optional Auth

Public `GET /api/communities/**` endpoints are `permitAll`.

- No `Authorization` header: request proceeds as anonymous and `followed=false`.
- Valid bearer token: viewer-specific fields such as `followed` and tutorial `viewerState` are populated.
- Invalid bearer token: request returns `401`; it is not downgraded to anonymous.

Write endpoints still require authentication.

## Creation Rules

`CreateCommunityRequest` accepts `name`, `slug`, and `description`.

- `name`: trimmed, non-blank, max 100, globally unique.
- `slug`: trimmed, non-blank, max 100, `^[a-z0-9]+(?:-[a-z0-9]+)*$`, globally unique.
- Reserved slugs: `overview`, `search`, `me`.
- `description`: trimmed, blank becomes null, max 500.

The creator is inserted as `community_members.OWNER` in `content_db`. The creator is also followed through a separate idempotent `record_db` transaction. The API returns detail with `followed=true` and `followerCount=1`.

## Tutorial Feed

Community tutorial feed returns tutorials for the target active community only:

- `tutorials.status = PUBLISHED`
- `tutorials.review_status = APPROVED`
- `tutorials.deleted_at IS NULL`
- `communities.status = ACTIVE`
- `communities.deleted_at IS NULL`

Sorting is `published_at DESC, id DESC`. `viewCount` is currently `0`; likes, saves, comments, and viewer liked/saved state come from record readers.

## Error Codes

- `40002 PARAM_INVALID`: invalid view, page, size, name, slug, or description.
- `40003 REQUEST_BODY_INVALID`: malformed request body.
- `40101 ACCESS_TOKEN_MISSING`: auth is required but absent.
- `40102 ACCESS_TOKEN_INVALID`: invalid token.
- `40103 ACCESS_TOKEN_EXPIRED`: expired token.
- `40300 FORBIDDEN`: logged-in user lacks permission.
- `40400 NOT_FOUND`: community is missing or not publicly accessible.
- `40920 STATUS_INVALID`: state does not allow the operation.
- `40941 COMMUNITY_NAME_EXISTS`: duplicate community name.
- `40942 COMMUNITY_SLUG_EXISTS`: duplicate community slug.
- `50000 INTERNAL_SERVER_ERROR`: unexpected server failure.

## Boundaries

The call flow remains `Controller -> Service -> DataGateway -> Reader/TxExecutor/Mapper -> DB`.

Services read current authentication and perform API validation. DataGateway queries are read-only and do not read `SecurityContext`, handle HTTP, call OSS, or operate external systems. Cross-database reads are assembled in the query layer. Cross-database writes are split into content and record transactions.

## Not Supported

The current community page API does not support categories, search, rules, tags, online status, posts, members/admin lists, edit/delete community, or create-time cover upload.

## Frontend Notes

The frontend uses `frontend/src/api/real/communityRealApi.ts`. Public GET calls use optional auth on the client side, but backend still rejects invalid tokens. `CommunitySummaryDto` must expose `id`, not `communityId`. `CommunityTutorialDto` must remain compatible with the home tutorial DTO shape.

## Tests

Current verification:

- `./mvnw -Dtest=Community*Test test`: 8 run, 0 failures, 0 errors, 0 skipped.
- `./mvnw -Dtest=P0PlaybackHomeApiTest,TutorialAuthoringApiTest test`: 18 run, 0 failures, 0 errors, 0 skipped.
- `./mvnw -Dtest=ResourceServiceTest,MediaUploadToWorkspaceApiE2ETest test`: 18 run, 0 failures, 0 errors, 0 skipped.
- `./mvnw test`: 283 run, 0 failures, 0 errors, 2 skipped.

Community Python E2E:

- Script: `backend/scripts/community-e2e/run_e2e.py`
- Command:

```bash
python3 backend/scripts/community-e2e/run_e2e.py \
  --start-db \
  --start-backend \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

- Report: `backend/target/community-e2e-reports/community-api-e2e-report.json`
- Latest local result: passed, 42 steps, 0 failed steps.
- Media service: not required; the suite runs with `MEOW_MEDIA_ENABLED=false` by default and uses a local E2E publish fallback after real API authoring/upload/review steps when media submission is unavailable.
- Coverage: real HTTP auth, admin bootstrap login, optional auth invalid-token behavior, create/list/detail/follow/unfollow, community tutorial feed, and frontend DTO shape checks.
