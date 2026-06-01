# 创作中心 Authoring API 文档

## 1. 模块定位

创作中心用于支持：

```text
/creator
  我的投稿列表。

/creator/new
  新建教程投稿。

/creator/{tutorialId}/upload
  第一步：上传视频、Markdown、封面、VTT 字幕。

/creator/{tutorialId}/edit
  第二步：编辑 Markdown、绑定 Step 时间戳、填写省流信息。

/creator/{tutorialId}/preview
  第三步：复用播放页预览草稿并提交审核。
```

当前版本创作中心以视频教程为主：

```text
视频：必填
标题：必填
简介：必填
社区：必填
Markdown：必填，允许第一步不上传，但第二步必须补充
封面：可选
VTT 字幕：可选
```

当前版本不支持：

```text
1. 难度字段。
2. 标签字段。
3. 自动生成字幕。
4. SRT 字幕上传或转换。
5. 教程内图片素材库。
6. 附件资源库。
7. 后端 Step 表。
8. Step 级评论。
9. Step 级笔记。
10. Step 级学习状态。
```

Step 由前端 Markdown 渲染器解析：

```text
1. 二级标题 ## 作为 Step 边界。
2. Step 前方 --- --- 元信息块存放时间戳和省流信息。
3. 元信息块不渲染，只用于解析。
4. 后端不保存 Step 结构化表。
```

创作中心采用创作阶段预转码模型：

```text
1. 作者上传 raw video。
2. 作者在创作阶段触发转码。
3. video.status = READY 后，编辑页可播放视频并绑定时间戳。
4. preview-workspace 只允许 READY 视频预览。
5. submit-review 要求 primary video.status = READY。
6. 审核通过后直接发布，不重复触发已完成的 Media 转码。
```

------

## 2. 通用约定

### 2.1 响应格式

```ts
interface ApiResponse<T> {
  code: number
  message: string
  data: T | null
}
```

成功：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

### 2.2 分页格式

```ts
interface PageResponse<T> {
  items: T[]
  page: number
  size: number
  total: number
  hasNext: boolean
}
```

分页参数：

```text
page: 从 1 开始，默认 1。
size: 默认 20，最大 100。
```

### 2.3 认证规则

创作中心所有接口都需要登录：

```http
Authorization: Bearer <accessToken>
```

规则：

```text
1. 只能访问当前登录用户自己的草稿和投稿。
2. ADMIN 可以访问审核相关接口。
3. token 无效返回 401xx。
```

### 2.4 文件上传规则

文件不直接通过业务 API 上传。

统一流程：

```text
1. POST /api/resources/upload-sessions 创建上传会话。
2. PUT uploadUrl 上传到 /file/**。
3. POST /api/resources/upload-sessions/{uploadSessionId}/complete 完成上传。
```

前端不得自行拼接 `/file/**` 路径。

------

## 3. 错误码

创作中心使用当前五位码体系。

通用：

```text
40002 PARAM_INVALID
40003 REQUEST_BODY_INVALID
40101 ACCESS_TOKEN_MISSING
40102 ACCESS_TOKEN_INVALID
40103 ACCESS_TOKEN_EXPIRED
40300 FORBIDDEN
40400 NOT_FOUND
40500 METHOD_NOT_ALLOWED
40920 STATUS_INVALID
40936 NOT_READY
40937 PROCESSING
40938 UPLOAD_NOT_COMPLETED
50000 INTERNAL_SERVER_ERROR
```

规则：

```text
1. 草稿不存在、不可访问：40400。
2. 非作者访问草稿：40300。
3. 当前状态不允许编辑、提交、撤回、删除：40920。
4. 视频、source、字幕等资源未就绪：40936。
5. 视频正在转码或 Media pipeline 正在处理：40937。
6. 上传会话未完成或 raw video 尚未 complete：40938。
```

------

## 4. 枚举

### 4.1 TutorialStatus

```text
DRAFT
PUBLISHED
ARCHIVED
DELETED
```

### 4.2 TutorialReviewStatus

```text
DRAFT
PENDING_REVIEW
APPROVED
REJECTED
WITHDRAWN
```

### 4.3 VideoStatus

```text
CREATED
UPLOADED
PROCESSING
READY
FAILED
REPLACED
DELETED
```

### 4.4 VideoPlaybackType

```text
HLS
MP4
```

### 4.5 VideoTrackKind

```text
SUBTITLE
CAPTION
```

当前创作中心只使用：

```text
SUBTITLE
```

### 4.6 VideoTrackStatus

```text
CREATED
UPLOADED
PROCESSING
READY
FAILED
DELETED
```

当前版本字幕仅支持 VTT，因此 VTT 上传完成并校验通过后可以直接进入：

```text
READY
```

### 4.7 MediaPipelineStatus

```text
CREATED
QUEUED
RUNNING
SUCCEEDED
FAILED
CANCELED
```

### 4.8 ResourceType

当前创作中心使用：

```text
VIDEO
TUTORIAL_SOURCE
IMAGE
SUBTITLE
```

说明：

```text
IMAGE 当前只用于封面 cover。
SUBTITLE 当前只支持 VTT。
```

### 4.9 UploadPurpose

