# Meow 后台治理 API 文档

## 0. 实施边界

本轮新增后端能力：

```text
1. 创作者撤回教程为草稿。
2. 管理员下架 / 恢复已发布教程。
3. 管理员封禁 / 解封用户。
4. 封禁用户创作与评论拦截。
5. 被封禁用户主页访问规则调整。
6. 审核中心支持查看管理员已下架教程。
```

强约束：

```text
1. 不修改数据库 schema。
2. 不物理删除视频、source、字幕、封面、资源文件。
3. 不新增 delist_reason 字段。
4. 不新增 ban_reason 字段。
5. 不新增 tutorial_review_records.action 枚举。
6. 不改变公开视频核心规则。
7. 封禁用户不会自动下架其已发布教程。
8. 所有错误继续使用统一 ApiResponse(code, message, data)。
```

------

# 1. 状态约定

## 1.1 TutorialStatus

```text
DRAFT
PUBLISHED
ARCHIVED
DELETED
```

## 1.2 TutorialReviewStatus

```text
DRAFT
PENDING_REVIEW
APPROVED
REJECTED
WITHDRAWN
```

## 1.3 UserStatus

```text
ACTIVE
DISABLED
LOCKED
BANNED
```

------

# 2. 核心状态规则

## 2.1 创作者撤回为草稿

创作者侧不再使用“已下架”分类。

创作者操作语义为：

```text
撤回为草稿
```

状态变化：

```text
tutorials.status = DRAFT
tutorials.review_status = DRAFT
tutorials.deleted_at = null
tutorials.published_at = null
tutorials.updated_at = now()
```

效果：

```text
1. 如果原本是审核中，管理员审核中心不再可见。
2. 如果原本已发布，普通用户不再可见。
3. 教程回到创作中心草稿状态。
4. 后续需要重新提交审核。
```

## 2.2 管理员下架教程

管理员下架是真正的软下架。

状态变化：

```text
tutorials.status = DELETED
tutorials.review_status = APPROVED
tutorials.deleted_at = now()
tutorials.updated_at = now()
```

含义：

```text
1. 管理员下架已发布教程。
2. 普通用户不可见。
3. 审核中心“已下架”分类可见。
4. 只有管理员可以恢复。
```

## 2.3 管理员恢复上架

状态变化：

```text
tutorials.status = PUBLISHED
tutorials.review_status = APPROVED
tutorials.deleted_at = null
tutorials.updated_at = now()
```

含义：

```text
恢复后教程重新公开。
```

------

# 3. 公开视频可见规则

普通用户可见的公开视频必须满足：

```sql
tutorials.status = 'PUBLISHED'
AND tutorials.review_status = 'APPROVED'
AND tutorials.deleted_at IS NULL
```

必须统一应用到：

```text
1. 首页 Feed。
2. 社区教程列表。
3. 搜索结果。
4. 他人主页教程列表。
5. 普通用户播放页 workspace。
6. 其他公开教程入口。
```

说明：

```text
1. 被管理员下架的教程，普通用户直接访问播放页返回 40400。
2. 被封禁用户已发布且未下架的教程仍然公开可见。
3. 教程是否公开只看教程自身状态，不因作者 BANNED 自动隐藏。
```

------

# 4. API 响应通用格式

## 4.1 成功

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

## 4.2 失败

```json
{
  "code": 40920,
  "message": "当前用户被封禁，暂时无法登录",
  "data": null
}
```

------

# 5. 错误码

```text
0      SUCCESS

40002  PARAM_INVALID
40003  REQUEST_BODY_INVALID
40060  SELF_OPERATION_NOT_ALLOWED

40101  ACCESS_TOKEN_MISSING
40102  ACCESS_TOKEN_INVALID
40103  ACCESS_TOKEN_EXPIRED

40300  FORBIDDEN
40302  USER_STATUS_INVALID

40400  NOT_FOUND

40920  STATUS_INVALID
40936  NOT_READY

50000  INTERNAL_SERVER_ERROR
```

使用规则：

