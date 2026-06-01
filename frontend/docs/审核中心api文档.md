# 审核中心 API 文档

## 1. 模块定位

审核中心用于支持：

```text
/admin/reviews
管理员审核中心列表页。

/admin/reviews/{tutorialId}
管理员审核详情页。
```

审核中心只面向管理员：

```text
role = ADMIN
```

审核对象是：

```text
Tutorial
```

不是：

```text
Video
Step
Post
```

当前审核中心采用播放页式审核工作台：

```text
左侧：视频播放器、当前 Step、创作者、社区、时长、提交时间、简介。
右侧：结构检查结果、分页 Markdown Step 渲染、Step 临时审核标记。
```

说明：

```text
1. 创作中心负责上传、转码、Markdown 编辑、source validate、preview-workspace、submit-review。
2. 审核中心只接收已经提交审核且视频已 READY 的教程。
3. 审核中心不处理转码中、转码失败、重试转码等状态。
4. 审核中心不保存 Step 级审核结果。
```

------

## 2. 当前版本功能范围

### 2.1 支持

```text
1. 获取审核概览统计。
2. 获取审核列表。
3. 获取审核详情聚合数据。
4. 获取结构检查结果。
5. 获取教程级审核记录。
6. 管理员审核通过。
7. 管理员审核驳回。
8. 前端临时标记 Step 审核状态。
9. 驳回时自动汇总结构检查问题和 Step 标记问题到 reason。
```

------

### 2.2 不支持

```text
1. Step 级审核状态后端持久化。
2. Step 级审核备注后端持久化。
3. Step 级审核历史记录。
4. 多管理员协同审核进度。
5. 审核任务分配。
6. 审核锁定。
7. 管理员在审核页编辑 Markdown。
8. 管理员在审核页修改 Step 时间戳。
9. 管理员在审核页上传、修改或重新解析字幕。
10. 管理员在审核页触发转码或重试转码。
11. 审核列表展示转码中、处理中、失败等视频状态。
```

说明：

```text
Step 级审核只作为前端临时体验。
刷新页面后，Step 临时审核状态可以丢失。
最终驳回时，前端将 Step 问题汇总为教程级 reason。
后端只保存 tutorials.rejected_reason 和 tutorial_review_records.reason。
```

------

## 3. 通用约定

### 3.1 Base URL

```http
/api
```

------

### 3.2 认证方式

审核中心所有接口都需要登录：

```http
Authorization: Bearer <accessToken>
```

权限规则：

```text
1. 仅 ADMIN 可访问 /api/admin/**。
2. 非 ADMIN 返回 40300。
3. token 无效返回 401xx。
```

------

### 3.3 统一响应格式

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

失败：

```json
{
  "code": 40300,
  "message": "无权限访问",
  "data": null
}
```

------