当前创作中心使用：

```text
upload_source_video
upload_tutorial_source
upload_cover
upload_subtitle
```

当前不新增：

```text
upload_tutorial_image
upload_tutorial_attachment
```

------

## 5. DTO

### 5.1 AuthoringTutorialListItemDTO

```ts
interface AuthoringTutorialListItemDTO {
  id: number
  title: string
  summary: string | null
  coverUrl: string | null

  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED' | 'DELETED'
  reviewStatus: 'DRAFT' | 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'
  rejectedReason: string | null

  publishedAt: string | null
  createdAt: string
  updatedAt: string

  community: {
    id: number
    name: string
    slug: string
  }

  primaryVideo: {
    id: number
    status: 'CREATED' | 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED' | 'REPLACED' | 'DELETED'
    playbackType: 'HLS' | 'MP4'
    durationMs: number | null
  } | null

  hasSource: boolean
  hasSubtitle: boolean
}
```

### 5.2 AuthoringTutorialDetailDTO

```ts
interface AuthoringTutorialDetailDTO {
  id: number
  title: string
  summary: string | null
  coverUrl: string | null
  sourceUrl: string | null
  publicSourceUrl: string | null

  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED' | 'DELETED'
  reviewStatus: 'DRAFT' | 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'
  rejectedReason: string | null

  publishedAt: string | null
  createdAt: string
  updatedAt: string

  community: {
    id: number
    name: string
    slug: string
  }

  primaryVideo: AuthoringVideoDTO
  tracks: AuthoringVideoTrackDTO[]
}
```

### 5.3 AuthoringVideoDTO

```ts
interface AuthoringVideoDTO {
  id: number
  title: string | null
  sourceUrl: string | null
  playbackUrl: string | null
  posterUrl: string | null

  playbackType: 'HLS' | 'MP4'
  durationMs: number | null
  width: number | null
  height: number | null

  status: 'CREATED' | 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED' | 'REPLACED' | 'DELETED'

  mediaSubmittedAt: string | null
  mediaCompletedAt: string | null
}
```

### 5.4 AuthoringVideoTrackDTO

```ts
interface AuthoringVideoTrackDTO {
  id: number
  videoId: number
  language: string
  label: string | null
  kind: 'SUBTITLE' | 'CAPTION'
  isDefault: boolean

  rawUrl: string | null
  vttUrl: string | null
  status: 'CREATED' | 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED' | 'DELETED'
}
```

### 5.5 SourceValidationDTO

```ts
interface SourceValidationDTO {
  valid: boolean
  stepCount: number
  errors: SourceValidationIssueDTO[]
  hints: SourceValidationIssueDTO[]
}
interface SourceValidationIssueDTO {
  code: string
  message: string
  stepIndex?: number
  stepTitle?: string
}
```

说明：

```text
errors 阻止提交。
hints 不阻止提交。
未上传字幕属于 hint，不属于 error。
省流内容为空属于 hint，不属于 error。
封面未上传属于 hint，不属于 error。
```

### 5.6 TranscodeStatusDTO

```ts
interface TranscodeStatusDTO {
  tutorialId: number
  videoId: number
  videoStatus: 'CREATED' | 'UPLOADED' | 'PROCESSING' | 'READY' | 'FAILED' | 'REPLACED' | 'DELETED'
  playbackType: 'HLS' | 'MP4'
  playbackUrl: string | null
  posterUrl: string | null
  durationMs: number | null
  width: number | null
  height: number | null

  pipeline: {
    pipelineId: string | null
    status: 'CREATED' | 'QUEUED' | 'RUNNING' | 'SUCCEEDED' | 'FAILED' | 'CANCELED' | null
    errorMessage: string | null
    submittedAt: string | null
    completedAt: string | null
  } | null
}
```

### 5.7 AuthoringPreviewWorkspaceDTO

草稿预览页复用播放页结构，但数据来自作者自己的草稿。

```ts
interface AuthoringPreviewWorkspaceDTO {
  tutorial: {
    id: number
    title: string
    summary: string | null
    coverUrl: string | null
    status: string
    reviewStatus: string
    stats: {
      viewCount: 0
      likeCount: 0
      commentCount: 0
      saveCount: 0
    }
  }

  author: {
    id: number
    nickname: string
    avatarUrl: string | null
  }

  video: {
    id: number
    playbackType: 'HLS' | 'MP4'
    playbackUrl: string
    posterUrl: string | null
    durationMs: number
    status: 'READY'
    tracks: {
      kind: 'subtitles'
      label: string
      srclang: string
      url: string
      format: 'VTT'
      default: boolean
    }[]
  }

  source: {
    url: string
    contentType: 'text/markdown'
    updatedAt: string | null
  }

  viewerState: {
    liked: false
    saved: false
    lastPositionMs: 0
    progressPercent: 0
    currentStepIndex: 0
  }
}
```

------

# 6. API 总览

## 6.1 创作中心

```http
GET    /api/me/tutorials
GET    /api/me/tutorials/{tutorialId}
POST   /api/tutorials
PATCH  /api/tutorials/{tutorialId}
DELETE /api/tutorials/{tutorialId}
```

## 6.2 Source 编辑与校验