```text
非 ADMIN 执行管理员操作：40300
非作者执行作者操作：40300
被封禁用户执行创作或评论操作：40302
教程不存在或对当前用户不可见：40400
用户不存在：40400
当前状态不允许撤回 / 下架 / 恢复 / 封禁 / 解封：40920
管理员封禁自己：40060
资源未就绪：40936
请求参数非法：40002
```

------

# 6. 创作者撤回为草稿 API

## 6.1 获取我的教程列表

复用现有接口：

```http
GET /api/me/tutorials?page=1&size=20&status=DRAFT
Authorization: Bearer <accessToken>
```

说明：

```text
1. 创作者侧不新增“已下架”分类。
2. 创作者主动操作后，教程直接回到草稿。
3. 管理员下架的教程可在“全部”中展示，也可以由前端标记为“管理员已下架”。
```

如果返回管理员下架教程，建议 DTO 保证包含：

```ts
interface AuthoringTutorialListItemDTO {
  id: number
  title: string
  summary?: string | null
  cover?: ResourceRefDto | null
  status: string
  reviewStatus: string
  deletedAt?: string | null
  canEdit?: boolean
  canRestore?: boolean
}
```

管理员下架教程展示规则：

```text
status = DELETED
reviewStatus = APPROVED
deletedAt != null

文案：管理员已下架
操作：不可编辑、不可恢复
```

------

## 6.2 创作者撤回教程为草稿

```http
POST /api/me/tutorials/{tutorialId}/withdraw-to-draft
Authorization: Bearer <accessToken>
```

权限：

```text
仅作者本人。
```

允许状态：

```text
DRAFT + DRAFT
DRAFT + REJECTED
DRAFT + WITHDRAWN
DRAFT + PENDING_REVIEW
PUBLISHED + APPROVED
```

不允许状态：

```text
DELETED
ARCHIVED
其他异常组合
```

状态变化：

```text
tutorials.status = DRAFT
tutorials.review_status = DRAFT
tutorials.deleted_at = null
tutorials.published_at = null
tutorials.updated_at = now()
```

效果：

```text
1. 如果原本是 PENDING_REVIEW，管理员审核中心不再可见。
2. 如果原本是 PUBLISHED + APPROVED，普通用户不再可见。
3. 教程回到草稿，需要重新提交审核。
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 101,
    "status": "DRAFT",
    "reviewStatus": "DRAFT",
    "deletedAt": null,
    "publishedAt": null
  }
}
```

错误：

```text
40300 非作者
40302 当前用户状态不可用
40400 教程不存在
40920 当前状态不允许撤回为草稿
```

说明：

```text
如果为了兼容旧前端，也可以临时保留：
POST /api/me/tutorials/{tutorialId}/delist

但该接口语义必须等同于 withdraw-to-draft，不再产生 DELETED + WITHDRAWN 状态。
```

------

# 7. 管理员下架与恢复教程 API

## 7.1 审核概览增加已下架数量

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
    "rejectedCount": 5,
    "delistedCount": 3
  }
}
```

`delistedCount` 统计规则：

```sql
status = 'DELETED'
AND review_status = 'APPROVED'
AND deleted_at IS NOT NULL
```

说明：

```text
只统计管理员下架的教程。
```

------

## 7.2 审核列表增加已下架分类

```http
GET /api/admin/reviews?view=DELISTED&page=1&size=20
Authorization: Bearer <accessToken>
```

`view` 可选值：

```text
ALL
PENDING_REVIEW
APPROVED
REJECTED
DELISTED
```

`DELISTED` 查询规则：

```sql
WHERE tutorials.status = 'DELETED'
  AND tutorials.review_status = 'APPROVED'
  AND tutorials.deleted_at IS NOT NULL