### 3.4 分页响应格式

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
page：从 1 开始，默认 1。
size：默认 20，最大 100。
```

------

### 3.5 文件 URL 约定

后端返回的文件 URL 使用 `/file/**` 路径。

前端不得自行拼接：

```text
video.playbackUrl
video.posterUrl
source.url
tracks[].url
```

如果 `source.url` 指向 private source，必须由后端返回可直接 fetch 的 signed URL。

审核页视频播放只使用：

```text
video.playbackUrl
```

审核中心不依赖 raw video URL 播放。

------

## 4. 错误码约定

审核中心使用当前项目五位码体系。

```text
0      SUCCESS

40002  PARAM_INVALID
40003  REQUEST_BODY_INVALID

40101  ACCESS_TOKEN_MISSING
40102  ACCESS_TOKEN_INVALID
40103  ACCESS_TOKEN_EXPIRED

40300  FORBIDDEN

40400  NOT_FOUND

40920  STATUS_INVALID
40936  NOT_READY
40937  PROCESSING

50000  INTERNAL_SERVER_ERROR
```

说明：

```text
1. 非 ADMIN 访问审核中心：40300。
2. 教程不存在、不可访问或不在审核范围：40400。
3. 当前状态不允许审核：40920。
4. 视频、source、播放资源异常：40936。
5. 理论上审核中心不应遇到 PROCESSING；如果异常出现，可返回 40937。
```

------

## 5. 枚举定义

### 5.1 TutorialStatus

```text
DRAFT
PUBLISHED
ARCHIVED
DELETED
```

------

### 5.2 TutorialReviewStatus

```text
DRAFT
PENDING_REVIEW
APPROVED
REJECTED
WITHDRAWN
```

审核中心只展示：

```text
PENDING_REVIEW
APPROVED
REJECTED
```

前端文案映射：

```text
PENDING_REVIEW -> 未审核
APPROVED       -> 已通过
REJECTED       -> 未通过
```

------

### 5.3 VideoPlaybackType

```text
HLS
MP4
```

------

### 5.4 VideoTrackKind

```text
SUBTITLE
CAPTION
```

当前审核中心只使用：

```text
SUBTITLE
```

------

### 5.5 StructureIssueLevel

```text
ERROR
WARNING
INFO
```

说明：

```text
ERROR：阻止通过。
WARNING：允许管理员二次确认后通过。
INFO：普通提示。
```

------

## 6. DTO 定义

### 6.1 AdminReviewOverviewDTO

```ts
interface AdminReviewOverviewDTO {
  pendingCount: number
  approvedCount: number
  rejectedCount: number
}
```

------

### 6.2 AdminReviewListItemDTO

```ts
interface AdminReviewListItemDTO {
  id: number
  title: string
  summary: string | null
  coverUrl: string | null

  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED' | 'DELETED'
  reviewStatus: 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED'

  submittedAt: string | null
  reviewedAt: string | null
  rejectedReason: string | null
  publishedAt: string | null
  updatedAt: string

  creator: {
    id: number
    username: string
    nickname: string
    avatarUrl: string | null
  }

  community: {
    id: number
    name: string
    slug: string
  }

  primaryVideo: {
    id: number
    playbackType: 'HLS' | 'MP4'
    durationMs: number
  }

  hasSource: boolean
  hasSubtitle: boolean
}
```

说明：

```text
1. 审核列表不展示视频处理状态。
2. 能进入审核列表的 PENDING_REVIEW 教程默认已完成创作阶段转码。
3. 如果数据异常导致视频未 READY，后端不应把该教程作为正常审核项返回，或在详情接口返回 40936。
```

------

### 6.3 AdminReviewDetailDTO

```ts
interface AdminReviewDetailDTO {
  tutorial: {
    id: number
    title: string
    summary: string | null
    coverUrl: string | null
    status: 'DRAFT' | 'PUBLISHED'
    reviewStatus: 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED'
    submittedAt: string | null
    reviewedAt: string | null
    rejectedReason: string | null
    publishedAt: string | null
    createdAt: string
    updatedAt: string
  }

  creator: {
    id: number
    username: string
    nickname: string
    avatarUrl: string | null
  }

  community: {
    id: number
    name: string
    slug: string
  }

  video: AdminReviewVideoDTO

  source: {
    url: string
    contentType: 'text/markdown'
    updatedAt: string | null
  }

  structureCheck: AdminStructureCheckDTO
  reviewRecords: AdminReviewRecordDTO[]
}
```

------

### 6.4 AdminReviewVideoDTO

```ts
interface AdminReviewVideoDTO {
  id: number
  playbackType: 'HLS' | 'MP4'
  playbackUrl: string
  posterUrl: string | null
  durationMs: number
  width: number | null
  height: number | null
  tracks: AdminVideoTrackDTO[]
}
```

说明：

```text
1. 审核页默认视频已经 READY。
2. DTO 不展示 video.status。
3. playbackUrl 必须存在。
4. durationMs 必须存在。
5. 如果视频未 READY、playbackUrl 缺失或 durationMs 缺失，详情接口直接返回错误，不返回正常 DTO。
```

------

### 6.5 AdminVideoTrackDTO

```ts
interface AdminVideoTrackDTO {
  id: number
  kind: 'subtitles'
  label: string
  srclang: string
  url: string
  format: 'VTT'
  default: boolean
}
```

说明：

```text
1. 未上传字幕时 tracks = []。
2. 未上传字幕不是错误。
3. 如果字幕已上传但不可用，submit-review 阶段应已阻止。
4. 审核详情中出现的 tracks 默认可用。
```

------

### 6.6 AdminStructureCheckDTO

```ts
interface AdminStructureCheckDTO {
  markdown: {
    status: 'SUCCESS' | 'FAILED'
    message: string | null
  }

  steps: {
    total: number
    withTimestamp: number
    withoutTimestamp: number
    invalidTimestamp: number
    overlapped: number
    outOfRange: number
    gaps: number
  }

  subtitle: {
    status: 'NOT_UPLOADED' | 'READY'
    level: 'INFO' | 'SUCCESS'
    message: string
  }

  issues: AdminStructureIssueDTO[]
  parsedSteps: AdminParsedStepDTO[]
}
```

说明：

```text
1. structureCheck 复用创作中心 source validate 的核心规则。
2. structureCheck 即时计算，不落库。
3. 未上传字幕为 INFO。
4. 如果字幕上传失败，应在 submit-review 阶段阻止，不应进入审核中心。
```

------

### 6.7 AdminStructureIssueDTO

```ts
interface AdminStructureIssueDTO {
  level: 'ERROR' | 'WARNING' | 'INFO'
  code: string
  message: string
  stepIndex?: number
  stepTitle?: string
}
```

推荐 code：

```text
MARKDOWN_PARSE_FAILED
STEP_EMPTY
STEP_TIMESTAMP_MISSING
STEP_TIMESTAMP_INVALID
STEP_TIMESTAMP_OUT_OF_RANGE
STEP_TIMESTAMP_OVERLAP
STEP_TIMESTAMP_GAP
SUBTITLE_NOT_UPLOADED
SOURCE_NOT_FOUND
PLAYBACK_MISSING
```

说明：

```text
PLAYBACK_MISSING 正常不应出现。
如果后端发现 playbackUrl 缺失，更推荐详情接口直接返回 40936。
```

------

### 6.8 AdminParsedStepDTO

```ts
interface AdminParsedStepDTO {
  index: number
  title: string
  brief: string | null

  timestamp: {
    raw: string | null
    startMs: number | null
    endMs: number | null
    status: 'PARSED' | 'MISSING' | 'INVALID' | 'OUT_OF_RANGE'
  }

  contentStats: {
    codeBlockCount: number
    imageCount: number
    linkCount: number
    warningBlockCount: number
  }

  issues: AdminStructureIssueDTO[]
}
```

说明：

```text
parsedSteps 是临时解析结果，不保存到数据库。
```

------

### 6.9 AdminReviewRecordDTO

```ts
interface AdminReviewRecordDTO {
  id: number
  action: 'SUBMIT' | 'APPROVE' | 'REJECT' | 'WITHDRAW'
  reason: string | null
  actor: {
    id: number
    username: string
    nickname: string
    avatarUrl: string | null
  }
  createdAt: string
}
```

------

### 6.10 前端临时 Step 审核状态

该结构只在前端使用，不提交保存接口。

```ts
type StepAuditStatus = 'UNREVIEWED' | 'APPROVED' | 'ISSUE'

interface StepAuditDraft {
  stepIndex: number
  stepTitle: string
  status: StepAuditStatus
  issueType?: StepIssueType
  note?: string
}

type StepIssueType =
  | 'TIMESTAMP_MISSING'
  | 'TIMESTAMP_INVALID'
  | 'CONTENT_VIDEO_MISMATCH'
  | 'CONTENT_INCOMPLETE'
  | 'RESOURCE_INVALID'
  | 'SUBTITLE_RELATED'
  | 'OTHER'
```

说明：

```text
1. StepAuditDraft 不落库。
2. 驳回时前端将 ISSUE 状态的 Step 汇总进 reason。
3. 后端只保存最终 reason 字符串。
```

------

## 7. API 总览

### 7.1 审核中心读侧接口

```http
GET /api/admin/reviews/overview
GET /api/admin/reviews
GET /api/admin/reviews/{tutorialId}
GET /api/admin/reviews/{tutorialId}/structure-check
GET /api/admin/reviews/{tutorialId}/records
```

------

### 7.2 复用已有审核动作接口

```http
POST /api/tutorials/{tutorialId}/review/approve
POST /api/tutorials/{tutorialId}/review/reject
```

说明：

```text
1. 不新增 /api/admin/reviews/{tutorialId}/approve。
2. 不新增 /api/admin/reviews/{tutorialId}/reject。
3. 审核动作继续归属于 tutorial。
```

------

## 8. 审核中心 API

### 8.1 获取审核概览

```http
GET /api/admin/reviews/overview
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "pendingCount": 12,
    "approvedCount": 36,
    "rejectedCount": 5
  }
}
```

统计规则：

```text
pendingCount:
  review_status = PENDING_REVIEW
  deleted_at IS NULL

approvedCount:
  review_status = APPROVED
  deleted_at IS NULL

rejectedCount:
  review_status = REJECTED
  deleted_at IS NULL
```

------

### 8.2 获取审核列表

```http
GET /api/admin/reviews?reviewStatus=PENDING_REVIEW&keyword=vue&page=1&size=20&sort=SUBMITTED_DESC
Authorization: Bearer <accessToken>
```

Query 参数：

```text
reviewStatus：
ALL / PENDING_REVIEW / APPROVED / REJECTED，默认 ALL。

keyword：
可选，按教程标题、简介、创作者 username、创作者 nickname 搜索。

page：
默认 1。

size：
默认 20，最大 100。

sort：
SUBMITTED_DESC / SUBMITTED_ASC / REVIEWED_DESC / UPDATED_DESC。
默认 SUBMITTED_DESC。
```

查询范围：

```text
1. tutorials.deleted_at IS NULL。
2. review_status in PENDING_REVIEW / APPROVED / REJECTED。
3. 不返回 DRAFT。
4. 不返回 WITHDRAWN。
5. 不返回 ARCHIVED / DELETED。
6. 不返回视频未就绪的异常数据。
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
        "reviewStatus": "PENDING_REVIEW",
        "submittedAt": "2026-05-31T12:30:00+09:00",
        "reviewedAt": null,
        "rejectedReason": null,
        "publishedAt": null,
        "updatedAt": "2026-05-31T12:30:00+09:00",
        "creator": {
          "id": 2,
          "username": "alice",
          "nickname": "Alice",
          "avatarUrl": "/file/public/avatars/2/avatar.png"
        },
        "community": {
          "id": 1,
          "name": "前端开发",
          "slug": "frontend"
        },
        "primaryVideo": {
          "id": 501,
          "playbackType": "HLS",
          "durationMs": 720000
        },
        "hasSource": true,
        "hasSubtitle": true
      }
    ],
    "page": 1,
    "size": 20,
    "total": 1,
    "hasNext": false
  }
}
```

前端展示：

```text
PENDING_REVIEW -> 未审核
APPROVED       -> 已通过
REJECTED       -> 未通过
```

------

### 8.3 获取审核详情

```http
GET /api/admin/reviews/{tutorialId}
Authorization: Bearer <accessToken>
```

规则：

```text
1. 仅 ADMIN 可访问。
2. reviewStatus 必须是 PENDING_REVIEW / APPROVED / REJECTED。
3. 视频必须已 READY。
4. playbackUrl 必须存在。
5. durationMs 必须存在。
6. source 必须存在。
7. source.url 必须是前端可 fetch 的 URL。
8. 不返回 Markdown 正文。
9. 前端使用 source.url fetch Markdown。
10. 前端使用 video.playbackUrl 初始化播放器。
```

正常响应：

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
      "reviewStatus": "PENDING_REVIEW",
      "submittedAt": "2026-05-31T12:30:00+09:00",
      "reviewedAt": null,
      "rejectedReason": null,
      "publishedAt": null,
      "createdAt": "2026-05-31T10:00:00+09:00",
      "updatedAt": "2026-05-31T12:30:00+09:00"
    },
    "creator": {
      "id": 2,
      "username": "alice",
      "nickname": "Alice",
      "avatarUrl": "/file/public/avatars/2/avatar.png"
    },
    "community": {
      "id": 1,
      "name": "前端开发",
      "slug": "frontend"
    },
    "video": {
      "id": 501,
      "playbackType": "HLS",
      "playbackUrl": "/file/public/videos/501/hls/master.m3u8",
      "posterUrl": "/file/public/videos/501/poster/cover.jpg",
      "durationMs": 720000,
      "width": 1920,
      "height": 1080,
      "tracks": [
        {
          "id": 7001,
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
    "structureCheck": {
      "markdown": {
        "status": "SUCCESS",
        "message": null
      },
      "steps": {
        "total": 8,
        "withTimestamp": 7,
        "withoutTimestamp": 1,
        "invalidTimestamp": 0,
        "overlapped": 0,
        "outOfRange": 0,
        "gaps": 1
      },
      "subtitle": {
        "status": "READY",
        "level": "SUCCESS",
        "message": "字幕可用"
      },
      "issues": [
        {
          "level": "WARNING",
          "code": "STEP_TIMESTAMP_MISSING",
          "message": "Step 3 未解析到时间戳",
          "stepIndex": 2,
          "stepTitle": "创建播放器组件"
        }
      ],
      "parsedSteps": []
    },
    "reviewRecords": []
  }
}
```

异常规则：

```text
1. 如果视频未 READY：返回 40936。
2. 如果 playbackUrl 缺失：返回 40936。
3. 如果 durationMs 缺失：返回 40936。
4. 如果 source 缺失：返回 40936。
5. 如果 video 正在处理：返回 40937。
```

示例：

```json
{
  "code": 40936,
  "message": "审核资源尚未就绪",
  "data": null
}
```

------

### 8.4 获取结构检查结果

```http
GET /api/admin/reviews/{tutorialId}/structure-check
Authorization: Bearer <accessToken>
```

说明：

```text
1. 可单独刷新结构检查。
2. 不保存任何数据。
3. 不修改审核状态。
4. 不写 Step 表。
5. 复用创作中心 source validate 的核心规则。
```

规则：

```text
1. 教程必须在审核中心可访问范围内。
2. 视频必须 READY。
3. playbackUrl 必须存在。
4. source 必须存在。
5. source.url 必须可读取。
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "markdown": {
      "status": "SUCCESS",
      "message": null
    },
    "steps": {
      "total": 8,
      "withTimestamp": 7,
      "withoutTimestamp": 1,
      "invalidTimestamp": 0,
      "overlapped": 0,
      "outOfRange": 0,
      "gaps": 1
    },
    "subtitle": {
      "status": "NOT_UPLOADED",
      "level": "INFO",
      "message": "未上传字幕，发布后不会显示字幕开关"
    },
    "issues": [
      {
        "level": "WARNING",
        "code": "STEP_TIMESTAMP_GAP",
        "message": "Step 2 与 Step 3 之间存在较长空档",
        "stepIndex": 2,
        "stepTitle": "创建播放器组件"
      }
    ],
    "parsedSteps": []
  }
}
```

检查规则：

```text
ERROR：
1. Markdown 为空。
2. 无法解析任何 ## Step。
3. 时间戳格式非法。
4. endTime <= startTime。
5. 时间戳超过 video.durationMs。
6. source 不存在或不可读。
7. playbackUrl 缺失。

WARNING：
1. Step 时间段重叠。
2. Step 之间存在明显断层。
3. Step 内容为空。

INFO：
1. 未上传字幕。
2. 封面未上传。
3. Step 省流内容为空。
```

说明：

```text
未上传字幕是 INFO。
字幕上传失败不应进入审核中心；如果异常出现，返回 40936 或 structureCheck ERROR，禁止通过。
```

------

### 8.5 获取审核记录

```http
GET /api/admin/reviews/{tutorialId}/records
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": [
    {
      "id": 9001,
      "action": "SUBMIT",
      "reason": null,
      "actor": {
        "id": 2,
        "username": "alice",
        "nickname": "Alice",
        "avatarUrl": "/file/public/avatars/2/avatar.png"
      },
      "createdAt": "2026-05-31T12:30:00+09:00"
    }
  ]
}
```

说明：

```text
1. 只返回教程级审核记录。
2. 不返回 Step 级审核记录。
```

------

## 9. 审核动作 API

审核动作复用创作中心已有审核流接口。

### 9.1 管理员审核通过

```http
POST /api/tutorials/{tutorialId}/review/approve
Authorization: Bearer <accessToken>
```

规则：

```text
1. 仅 ADMIN 可调用。
2. 只能 PENDING_REVIEW -> APPROVED。
3. 视频必须 READY。
4. playbackUrl 必须存在。
5. source 必须存在。
6. 审核通过后直接发布。
7. 不重复触发 Media 转码。
```

状态变化：

```text
tutorials.review_status = APPROVED
tutorials.status = PUBLISHED
tutorials.published_at = now()
tutorials.reviewed_by = 当前管理员 id
tutorials.reviewed_at = now()
```

同时插入审核记录：

```text
tutorial_review_records.action = APPROVE
tutorial_review_records.reason = null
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
40920
40936
```

------

### 9.2 管理员审核驳回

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

规则：

```text
1. 仅 ADMIN 可调用。
2. 只能拒绝 PENDING_REVIEW。
3. reason 必填，trim 后 1-2000 字符。
4. reason 由前端自动汇总后允许管理员修改。
5. 后端不解析 Step 问题结构，只保存 reason 文本。
```

状态变化：

```text
tutorials.status = DRAFT
tutorials.review_status = REJECTED
tutorials.reviewed_by = 当前管理员 id
tutorials.reviewed_at = now()
tutorials.rejected_reason = reason
```

同时插入审核记录：

```text
tutorial_review_records.action = REJECT
tutorial_review_records.reason = reason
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

错误：

```text
40002
40003
40300
40400
40920
```

------

## 10. 前端驳回原因自动汇总规则

前端维护 Step 临时审核状态：

```text
UNREVIEWED
APPROVED
ISSUE
```

点击“驳回”时，前端自动汇总：

```text
1. structureCheck 中 ERROR / WARNING 项。
2. 人工标记为 ISSUE 的 Step。
3. 每个 ISSUE Step 的 issueType。
4. 每个 ISSUE Step 的 note。
```

自动生成文本示例：

```text
结构检查问题：
- Step 3「创建播放器组件」：未解析到时间戳

人工审核标记问题：
- Step 5「实现 HLS 播放逻辑」
  问题类型：内容与视频不匹配
  备注：代码块与视频演示不一致

请修改后重新提交审核。
```

说明：

```text
1. 自动生成后填入驳回弹窗文本框。
2. 管理员可以继续编辑。
3. 最终只提交 reason 字符串。
4. 不新增 stepIssues 字段。
5. 不新增 reasonCode 字段。
```

------

## 11. 前端页面规则

### 11.1 审核列表页

```text
1. 入口来自左侧侧边栏。
2. 仅 ADMIN 可见。
3. 只展示：全部 / 未审核 / 已通过 / 未通过。
4. 不展示：转码中 / 处理中 / 草稿 / 已撤回 / 已归档。
5. 不展示视频状态。
```

------

### 11.2 审核详情页

```text
左侧：
1. 视频播放器。
2. 当前 Step 卡片。
3. 创作者、社区、时长、提交时间。
4. 简介。

右侧：
1. 结构检查结果。
2. 分页渲染 Markdown Step。
3. 每个 Step 可临时标记：未审核 / 已通过 / 有问题。
4. 可填写 Step 临时备注。
```

说明：

```text
1. 视频默认 READY。
2. 页面不展示 video.status。
3. 播放器使用 playbackUrl。
4. Step 临时状态只在前端页面内存中存在。
5. 刷新页面后可以丢失。
6. 不调用后端保存 Step 审核状态。
```

------

### 11.3 通过按钮规则

```text
1. structureCheck 存在 ERROR：禁止通过。
2. structureCheck 只有 WARNING：二次确认后允许通过。
3. 仍有 Step 未人工审核：二次确认后允许通过。
4. 通过后调用 POST /api/tutorials/{tutorialId}/review/approve。
```

------

### 11.4 驳回按钮规则

```text
1. 点击驳回时自动汇总问题。
2. 如果没有任何问题，显示空白驳回模板。
3. reason 必填。
4. 提交后刷新审核状态。
```

------

## 12. 当前不实现接口

```http
POST  /api/admin/reviews/{tutorialId}/approve
POST  /api/admin/reviews/{tutorialId}/reject

GET   /api/admin/reviews/{tutorialId}/steps
POST  /api/admin/reviews/{tutorialId}/steps/{stepIndex}/approve
POST  /api/admin/reviews/{tutorialId}/steps/{stepIndex}/reject
PATCH /api/admin/reviews/{tutorialId}/steps/{stepIndex}/note

PATCH /api/admin/reviews/{tutorialId}/source
POST  /api/admin/reviews/{tutorialId}/subtitle/upload
POST  /api/admin/reviews/{tutorialId}/subtitle/retry-parse
POST  /api/admin/reviews/{tutorialId}/transcode
POST  /api/admin/reviews/{tutorialId}/retry-transcode
POST  /api/admin/reviews/{tutorialId}/assign
POST  /api/admin/reviews/{tutorialId}/lock
```

不实现原因：

```text
1. 数据库没有 Step 表。
2. 数据库没有 Step 审核表。
3. 数据库没有 Step 备注表。
4. 审核页不承担编辑功能。
5. 字幕上传属于创作者资源上传流程。
6. 转码属于创作中心流程。
7. 当前没有审核任务分配表或审核锁字段。
8. approve / reject 已有教程级接口。
```

------

## 13. 接口清单汇总

### 13.1 待实现审核中心读侧接口

```http
GET /api/admin/reviews/overview
GET /api/admin/reviews
GET /api/admin/reviews/{tutorialId}
GET /api/admin/reviews/{tutorialId}/structure-check
GET /api/admin/reviews/{tutorialId}/records
```

------

### 13.2 复用已有审核动作接口

```http
POST /api/tutorials/{tutorialId}/review/approve
POST /api/tutorials/{tutorialId}/review/reject
```

------

### 13.3 依赖创作中心已有流程

```http
POST /api/tutorials/{tutorialId}/submit-review
POST /api/tutorials/{tutorialId}/withdraw-review

GET  /api/me/tutorials/{tutorialId}/source
PUT  /api/me/tutorials/{tutorialId}/source
POST /api/me/tutorials/{tutorialId}/source/validate

POST /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode
GET  /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode-status
POST /api/me/tutorials/{tutorialId}/videos/{videoId}/retry-transcode

GET  /api/me/tutorials/{tutorialId}/preview-workspace
```

说明：

```text
这些属于创作中心流程，不属于审核中心 API 主体。
审核中心只依赖它们的结果状态：教程已提交审核，视频已 READY，source validate 无 ERROR。
```

------

## 14. 推荐实施顺序

### Phase 1：审核中心最小闭环

```http
GET /api/admin/reviews/overview
GET /api/admin/reviews
GET /api/admin/reviews/{tutorialId}
```

目标：

```text
管理员可以进入审核中心，查看未审核 / 已通过 / 未通过列表，并进入详情页。
```

------

### Phase 2：结构检查独立刷新

```http
GET /api/admin/reviews/{tutorialId}/structure-check
```

目标：

```text
支持单独刷新 Markdown、时间戳、字幕检查结果。
```

------

### Phase 3：审核记录展示

```http
GET /api/admin/reviews/{tutorialId}/records
```

目标：

```text
展示教程级 SUBMIT / APPROVE / REJECT / WITHDRAW 记录。
```

------

## 15. 最终规则摘要

```text
1. 审核中心只审核已经 READY 的教程。
2. 审核中心不展示视频状态。
3. 视频未 READY、playbackUrl 缺失、durationMs 缺失，详情接口直接返回错误。
4. 审核中心不处理转码。
5. 审核中心不编辑 Markdown。
6. 审核中心不修改字幕。
7. 审核中心不保存 Step 级审核。
8. approve / reject 复用已有 tutorial 审核动作接口。
9. reject.reason 可由前端根据 Step 临时标记自动汇总。
10. 审核通过后直接发布，不重复触发 Media。
```