```http
GET  /api/me/tutorials/{tutorialId}/source
PUT  /api/me/tutorials/{tutorialId}/source
POST /api/me/tutorials/{tutorialId}/source/validate
```

## 6.3 视频处理与预览

```http
POST /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode
GET  /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode-status
POST /api/me/tutorials/{tutorialId}/videos/{videoId}/retry-transcode
GET  /api/me/tutorials/{tutorialId}/preview-workspace
```

## 6.4 审核流

```http
POST /api/tutorials/{tutorialId}/submit-review
POST /api/tutorials/{tutorialId}/withdraw-review
POST /api/tutorials/{tutorialId}/review/approve
POST /api/tutorials/{tutorialId}/review/reject
```

## 6.5 文件上传

```http
POST /api/resources/upload-sessions
PUT  <uploadUrl>
POST /api/resources/upload-sessions/{uploadSessionId}/complete
POST /api/resources/upload-sessions/{uploadSessionId}/cancel
GET  /api/resources/upload-sessions/{uploadSessionId}
```

------

# 7. 创作中心 API

## 7.1 获取我的投稿列表

```http
GET /api/me/tutorials?status=DRAFT&reviewStatus=DRAFT&keyword=vue&page=1&size=20&sort=UPDATED_DESC
Authorization: Bearer <accessToken>
```

参数：

```text
status: 可选，DRAFT / PUBLISHED / ARCHIVED / DELETED。
reviewStatus: 可选，DRAFT / PENDING_REVIEW / APPROVED / REJECTED / WITHDRAWN。
keyword: 可选，按标题或简介搜索。
page: 默认 1。
size: 默认 20，最大 100。
sort: CREATED_DESC / UPDATED_DESC / PUBLISHED_DESC，默认 UPDATED_DESC。
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "id": 101,
        "title": "Vue3 交互式播放器实战",
        "summary": "从播放器到 Step 同步的完整教程",
        "coverUrl": "/file/public/tutorials/101/cover.png",
        "status": "DRAFT",
        "reviewStatus": "DRAFT",
        "rejectedReason": null,
        "publishedAt": null,
        "createdAt": "2026-05-31T10:00:00+09:00",
        "updatedAt": "2026-05-31T10:30:00+09:00",
        "community": {
          "id": 1,
          "name": "前端开发",
          "slug": "frontend"
        },
        "primaryVideo": {
          "id": 501,
          "status": "READY",
          "playbackType": "HLS",
          "durationMs": 720000
        },
        "hasSource": true,
        "hasSubtitle": false
      }
    ],
    "page": 1,
    "size": 20,
    "total": 1,
    "hasNext": false
  }
}
```

状态展示映射：

```text
status = DRAFT, reviewStatus = DRAFT
-> 草稿

primaryVideo.status = PROCESSING
-> 视频处理中

reviewStatus = PENDING_REVIEW
-> 待审核

status = PUBLISHED, reviewStatus = APPROVED
-> 已发布

reviewStatus = REJECTED
-> 未通过

reviewStatus = WITHDRAWN
-> 已撤回

status = ARCHIVED
-> 已归档
```

说明：

```text
1. 列表接口返回轻量 AuthoringTutorialListItemDTO。
2. 不返回 Markdown 正文。
3. 不返回 Step 结构化数据。
4. Step 数量如需展示，前端可在进入详情后解析 source。
```

------

## 7.2 获取投稿编辑态详情

```http
GET /api/me/tutorials/{tutorialId}
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 101,
    "title": "Vue3 交互式播放器实战",
    "summary": "从播放器到 Step 同步的完整教程",
    "coverUrl": "/file/public/tutorials/101/cover.png",
    "sourceUrl": "/file/private/tutorials/101/source/tutorial.md",
    "publicSourceUrl": null,
    "status": "DRAFT",
    "reviewStatus": "DRAFT",
    "rejectedReason": null,
    "publishedAt": null,
    "createdAt": "2026-05-31T10:00:00+09:00",
    "updatedAt": "2026-05-31T10:30:00+09:00",
    "community": {
      "id": 1,
      "name": "前端开发",
      "slug": "frontend"
    },
    "primaryVideo": {
      "id": 501,
      "title": null,
      "sourceUrl": "/file/private/videos/501/raw/source.mp4",
      "playbackUrl": "/file/public/videos/501/hls/master.m3u8",
      "posterUrl": "/file/public/videos/501/poster/cover.jpg",
      "playbackType": "HLS",
      "durationMs": 720000,
      "width": 1920,
      "height": 1080,
      "status": "READY",
      "mediaSubmittedAt": "2026-05-31T12:10:00+09:00",
      "mediaCompletedAt": "2026-05-31T12:15:00+09:00"
    },
    "tracks": []
  }
}
```

规则：

```text
1. 仅作者本人或 ADMIN 可访问。
2. PENDING_REVIEW 后仍可查看，但不可编辑。
3. detail 返回完整 AuthoringTutorialDetailDTO。
```

------

## 7.3 创建教程草稿