```

说明：

```text
1. 只展示管理员下架的教程。
2. 创作者撤回为草稿后不会进入该列表。
```

------

## 7.3 管理员下架已发布教程

```http
POST /api/admin/tutorials/{tutorialId}/delist
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "reason": "内容违规或不适合继续公开展示"
}
```

`reason` 规则：

```text
可选。
如果传入，trim 后长度必须在 1-2000。
如果不传或空白，按 null 处理。
不新增字段存储 reason。
可写入后端业务日志，但不保证 API 可查询。
```

权限：

```text
仅 ADMIN。
```

允许状态：

```text
status = PUBLISHED
reviewStatus = APPROVED
deletedAt IS NULL
```

状态变化：

```text
tutorials.status = DELETED
tutorials.review_status = APPROVED
tutorials.deleted_at = now()
tutorials.updated_at = now()
```

审核记录：

```text
不新增 tutorial_review_records.action 枚举。
默认不写 tutorial_review_records。
如需记录 reason，仅写入后端业务日志。
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 101,
    "status": "DELETED",
    "reviewStatus": "APPROVED",
    "deletedAt": "2026-06-09T18:30:00+09:00",
    "canRestore": true
  }
}
```

错误：

```text
40300 非 ADMIN
40400 教程不存在
40920 当前状态不允许下架
```

------

## 7.4 管理员恢复已下架教程

```http
POST /api/admin/tutorials/{tutorialId}/restore
Authorization: Bearer <accessToken>
```

权限：

```text
仅 ADMIN。
```

允许恢复：

```text
status = DELETED
reviewStatus = APPROVED
deletedAt IS NOT NULL
```

恢复前最小校验：

```text
1. primary video.status = READY。
2. playbackUrl 存在。
3. source 存在。
4. 所属 community 未删除。
```

说明：

```text
不要求 source / video 本身是 public URL。
恢复后由 workspace 继续按原规则返回可访问 URL。
```

恢复后状态：

```text
tutorials.status = PUBLISHED
tutorials.review_status = APPROVED
tutorials.deleted_at = null
tutorials.updated_at = now()
```

审核记录：

```text
不新增 tutorial_review_records.action 枚举。
默认不写 tutorial_review_records。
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
    "deletedAt": null,
    "canRestore": false
  }
}
```

错误：

```text
40300 非 ADMIN
40400 教程不存在
40920 当前状态不允许恢复
40936 资源尚未就绪
```

------

# 8. 用户封禁与解封 API

## 8.1 基础规则

```text
1. 仅 ADMIN 可以封禁 / 解封用户。
2. ADMIN 不能封禁自己。
3. 不允许封禁 ADMIN 用户。
4. 只允许封禁 ACTIVE 用户。
5. 只允许解封 BANNED 用户。
6. 封禁后 users.status = BANNED。
7. 解封后 users.status = ACTIVE。
8. 封禁用户不会自动下架其教程。
9. 被封禁用户已发布且未下架的教程仍然公开可见。
10. 被封禁用户可以访问自己的 /profile。
11. 非 ADMIN 不能访问被封禁用户主页。
```

------

## 8.2 管理员封禁用户

```http
POST /api/admin/users/{userId}/ban
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "reason": "发布违规内容"
}
```

`reason` 规则：

```text
可选。
trim 后长度 1-2000。
不传或空白按 null。
不新增 schema，因此 reason 不持久化展示。
```

权限：

```text
仅 ADMIN。
```

禁止：

```text
1. 管理员封禁自己。
2. 管理员封禁另一个 ADMIN。
3. 封禁非 ACTIVE 用户。
```

状态变化：

```text
users.status = BANNED
users.updated_at = now()
```

会话处理：

```text
封禁用户后，必须撤销该用户所有 active refresh sessions。
```

说明：

```text
即使撤销 refresh sessions，旧 access token 可能在过期前仍可用。
所以创作和评论操作仍必须实时查 DB 用户状态并拦截 BANNED。
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 12,
    "username": "demo_user",
    "nickname": "Demo",
    "status": "BANNED"
  }
}
```

错误：

```text
40300 非 ADMIN 或目标用户是 ADMIN
40060 不能封禁自己
40400 用户不存在
40920 当前用户状态不允许封禁
```

------

## 8.3 管理员解封用户

```http
POST /api/admin/users/{userId}/unban
Authorization: Bearer <accessToken>
```

权限：

```text
仅 ADMIN。
```

允许：

```text
status = BANNED
```

状态变化：

```text
users.status = ACTIVE
users.updated_at = now()
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 12,
    "username": "demo_user",
    "nickname": "Demo",
    "status": "ACTIVE"
  }
}
```

错误：

```text
40300 非 ADMIN
40400 用户不存在
40920 当前用户状态不允许解封
```

------

# 9. 被封禁用户操作拦截

## 9.1 拦截原则

被封禁用户：

```text
可以：
1. 浏览公开视频。
2. 点赞。
3. 收藏。
4. 关注 / 取消关注。
5. 访问自己的 /profile。

