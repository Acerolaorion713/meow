# Creator Authoring API

Creator authoring uses authoring-stage transcode:

`upload raw video -> authoring transcode -> video READY -> preview-workspace -> submit-review -> admin approve -> tutorial PUBLISHED`

`READY` means the draft video can be previewed and submitted. It does not publish the tutorial. Only admin approval changes a tutorial to `PUBLISHED`.

## APIs

- `POST /api/tutorials` creates a draft and primary video.
- `PATCH /api/tutorials/{tutorialId}` updates editable drafts.
- `DELETE /api/tutorials/{tutorialId}` soft deletes editable drafts.
- `GET /api/me/tutorials` returns authoring list items. Supports `status`, `reviewStatus`, `keyword`, `page`, `size`, `sort=CREATED_DESC|UPDATED_DESC|PUBLISHED_DESC`.
- `GET /api/me/tutorials/{tutorialId}` returns authoring detail.
- `GET /api/me/tutorials/{tutorialId}/source` reads canonical private Markdown.
- `PUT /api/me/tutorials/{tutorialId}/source` writes canonical private Markdown to `/file/private/tutorials/{tutorialId}/source/tutorial.md`.
- `POST /api/me/tutorials/{tutorialId}/source/validate` validates Markdown.
- `POST /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode` starts authoring transcode.
- `GET /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode-status` reads video and latest pipeline status.
- `POST /api/me/tutorials/{tutorialId}/videos/{videoId}/retry-transcode` retries failed transcode.
- `GET /api/me/tutorials/{tutorialId}/preview-workspace` returns draft preview data.
- `POST /api/tutorials/{tutorialId}/submit-review` freezes content for review.
- `POST /api/tutorials/{tutorialId}/withdraw-review` withdraws pending review.
- `POST /api/tutorials/{tutorialId}/review/reject` rejects pending review.
- `POST /api/tutorials/{tutorialId}/review/approve` publishes a READY pending tutorial.

## DTOs

List returns `AuthoringTutorialListItemDTO` with `community`, `primaryVideo`, `hasSource`, and `hasSubtitle`.

Detail returns `AuthoringTutorialDetailDTO` with `coverUrl`, `sourceUrl`, `publicSourceUrl`, `publishedAt`, `community`, full `primaryVideo`, and `tracks`.

Source returns `tutorialId`, `sourceUrl`, `content`, `contentType`, and `updatedAt`.

Transcode status returns `tutorialId`, `videoId`, `status`, `pipelineStatus`, `pipelineId`, playback/poster fields, dimensions, media timestamps, and `errorMessage`.

Preview returns tutorial detail, author profile (`id`, `nickname`, `avatar`), READY video, source content, fetchable tracks, empty stats, and empty viewer state.

## Source Rules

`PUT source` is allowed only for the author or admin while the tutorial is editable: `status=DRAFT` and `reviewStatus in DRAFT|REJECTED|WITHDRAWN`.

The backend prechecks author/admin permission and editable status before writing any storage object. It then writes the canonical object through `StorageObjectClient`, upserts a READY `TUTORIAL_SOURCE` resource, and updates `tutorials.source_url`. The transaction keeps the same permission/status checks as a concurrency guard. Failed precheck requests must not create or replace `/file/private/tutorials/{tutorialId}/source/tutorial.md`. The endpoint does not write `public_source_url`.

Validation MVP checks non-empty content, at least one step heading, timestamp range syntax, `end > start`, and duration bounds when video duration exists. Missing optional media can be warnings.

## Upload Compatibility

Recommended raw video upload:

`resourceType=VIDEO`, `ownerType=VIDEO`, `ownerId=primaryVideo.id`, `purpose=upload_source_video`

Legacy compatible upload:

`resourceType=VIDEO`, `ownerType=TUTORIAL`, `ownerId=tutorialId`, `purpose=upload_source_video`

Both paths store the final resource owner as `VIDEO` and write `/file/private/videos/{videoId}/raw/source.{ext}`. Complete marks the video `UPLOADED`.

Subtitle upload complete currently marks subtitle tracks `UPLOADED`. Uploaded VTT files are not promoted directly to `READY` in this flow yet; they become previewable after the media/subtitle pipeline writes `vtt_url` and marks the track `READY`.

## Transcode

Transcode is allowed only for author/admin on editable tutorials, and only when video status is `UPLOADED` or `FAILED`. `PROCESSING` maps to `40937 RESOURCE_PROCESSING`; missing raw source maps to upload/resource readiness errors.

When `meow.media.enabled=true`, the authoring endpoint submits to the existing media orchestration service. When `meow.media.enabled=false`, local/test fallback creates deterministic READY outputs under `/file/public/videos/{videoId}/`, marks the pipeline `SUCCEEDED`, and does not represent real media runtime validation. Real runtime validation remains in media E2E.

## Review State

`submit-review` requires READY primary video and READY source resource. It no longer accepts merely uploaded raw video.

`approve` requires admin, `reviewStatus=PENDING_REVIEW`, and READY primary video. It writes `APPROVED`, `PUBLISHED`, `published_at`, review metadata, and an APPROVE review record. It no longer submits or repeats media transcode.

## URL Semantics

Private source and raw subtitle URLs are canonical storage references. Detail DTOs expose canonical URLs for authoring state inspection.

`preview-workspace.tracks` returns fetchable subtitle URLs. Public `vttUrl` values are returned as-is; private `/file/private/**` `vttUrl` values are signed with `expires` and `sign` query parameters. Frontend preview must not fetch unsigned private URLs directly.

Public playback/poster outputs are under `/file/public/videos/{videoId}/`.

## Errors

- `40002 PARAM_INVALID`: invalid sort, source content, timestamp, or params.
- `40300 FORBIDDEN`: non-author/non-admin access or non-admin review.
- `40400 NOT_FOUND`: missing/inaccessible tutorial, video, track, community, or source.
- `40920 STATUS_INVALID`: illegal tutorial or review transition.
- `40936 RESOURCE_NOT_READY`: source/video/subtitle not ready, preview/submit/approve without READY video.
- `40937 RESOURCE_PROCESSING`: active media pipeline or media submit failure.
- `40938 UPLOAD_NOT_COMPLETED`: raw source upload not complete.

## Verification

Useful JVM commands:

```bash
./mvnw -Dtest=TutorialAuthoringApiTest,TutorialReviewApproveTest test
./mvnw -Dtest=ResourceServiceTest,P0PlaybackHomeApiTest,Community*Test test
./mvnw test
```

Creator E2E should follow the same flow: create draft, PUT source, upload raw video with `ownerType=VIDEO`, transcode, wait READY, preview, submit, approve, then verify home/workspace.

Remaining item: dedicated Creator black-box E2E scripts have not been added yet.