```http
POST /api/tutorials
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "communityId": 1,
  "title": "Vue3 交互式播放器实战",
  "summary": "从播放器到 Step 同步的完整教程"
}
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 101,
    "title": "Vue3 交互式播放器实战",
    "summary": "从播放器到 Step 同步的完整教程",
    "status": "DRAFT",
    "reviewStatus": "DRAFT",
    "primaryVideo": {
      "id": 501,
      "status": "CREATED",
      "playbackType": "HLS"
    }
  }
}
```

规则：

```text
1. 创建 tutorial 草稿。
2. 同步创建 PRIMARY video。
3. 创建成功后前端使用 primaryVideo.id 上传 raw video。
4. 不接收 difficulty。
5. 不接收 tags。
```

错误：

```text
40002: title/summary/communityId 非法
40400: community 不存在
40920: community 不可用
```

------

## 7.4 修改教程基础信息

```http
PATCH /api/tutorials/{tutorialId}
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "title": "新的标题",
  "summary": "新的简介",
  "communityId": 2
}
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 101,
    "title": "新的标题",
    "summary": "新的简介",
    "community": {
      "id": 2,
      "name": "后端开发",
      "slug": "backend"
    },
    "status": "DRAFT",
    "reviewStatus": "DRAFT",
    "updatedAt": "2026-05-31T11:00:00+09:00"
  }
}
```

规则：

```text
1. 只允许 DRAFT / REJECTED / WITHDRAWN 状态编辑。
2. PENDING_REVIEW / APPROVED 后不可编辑。
3. 不支持 difficulty。
4. 不支持 tags。
```

错误：

```text
40002: 参数非法
40300: 非作者且非 ADMIN
40400: tutorial 或 community 不存在
40920: 当前状态不可编辑
```

------

## 7.5 删除草稿

```http
DELETE /api/tutorials/{tutorialId}
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": null
}
```

规则：

```text
1. 软删除。
2. 只允许 DRAFT / REJECTED / WITHDRAWN 状态删除。
3. PENDING_REVIEW / APPROVED / PUBLISHED 不允许删除。
```

错误：

```text
40300
40400
40920
```

------

# 8. Source 编辑与校验 API

## 8.1 获取 Markdown source

```http
GET /api/me/tutorials/{tutorialId}/source
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "content": "# 标题\n\n## 第一分段\n\n正文内容",
    "contentType": "text/markdown",
    "sha256": "optional-sha256",
    "updatedAt": "2026-05-31T11:00:00+09:00"
  }
}
```

规则：

```text
1. 仅作者本人或 ADMIN 可访问。
2. 后端从 tutorials.source_url 指向的文件读取 Markdown 文本。
3. source_url 为空时返回 content = ""。
4. 不解析 Step 表，因为数据库不保存 Step。
```

错误：

```text
40300
40400
40936: source 文件记录存在但对象不可读
```

------

## 8.2 保存 Markdown source

```http
PUT /api/me/tutorials/{tutorialId}/source
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "content": "# 标题\n\n---\n00:00:00.000 - 00:00:23.670\n>- 步骤省流<-\n---\n## 第一分段\n\n正文内容"
}
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "sourceUrl": "/file/private/tutorials/101/source/tutorial.md",
    "contentType": "text/markdown",
    "sha256": "optional-sha256",
    "updatedAt": "2026-05-31T11:10:00+09:00"
  }
}
```

规则：

```text
1. 只允许 DRAFT / REJECTED / WITHDRAWN 状态保存。
2. 后端将 content 写入教程 source 文件。
3. 后端 upsert TUTORIAL_SOURCE resource 元数据。
4. 后端更新 tutorials.source_url 与 source_updated_at。
5. 不新增数据库字段。
6. 不保存 Step 表。
7. content 不能为空。
```

错误：

```text
40002: content 为空或过大
40300: 无权限
40400: tutorial 不存在
40920: 当前状态不可编辑
50000: 写入文件失败
```

备注：

```text
该接口用于创作中心在线编辑和自动保存。
文件仍然最终落在 /file/** 对象存储中。
```

------

## 8.3 校验 Markdown source

```http
POST /api/me/tutorials/{tutorialId}/source/validate
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "content": "# 标题\n\n## 第一分段\n\n正文内容"
}
```

说明：

```text
1. content 可传入前端当前编辑器内容。
2. content 缺省时，后端校验当前已保存的 tutorials.source_url 内容。
3. 该接口只做校验，不保存 Markdown。
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "valid": true,
    "stepCount": 1,
    "errors": [],
    "hints": [
      {
        "code": "SUBTITLE_NOT_UPLOADED",
        "message": "未上传字幕，发布后不会显示字幕开关"
      },
      {
        "code": "STEP_BRIEF_EMPTY",
        "message": "Step 1 省流内容为空",
        "stepIndex": 0,
        "stepTitle": "第一分段"
      }
    ]
  }
}
```

校验规则：

```text
阻止提交：
1. Markdown 为空。
2. 无法解析出任何 ## Step。
3. 时间戳格式非法。
4. endTime <= startTime。
5. 时间戳超过视频 durationMs。
6. 视频未上传。
7. 视频未转码完成。
8. VTT 字幕如果上传但状态失败。

不阻止提交：
1. 未上传字幕。
2. 省流内容为空。
3. 封面未上传。
```

说明：