不可以：
1. 创建教程。
2. 修改教程。
3. 上传创作资源。
4. 提交审核。
5. 撤回审核。
6. 触发转码。
7. 发布评论。
8. 撤回教程为草稿。
```

返回：

```json
{
  "code": 40302,
  "message": "当前用户状态不可用",
  "data": null
}
```

------

## 9.2 必须拦截的操作

至少包括：

```text
POST   /api/tutorials
PATCH  /api/tutorials/{tutorialId}
POST   /api/me/tutorials/{tutorialId}/withdraw-to-draft
POST   /api/resources/upload-sessions
POST   /api/resources/upload-sessions/{uploadSessionId}/complete
POST   /api/tutorials/{tutorialId}/submit-review
POST   /api/tutorials/{tutorialId}/withdraw-review
POST   /api/me/tutorials/{tutorialId}/videos/{videoId}/transcode
POST   /api/me/tutorials/{tutorialId}/videos/{videoId}/retry-transcode
POST   /api/tutorials/{tutorialId}/comments
```

还应覆盖当前项目中等价的创作接口，例如：

```text
PUT/PATCH source
上传字幕
上传封面
上传 Markdown
保存草稿
```

------

## 9.3 不拦截的操作

```text
POST   /api/tutorials/{tutorialId}/like
DELETE /api/tutorials/{tutorialId}/like
POST   /api/tutorials/{tutorialId}/save
DELETE /api/tutorials/{tutorialId}/save
POST   /api/users/{userId}/follow
DELETE /api/users/{userId}/follow
POST   /api/communities/{idOrSlug}/follow
DELETE /api/communities/{idOrSlug}/follow
GET    /api/profile
```

说明：

```text
被封禁用户只是不能创作和评论，其余普通互动仍允许。
```

------

## 9.4 实现要求

不要只相信 JWT 中的用户状态。

原因：

```text
用户被封禁后，旧 access token 可能仍带 ACTIVE。
```

所以创作和评论入口必须从数据库重新读取当前用户状态。

建议提供统一方法：

```kotlin
requireCurrentActiveUser()
```

语义：

```text
1. 获取当前登录用户 id。
2. 查询 users 当前状态。
3. 如果 status != ACTIVE，抛 BusinessException(ApiErrorCodes.USER_STATUS_INVALID, "当前用户状态不可用")。
4. 返回当前用户信息。
```

使用范围：

```text
1. 创作中心写接口。
2. 资源上传写接口。
3. 评论创建接口。
4. 撤回为草稿接口。
```

------

# 10. 被封禁用户主页访问规则

## 10.1 获取他人公开主页

复用接口：

```http
GET /api/users/{userId}
Authorization: Bearer <accessToken> 可选
```

目标用户为 `BANNED` 时：

### 当前访问者是目标用户本人

```text
建议前端仍走 /api/profile。
如果访问 /api/users/{selfId}，可返回 40400 或重定向到 /profile。
推荐统一返回 40400，避免公开主页暴露。
```

### 当前访问者是 ADMIN

返回 200，并额外返回 `adminState`。

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "user": {
      "id": 12,
      "username": "demo_user",
      "nickname": "Demo",
      "avatarUrl": null,
      "level": 1,
      "createdAt": "2026-05-20T10:00:00Z"
    },
    "stats": {
      "publishedTutorialCount": 5,
      "followerCount": 20,
      "followingUserCount": 8,
      "followingCommunityCount": 4
    },
    "viewerState": {
      "authenticated": true,
      "self": false,
      "followed": false
    },
    "adminState": {
      "status": "BANNED",
      "canBan": false,
      "canUnban": true
    }
  }
}
```

### 当前访问者不是 ADMIN

返回：

```json
{
  "code": 40400,
  "message": "请求资源不存在",
  "data": null
}
```

------

## 10.2 获取他人已发布教程

复用接口：

