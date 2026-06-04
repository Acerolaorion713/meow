# Search API

## API

`GET /api/search?q={keyword}&type=ALL&sort=RELEVANCE&page=1&size=20`

`Authorization` is optional. Anonymous requests return public results. Valid tokens add viewer state such as liked, saved, followed, and self. Invalid tokens return 401 through the JWT filter and are not downgraded to anonymous.

## Query Parameters

- `q`: required, trimmed length 1..100. Missing returns `40001`; blank or too long returns `40002`.
- `type`: `ALL`, `TUTORIAL`, `USER`, `COMMUNITY`; default `ALL`.
- `sort`: `RELEVANCE`, `LATEST`, `HOT`; default `RELEVANCE`.
- `page`: default `1`, must be `>= 1`.
- `size`: default `20`, range `1..50`.

## DTO

Response is `ApiResponse<SearchResponseDTO>`.

`SearchResponseDTO` contains `query`, `type`, `sort`, `items`, `page`, `size`, `total`, and `hasNext`. It does not expose per-type `counts`.

`SearchResultDTO` uses a sealed-like JSON shape:

- `type=TUTORIAL`: `tutorial` is present, `user` and `community` are null.
- `type=USER`: `user` is present.
- `type=COMMUNITY`: `community` is present.

Tutorial results use the search-specific tutorial card shape and add `community`. `stats` contains only `likeCount`, `commentCount`, and `saveCount`; search does not return `viewCount`.

Anonymous tutorial results return `viewerState: null`. Authenticated tutorial results return `viewerState: { liked, saved }`.

User results return `avatarUrl`, not `ResourceRef`, because the current `users` table stores only `avatar_url`. User counters are nested under `stats: { publishedTutorialCount, followerCount }`; viewer flags are nested under `viewerState: { followed, self }` and are `null` for anonymous requests.

Community results use a search-specific shape, not `CommunitySummaryDto`. Counters are nested under `stats: { tutorialCount, followerCount }`; `status` is not returned.

## Visibility

Tutorial 搜索只返回：

- PUBLISHED
- APPROVED
- community ACTIVE
- primary video READY

草稿、审核中、未转码完成、未发布教程都不会出现在搜索结果中。 Tutorial filtering also requires `tutorials.deleted_at IS NULL`, `communities.deleted_at IS NULL`, and a primary `videos` row with `role='PRIMARY'`, `status='READY'`, and `deleted_at IS NULL`.

User search only returns `users.status='ACTIVE'`.

Community search only returns `communities.status='ACTIVE'` and `deleted_at IS NULL`.

## Matching

Tutorial fields:

- `TITLE`: `tutorials.title`
- `SUMMARY`: `tutorials.summary`
- `AUTHOR_NICKNAME`: author nickname
- `COMMUNITY_NAME`: `communities.name`

User fields:

- `USERNAME`: `users.username`
- `NICKNAME`: `users.nickname`

Community fields:

- `COMMUNITY_NAME`: `communities.name`
- `COMMUNITY_SLUG`: `communities.slug`
- `COMMUNITY_DESCRIPTION`: `communities.description`

The MVP uses case-insensitive DB `LIKE` style matching. It does not do Chinese segmentation, spelling correction, synonym expansion, Markdown full-text, step search, comment search, or code-block search.

## Sorting

`RELEVANCE` uses deterministic integer scores:

- Tutorial title exact/prefix/contains: `100/80/60`
- Tutorial summary contains: `40`
- Tutorial author nickname/community name contains: `30`
- User nickname exact/prefix/contains: `100/80/60`
- User username contains: `30`
- Community name exact/prefix/contains: `100/80/60`
- Community description contains: `40`
- Community slug contains: `30`

Tie-break: `hotScore DESC`, latest publish/create time desc, then id desc.

`LATEST` sorts by published time for tutorials and created time for users/communities. Tie-break: `score DESC`, then id desc.

`HOT` is a DB MVP score:

- Tutorial: `likeCount * 5 + saveCount * 5 + commentCount * 3`
- User: `followerCount * 5 + publishedTutorialCount * 3`
- Community: `followerCount * 5 + tutorialCount * 3`

Tie-break: `score DESC`, latest activity/create time desc, then id desc.

## ALL Pagination

For `type=ALL`, the query layer fetches `page * size` candidates from Tutorial, User, and Community independently, then all candidates are merged, globally sorted, and sliced with `(page - 1) * size .. page * size`.

`total = tutorialTotal + userTotal + communityTotal`.

`hasNext = page * size < total`.

## E2E Data Flow

Search E2E must create searchable tutorials through the current Creator flow:

```text
create draft
-> PUT source
-> upload raw video
-> transcode
-> READY
-> submit-review
-> admin approve
-> PUBLISHED
```

Do not use the old `UPLOADED -> submit-review -> approve -> transcode` flow and do not SQL seed tutorials for black-box E2E.

## Test Commands

```bash
./mvnw -Dtest=Search*Test test
./mvnw -Dtest=P0PlaybackHomeApiTest,Community*Test,TutorialAuthoringApiTest test
./mvnw test
python3 -m py_compile backend/scripts/search-e2e/run_e2e.py
python3 -m py_compile backend/scripts/search-e2e/suites/search_api_e2e.py
```

If PostgreSQL is available:

```bash
python3 backend/scripts/search-e2e/run_e2e.py \
  --start-db \
  --start-backend \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

Report path:

```text
backend/target/search-e2e-reports/search-api-e2e-report.json
```

## Not Supported

- Markdown full-text search
- Step search
- Comment search
- Code-block search
- Search history
- Search suggestions
- Spelling correction
- Elasticsearch / OpenSearch