```text
1. 后端只做校验，不写 Step 表。
2. Step 信息来自 Markdown 临时解析结果。
3. 前端仍以自己的 Markdown 渲染器作为编辑体验主逻辑。
```

错误：

```text
40002: content 格式非法
40300
40400
40936: 视频或 source 依赖资源未就绪
40937: 视频仍在处理中
```

------

# 9. 文件上传 API

## 9.1 创建教程 source 上传会话

```http
POST /api/resources/upload-sessions
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "resourceType": "TUTORIAL_SOURCE",
  "ownerType": "TUTORIAL",
  "ownerId": 101,
  "purpose": "upload_tutorial_source",
  "fileName": "tutorial.md",
  "contentType": "text/markdown",
  "sizeBytes": 12345,
  "sha256": "64位sha256hex"
}
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "uploadSessionId": "us_abc",
    "resourceId": 9001,
    "status": "CREATED",
    "uploadUrl": "/file/private/tutorials/101/source/tutorial.md",
    "writeToken": "credential-write-token",
    "expiresAt": "2026-05-31T12:00:00+09:00"
  }
}
```

complete 后：

```text
tutorials.source_url = /file/private/tutorials/{tutorialId}/source/{fileName}
tutorials.source_updated_at = now()
```

------

## 9.2 创建封面上传会话

```http
POST /api/resources/upload-sessions
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "resourceType": "IMAGE",
  "ownerType": "TUTORIAL",
  "ownerId": 101,
  "purpose": "upload_cover",
  "fileName": "cover.png",
  "contentType": "image/png",
  "sizeBytes": 23456,
  "sha256": "64位sha256hex"
}
```

规则：

```text
1. cover 可选。
2. complete 后更新 tutorials.cover_url。
3. cover 缺失不阻止提交审核。
```

------

## 9.3 创建主视频上传会话

```http
POST /api/resources/upload-sessions
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "resourceType": "VIDEO",
  "ownerType": "VIDEO",
  "ownerId": 501,
  "purpose": "upload_source_video",
  "fileName": "source.mp4",
  "contentType": "video/mp4",
  "sizeBytes": 3456789,
  "sha256": "64位sha256hex"
}
```

规则：

```text
1. ownerId 使用 primaryVideo.id。
2. primaryVideo.id 由 POST /api/tutorials 创建草稿时返回。
3. 后端校验 video 属于当前作者的 tutorial。
4. complete 后 videos.source_url 写入 raw video 路径。
5. complete 后 videos.status = UPLOADED。
6. 如果该 video 之前已有 HLS 结果，重新上传 raw video 后应清空 playback_url / poster_url / duration_ms / width / height，并将 status 重置为 UPLOADED。
```

------

## 9.4 创建 VTT 字幕上传会话

```http
POST /api/resources/upload-sessions
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "resourceType": "SUBTITLE",
  "ownerType": "VIDEO",
  "ownerId": 501,
  "purpose": "upload_subtitle",
  "fileName": "zh-CN.vtt",
  "contentType": "text/vtt",
  "sizeBytes": 1234,
  "sha256": "64位sha256hex",
  "metadata": {
    "language": "zh-CN",
    "format": "vtt",
    "label": "中文"
  }
}
```

规则：

```text
1. 字幕可选。
2. 仅支持 VTT。
3. 不支持 SRT。
4. 未上传字幕不阻止提交。
5. 后端校验 contentType = text/vtt。
6. complete 后写入或更新 video_tracks。
7. 对于当前版本，raw_url 与 vtt_url 可以指向同一个 VTT 文件。
8. complete 成功后 video_tracks.status = READY。
9. 上传失败或解析失败时，必须删除或重新上传后才能提交。
```

------

## 9.5 上传文件到 OSS

```http
PUT <uploadUrl>
Authorization: Bearer <writeToken>
Content-Type: <contentType>
```

请求体：

```text
raw bytes
```

------

## 9.6 完成上传会话

```http
POST /api/resources/upload-sessions/{uploadSessionId}/complete
Authorization: Bearer <accessToken>
```

请求：

```json
{
  "sizeBytes": 12345,
  "sha256": "64位sha256hex"
}
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "resourceId": 9001,
    "status": "READY",
    "visibility": "PRIVATE",
    "sizeBytes": 12345,
    "sha256": "64位sha256hex",
    "updatedAt": "2026-05-31T12:00:00+09:00"
  }
}
```

规则：

```text
1. complete 时校验 tutorial 是否仍可编辑。
2. PENDING_REVIEW 后不允许 complete 旧上传会话污染内容。
3. complete source 后更新 tutorials.source_url。
4. complete cover 后更新 tutorials.cover_url。
5. complete raw video 后更新 videos.source_url，并将 videos.status = UPLOADED。
6. complete subtitle 后更新 video_tracks，并将 video_tracks.status = READY。
```

------

## 9.7 查询上传会话

```http
GET /api/resources/upload-sessions/{uploadSessionId}
Authorization: Bearer <accessToken>
```

------

## 9.8 取消上传会话

```http
POST /api/resources/upload-sessions/{uploadSessionId}/cancel
Authorization: Bearer <accessToken>
```

------

# 10. 视频处理 API