```http
GET /api/users/{userId}/tutorials?page=1&size=20
Authorization: Bearer <accessToken> 可选
```

如果目标用户为 `BANNED`：

```text
ADMIN：允许访问。
非 ADMIN：返回 40400。
```

说明：

```text
1. 被封禁用户主页教程列表不可见。
2. 但该用户已发布且未下架的教程，仍可在首页、搜索、社区、播放页中公开展示。
```

普通公开教程查询规则仍为：

```sql
WHERE tutorials.status = 'PUBLISHED'
  AND tutorials.review_status = 'APPROVED'
  AND tutorials.deleted_at IS NULL
```

重点：

```text
不要因为 author.status = BANNED 过滤公开视频。
只在用户主页和用户主页教程列表上隐藏 BANNED 用户。
```

------

# 11. 搜索规则补充

用户搜索：

```text
只返回 users.status = ACTIVE 的用户。
BANNED 用户不出现在作者搜索结果中。
```

教程搜索：

```text
只看教程自身公开状态。
被封禁作者的未下架公开教程仍可作为 Tutorial 搜索结果出现。
```

教程搜索公开规则：

```sql
tutorials.status = 'PUBLISHED'
AND tutorials.review_status = 'APPROVED'
AND tutorials.deleted_at IS NULL
```

------

# 12. 前端对接注意事项

## 12.1 创作中心

创作者侧不新增“已下架”分类。

保留分类：

```text
全部
草稿
审核中
已发布
未通过
```

创作者操作文案：

```text
撤回为草稿
```

调用：

```http
POST /api/me/tutorials/{tutorialId}/withdraw-to-draft
```

确认文案：

```text
撤回后，该教程将回到草稿状态。
如果教程正在审核，管理员将不再看到该审核项。
如果教程已经发布，普通用户将无法继续访问。
后续需要重新提交审核。
```

------

## 12.2 审核中心

审核中心新增分类：

```text
已下架
```

调用：

```http
GET /api/admin/reviews?view=DELISTED
```

只展示：

```text
DELETED + APPROVED
```

管理员下架：

```http
POST /api/admin/tutorials/{tutorialId}/delist
```

管理员恢复：

```http
POST /api/admin/tutorials/{tutorialId}/restore
```

管理员恢复文案：

```text
恢复上架
```

说明：

```text
管理员恢复后教程直接重新公开。
不是恢复为草稿。
```

------

## 12.3 用户主页

管理员访问用户主页时，如果后端返回：

```ts
adminState: {
  status: 'BANNED',
  canBan: false,
  canUnban: true
}
```

前端显示：

```text
解除封禁
```

如果返回：

```ts
adminState: {
  status: 'ACTIVE',
  canBan: true,
  canUnban: false
}
```

前端显示：

```text
封禁用户
```

普通用户访问被封禁用户主页会收到 404，前端按普通不存在页面处理即可。

------

## 12.4 封禁用户提示

封禁确认文案：

```text
封禁后，该用户将不能继续投稿、上传、提交审核、转码或发布评论。
该用户已发布且未下架的教程不会自动隐藏。
如需隐藏具体教程，请在审核中心单独下架教程。
```

------

## 12.5 被封禁用户操作失败

如果前端收到：

```text
code = 40302
message = 当前用户状态不可用
```

统一提示：

```text
当前用户状态不可用，无法继续该操作。
```

------

# 13. 实现要点

```text
1. 创作者撤回为草稿不产生 DELETED 状态。
2. 创作者撤回审核中教程后，审核中心不再可见。
3. 创作者撤回已发布教程后，普通用户不再可见。
4. 管理员下架才使用 DELETED + APPROVED。
5. 审核中心“已下架”只展示 DELETED + APPROVED。
6. 管理员下架 / 恢复不新增 tutorial_review_records.action。
7. 被封禁用户不能创作和评论，但可以浏览、点赞、收藏、关注。
8. 被封禁用户本人可以访问 /profile。
9. 非 ADMIN 访问被封禁用户主页和主页教程列表返回 404。
10. 被封禁用户的未下架公开教程仍可在首页、搜索、社区、播放页展示。
11. 所有权限判断以后端为准，前端隐藏按钮只用于交互体验。
```