## 10.1 提交创作阶段转码

```http
POST /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "videoId": 501,
    "videoStatus": "PROCESSING",
    "playbackType": "HLS",
    "playbackUrl": null,
    "posterUrl": null,
    "durationMs": null,
    "width": null,
    "height": null,
    "pipeline": {
      "pipelineId": "mp_01HX...",
      "status": "QUEUED",
      "errorMessage": null,
      "submittedAt": "2026-05-31T12:10:00+09:00",
      "completedAt": null
    }
  }
}
```

规则：

```text
1. 只允许作者本人或 ADMIN 调用。
2. tutorial 必须处于 DRAFT / REJECTED / WITHDRAWN。
3. video 必须属于 tutorial。
4. video.status 必须是 UPLOADED 或 FAILED。
5. videos.source_url 必须存在。
6. 如果已有 active media pipeline，返回 40937。
7. 创建 media_pipelines 记录。
8. videos.status = PROCESSING。
9. videos.media_submitted_at = now()。
10. 不修改数据库结构，复用 videos 与 media_pipelines。
```

错误：

```text
40300
40400
40920: tutorial 状态不可编辑
40936: raw video 未上传
40937: 已有转码任务处理中
```

------

## 10.2 查询转码状态

```http
GET /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode-status
Authorization: Bearer <accessToken>
```

处理中响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "videoId": 501,
    "videoStatus": "PROCESSING",
    "playbackType": "HLS",
    "playbackUrl": null,
    "posterUrl": null,
    "durationMs": null,
    "width": null,
    "height": null,
    "pipeline": {
      "pipelineId": "mp_01HX...",
      "status": "RUNNING",
      "errorMessage": null,
      "submittedAt": "2026-05-31T12:10:00+09:00",
      "completedAt": null
    }
  }
}
```

转码完成响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "videoId": 501,
    "videoStatus": "READY",
    "playbackType": "HLS",
    "playbackUrl": "/file/public/videos/501/hls/master.m3u8",
    "posterUrl": "/file/public/videos/501/poster/cover.jpg",
    "durationMs": 720000,
    "width": 1920,
    "height": 1080,
    "pipeline": {
      "pipelineId": "mp_01HX...",
      "status": "SUCCEEDED",
      "errorMessage": null,
      "submittedAt": "2026-05-31T12:10:00+09:00",
      "completedAt": "2026-05-31T12:15:00+09:00"
    }
  }
}
```

转码失败响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "videoId": 501,
    "videoStatus": "FAILED",
    "playbackType": "HLS",
    "playbackUrl": null,
    "posterUrl": null,
    "durationMs": null,
    "width": null,
    "height": null,
    "pipeline": {
      "pipelineId": "mp_01HX...",
      "status": "FAILED",
      "errorMessage": "视频编码格式不支持",
      "submittedAt": "2026-05-31T12:10:00+09:00",
      "completedAt": "2026-05-31T12:12:00+09:00"
    }
  }
}
```

规则：

```text
1. 仅作者本人或 ADMIN 可查询。
2. 若不存在 pipeline，则返回当前 video 状态，pipeline = null。
3. video.status = READY 时必须返回 playbackUrl。
4. video.status = PROCESSING 时 playbackUrl 可以为 null。
```

------

## 10.3 重试转码

```http
POST /api/me/tutorials/{tutorialId}/videos/{videoId}/retry-transcode
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "videoId": 501,
    "videoStatus": "PROCESSING",
    "playbackType": "HLS",
    "playbackUrl": null,
    "posterUrl": null,
    "durationMs": null,
    "width": null,
    "height": null,
    "pipeline": {
      "pipelineId": "mp_01HY...",
      "status": "QUEUED",
      "errorMessage": null,
      "submittedAt": "2026-05-31T12:20:00+09:00",
      "completedAt": null
    }
  }
}
```

规则：

```text
1. 只允许作者本人或 ADMIN 调用。
2. tutorial 必须处于 DRAFT / REJECTED / WITHDRAWN。
3. video 必须属于 tutorial。
4. videos.source_url 必须存在。
5. 仅 video.status = FAILED 或最近一次 pipeline.status = FAILED 时允许。
6. 已有 active media pipeline 时返回 40937。
7. 重试会创建新的 media_pipelines 记录。
8. videos.status = PROCESSING。
9. videos.media_submitted_at = now()。
```

错误：

```text
40300
40400
40920: tutorial 状态不可编辑，或当前 video/pipeline 状态不允许 retry
40936: raw video 未上传
40937: 已有转码任务处理中
```

------

# 11. 草稿预览 API

## 11.1 获取草稿播放页预览数据

```http
GET /api/me/tutorials/{tutorialId}/preview-workspace
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorial": {
      "id": 101,
      "title": "Vue3 交互式播放器实战",
      "summary": "从播放器到 Step 同步的完整教程",
      "coverUrl": "/file/public/tutorials/101/cover.png",
      "status": "DRAFT",
      "reviewStatus": "DRAFT",
      "stats": {
        "viewCount": 0,
        "likeCount": 0,
        "commentCount": 0,
        "saveCount": 0
      }
    },
    "author": {
      "id": 1,
      "nickname": "Alice",
      "avatarUrl": "/file/public/avatars/1/avatar.png"
    },
    "video": {
      "id": 501,
      "playbackType": "HLS",
      "playbackUrl": "/file/public/videos/501/hls/master.m3u8",
      "posterUrl": "/file/public/videos/501/poster/cover.jpg",
      "durationMs": 720000,
      "status": "READY",
      "tracks": [
        {
          "kind": "subtitles",
          "label": "中文",
          "srclang": "zh-CN",
          "url": "/file/public/videos/501/subtitles/zh-CN.vtt",
          "format": "VTT",
          "default": true
        }
      ]
    },
    "source": {
      "url": "/file/private/tutorials/101/source/tutorial.md?expires=1760000000&sign=...",
      "contentType": "text/markdown",
      "updatedAt": "2026-05-31T12:00:00+09:00"
    },
    "viewerState": {
      "liked": false,
      "saved": false,
      "lastPositionMs": 0,
      "progressPercent": 0,
      "currentStepIndex": 0
    }
  }
}
```

规则：

```text
1. 仅作者本人或 ADMIN 可访问。
2. 返回结构尽量贴近正式 Workspace。
3. 允许前端复用播放页组件。
4. 评论、点赞、收藏、学习进度均为空状态。
5. 视频必须 READY 才返回 playbackUrl。
6. source 必须存在。
7. 未上传字幕时 tracks = []。
8. 未上传字幕不是错误。
```

错误：

```text
40300
40400
40936: source 或 video 未就绪
40937: video 仍在处理中
```

------

# 12. 审核 API

## 12.1 提交审核

```http
POST /api/tutorials/{tutorialId}/submit-review
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 101,
    "status": "DRAFT",
    "reviewStatus": "PENDING_REVIEW",
    "updatedAt": "2026-05-31T12:30:00+09:00"
  }
}
```

提交前检查：

```text
必须：
1. tutorial.status = DRAFT。
2. reviewStatus in DRAFT / REJECTED / WITHDRAWN。
3. title 非空。
4. summary 非空。
5. source_url 存在且 source resource READY。
6. primary_video_id 存在。
7. primary video.status = READY。
8. Markdown validate 无 error。
9. 如果存在字幕，字幕必须 READY。

不要求：
1. cover 必须上传。
2. subtitle 必须上传。
3. Step 省流必须填写。
```

规则：

```text
1. submit-review 后 reviewStatus = PENDING_REVIEW。
2. PENDING_REVIEW 后内容冻结。
3. PENDING_REVIEW 后不允许修改基础信息。
4. PENDING_REVIEW 后不允许保存 source。
5. PENDING_REVIEW 后不允许创建或 complete source / cover / video / subtitle upload session。
6. PENDING_REVIEW 后不允许触发 transcode / retry-transcode。
```

错误：

```text
40920: 状态不允许提交
40936: source/video/subtitle 未就绪
40937: video 仍在处理中
```

------

## 12.2 撤回审核

```http
POST /api/tutorials/{tutorialId}/withdraw-review
Authorization: Bearer <accessToken>
```

规则：

```text
1. 只允许 PENDING_REVIEW 撤回。
2. 撤回后 reviewStatus = WITHDRAWN。
3. 撤回后可继续编辑。
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 101,
    "status": "DRAFT",
    "reviewStatus": "WITHDRAWN",
    "updatedAt": "2026-05-31T12:40:00+09:00"
  }
}
```

------

## 12.3 管理员审核通过

```http
POST /api/tutorials/{tutorialId}/review/approve
Authorization: Bearer <accessToken>
```

规则：

```text
1. 仅 ADMIN 可调用。
2. 只能 PENDING_REVIEW -> APPROVED。
3. primary video.status 必须 READY。
4. 审核通过后直接发布。
5. 不重复触发已完成的 Media 转码。
6. 发布后 Home feed 可见。
7. Workspace 可播放和读取 source。
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 101,
    "status": "PUBLISHED",
    "reviewStatus": "APPROVED",
    "publishedAt": "2026-05-31T13:00:00+09:00"
  }
}
```

错误：

```text
40300
40400
40920: 当前审核状态不允许 approve
40936: video/source 未就绪
40937: video 仍在处理中
```

------

## 12.4 管理员审核拒绝

```http
POST /api/tutorials/{tutorialId}/review/reject
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "reason": "Step 5 时间戳错误，请修改后重新提交。"
}
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 101,
    "status": "DRAFT",
    "reviewStatus": "REJECTED",
    "rejectedReason": "Step 5 时间戳错误，请修改后重新提交。"
  }
}
```

规则：

```text
1. 仅 ADMIN 可调用。
2. 只能拒绝 PENDING_REVIEW。
3. 拒绝后作者可继续编辑并重新提交。
```

------

# 13. 前端三步流程

## 13.1 第一步：上传素材

```text
1. POST /api/tutorials 创建草稿。
2. 使用 primaryVideo.id 上传 raw video。
3. 可选上传 Markdown source。
4. 可选上传 cover。
5. 可选上传 VTT subtitle。
6. 进入第二步。
```

规则：

```text
1. 视频必须上传。
2. Markdown 可以第一步不上传，但第二步必须填写。
3. 字幕未上传只是普通提示。
4. 封面未上传不阻止流程。
5. raw video 上传完成后 video.status = UPLOADED。
```

------

## 13.2 第二步：编辑教程

```text
1. GET /api/me/tutorials/{tutorialId}/source 获取 Markdown。
2. 前端按 ## 拆分 Step。
3. 前端复用播放页 Markdown 渲染器做 Step 预览。
4. POST /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode 触发转码。
5. 轮询 transcode-status。
6. video READY 后播放器可播放。
7. 用户点击“使用当前时间作为开始/结束时间”。
8. 前端将时间戳和省流内容写回 --- --- 元信息块。
9. PUT /api/me/tutorials/{tutorialId}/source 保存 Markdown。
10. POST /api/me/tutorials/{tutorialId}/source/validate 校验。
```

页面状态：

```text
video.status = UPLOADED:
  显示“开始处理视频”或自动触发转码。

video.status = PROCESSING:
  显示转码中，播放器不可用，Markdown 可继续编辑。

video.status = READY:
  显示播放器，可捕获当前时间戳。

video.status = FAILED:
  显示失败原因，允许 retry-transcode 或重新上传视频。
```

------

## 13.3 第三步：预览提交

```text
1. 确认 video.status = READY。
2. 确认 source validate 无 error。
3. GET /api/me/tutorials/{tutorialId}/preview-workspace。
4. 复用播放页组件预览。
5. 评论区空状态。
6. 点赞 / 收藏 / 浏览数为 0。
7. 如果有 VTT，显示字幕轨。
8. 如果无 VTT，不显示字幕开关。
9. 提交前再次 validate。
10. POST /api/tutorials/{tutorialId}/submit-review。
```

------

# 14. 当前版本不实现

```http
GET    /api/me/tutorials/{tutorialId}/steps
POST   /api/me/tutorials/{tutorialId}/steps
PATCH  /api/me/tutorials/{tutorialId}/steps/{stepId}
DELETE /api/me/tutorials/{tutorialId}/steps/{stepId}

GET    /api/me/tutorials/{tutorialId}/assets
POST   /api/me/tutorials/{tutorialId}/assets
DELETE /api/me/tutorials/{tutorialId}/assets/{resourceId}

GET    /api/tags
PATCH  /api/tutorials/{tutorialId}/tags

POST   /api/tutorials/{tutorialId}/subtitles/generate
POST   /api/tutorials/{tutorialId}/subtitles/convert-srt
```

不实现原因：

```text
1. 不新增 Step 表。
2. 不修改数据库。
3. 当前资源上传约束不开放教程内图片/附件 purpose。
4. 当前版本不做标签。
5. 当前版本不做自动字幕生成。
6. 当前版本字幕只支持 VTT。
```

------

# 15. 接口清单汇总

## 已有接口

```http
POST   /api/tutorials
PATCH  /api/tutorials/{tutorialId}
GET    /api/me/tutorials
GET    /api/me/tutorials/{tutorialId}
DELETE /api/tutorials/{tutorialId}

POST   /api/tutorials/{tutorialId}/submit-review
POST   /api/tutorials/{tutorialId}/withdraw-review
POST   /api/tutorials/{tutorialId}/review/approve
POST   /api/tutorials/{tutorialId}/review/reject

POST   /api/resources/upload-sessions
PUT    <uploadUrl>
POST   /api/resources/upload-sessions/{uploadSessionId}/complete
POST   /api/resources/upload-sessions/{uploadSessionId}/cancel
GET    /api/resources/upload-sessions/{uploadSessionId}
```

## 需对齐的已有接口

```http
GET    /api/me/tutorials
GET    /api/me/tutorials/{tutorialId}
```

对齐内容：

```text
1. list 返回 AuthoringTutorialListItemDTO。
2. detail 返回 AuthoringTutorialDetailDTO。
3. 补 community 对象。
4. 补 coverUrl / sourceUrl / publicSourceUrl / publishedAt。
5. primaryVideo 补 playbackType / durationMs / width / height / mediaSubmittedAt / mediaCompletedAt。
6. tracks 补完整 AuthoringVideoTrackDTO。
7. sort 支持 PUBLISHED_DESC。
```

## 新增接口

```http
GET  /api/me/tutorials/{tutorialId}/source
PUT  /api/me/tutorials/{tutorialId}/source
POST /api/me/tutorials/{tutorialId}/source/validate

POST /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode
GET  /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode-status
POST /api/me/tutorials/{tutorialId}/videos/{videoId}/retry-transcode

GET  /api/me/tutorials/{tutorialId}/preview-workspace
```

## 状态机调整

```text
旧链路：
upload raw video
-> submit-review
-> approve
-> approve 后触发 Media
-> video READY
-> publish

创作中心新链路：
upload raw video
-> transcode
-> video READY
-> preview-workspace
-> submit-review
-> approve
-> publish
```

说明：

```text
1. Media READY 不等于发布。
2. 只有 reviewStatus = APPROVED 且 status = PUBLISHED 后，教程才进入公开 Home / Workspace。
3. 创作阶段 READY 仅表示草稿视频可预览、可绑定时间戳、可提交审核。
```