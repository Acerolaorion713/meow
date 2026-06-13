# 个人中心与他人主页 API 文档

## 1. 模块定位

本模块分为两类页面：

```text
/profile
当前登录用户自己的个人中心，属于私有管理视图。

/users/{userId}
其他用户的公开主页，属于公开展示视图。
```

对应 API 分组：

```text
/api/profile/*
当前登录用户私有接口，必须登录。

/api/users/{userId}/*
公开用户主页接口，部分接口可匿名访问，登录后返回 viewerState。
```

------

## 2. 当前版本功能范围

### 2.1 当前版本支持

```text
1. 获取当前登录用户个人中心信息
2. 修改当前登录用户昵称
3. 上传 / 清空当前登录用户头像
4. 修改密码
5. 软注销账号
6. 获取我的学习 / 历史记录
7. 单个删除学习记录
8. 批量删除学习记录
9. 清空全部学习记录
10. 获取我的收藏教程
11. 取消收藏教程
12. 获取我点赞过的教程，用于 Header 浮窗
13. 获取我关注的用户，用于 Header 浮窗
14. 获取我关注的社区，用于 Header 浮窗
15. 获取我的投稿
16. 获取他人公开主页
17. 获取他人已发布教程
18. 关注 / 取消关注用户
```

------

### 2.2 当前版本不支持

```text
1. 后端持久化用户偏好设置
2. 我的笔记真实列表
3. 收藏夹分类
4. Step 级完成状态
5. Step 级卡住 / 跳过状态
6. 公开查看他人学习记录
7. 公开查看他人收藏列表
8. 公开查看他人点赞详情
9. 公开查看他人关注详情
10. 修改 username
11. 修改 email
```

说明：

```text
我的笔记页面可以保留，但当前版本无后端 API，只展示占位状态。

个人封面图通过 Resource 上传流程上传为公开 IMAGE 资源，再通过 PATCH /api/profile 绑定到 profileBackgroundUrl。
```

------

## 3. 通用约定

### 3.1 Base URL

```http
/api
```

------

### 3.2 认证方式

需要登录的接口统一使用：

```http
Authorization: Bearer <accessToken>
```

部分公开接口支持登录可选：

```text
未登录：返回公开数据。
已登录且 token 合法：返回公开数据 + viewerState。
已登录但 token 无效：返回 401xx 错误，不降级为匿名访问。
```

------

### 3.3 统一响应格式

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
  "code": 40002,
  "message": "参数非法",
  "data": null
}
```

------

### 3.4 分页响应格式

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [],
    "page": 1,
    "size": 20,
    "total": 100,
    "hasNext": true
  }
}
```

分页参数：

```text
page：页码，从 1 开始，默认 1
size：每页数量，默认 20，最大 50
```

------

### 3.5 时间格式

时间字段统一使用 ISO-8601：

```text
2026-05-29T10:30:00Z
```

或带时区：

```text
2026-05-29T18:30:00+08:00
```

------

### 3.6 文件 URL 约定

后端返回的文件 URL 使用 `/file/**` 路径。

头像上传路径由后端生成，当前格式为：

```text
/file/public/avatars/{userId}/avatar.{ext}
```

前端不得自行拼接头像 URL。

------

## 4. 错误码约定

Profile 模块使用当前项目五位码体系。

```text
0      SUCCESS

40001  PARAM_MISSING
40002  PARAM_INVALID
40003  REQUEST_BODY_INVALID
40060  SELF_OPERATION_NOT_ALLOWED

40100  UNAUTHORIZED
40101  ACCESS_TOKEN_MISSING
40102  ACCESS_TOKEN_INVALID
40103  ACCESS_TOKEN_EXPIRED
40104  ACCOUNT_OR_PASSWORD_ERROR

40300  FORBIDDEN

40400  NOT_FOUND

40901  USERNAME_ALREADY_EXISTS
40902  EMAIL_ALREADY_EXISTS
40903  ACCOUNT_LOCKED
40920  STATUS_INVALID

50000  INTERNAL_ERROR
```

说明：

```text
40901 只表示 USERNAME_ALREADY_EXISTS，不用于昵称非法。
昵称非法、avatarUrl 非法、新密码格式非法等统一使用 40002 PARAM_INVALID。
```

如后端后续补齐：

```text
40302 USER_STATUS_INVALID
40303 ACCOUNT_LOCKED
```

则 Profile 文档可整体迁移到 40302 / 40303；在当前阶段先以 main 已有错误码为准。

------

## 5. 枚举定义

### 5.1 UserRole

```text
USER
CREATOR
ADMIN
```

------

### 5.2 UserStatus

```text
ACTIVE
DISABLED
LOCKED
BANNED
```

说明：

```text
软注销账号使用 DISABLED。
```

------

### 5.3 TutorialStatus

```text
DRAFT
PUBLISHED
ARCHIVED
DELETED
```

------

### 5.4 TutorialReviewStatus

```text
DRAFT
PENDING_REVIEW
APPROVED
REJECTED
WITHDRAWN
```

------

### 5.5 LearningStatus

```text
IN_PROGRESS
COMPLETED
```

------

### 5.6 VideoStatus

```text
CREATED
UPLOADED
PROCESSING
READY
FAILED
REPLACED
DELETED
```

------

## 6. DTO 定义

### 6.1 ProfileUserDTO

用于当前登录用户自己的个人中心。

```ts
interface ProfileUserDTO {
  id: number
  username: string
  nickname: string
  email: string
  avatarUrl: string | null
  profileBackgroundUrl: string | null
  role: 'USER' | 'CREATOR' | 'ADMIN'
  status: 'ACTIVE' | 'DISABLED' | 'LOCKED' | 'BANNED'
  level: number
  createdAt: string
  updatedAt: string
}
```

字段说明：

```text
username：只读，不允许修改
email：只读，当前版本不提供修改
nickname：可修改
avatarUrl：可通过头像上传流程更新，也可清空
profileBackgroundUrl：可通过个人背景图上传流程更新，也可清空；仅保存 /file/** 相对路径
```

------

### 6.2 PublicUserDTO

用于他人公开主页。

```ts
interface PublicUserDTO {
  id: number
  username: string
  nickname: string
  avatarUrl: string | null
  profileBackgroundUrl: string | null
  level: number
  createdAt: string
}
```

公开用户信息不返回：

```text
email
status
role
updatedAt
```

------

### 6.3 ProfileStatsDTO

用于当前登录用户个人中心 Header。

```ts
interface ProfileStatsDTO {
  learningCount: number
  completedLearningCount: number
  savedTutorialCount: number
  likedTutorialCount: number
  followingUserCount: number
  followingCommunityCount: number
  submissionCount: number
}
```

统计来源：

```text
learningCount：
user_tutorial_progress 当前用户记录数

completedLearningCount：
user_tutorial_progress.status = COMPLETED

savedTutorialCount：
saves 当前用户收藏数

likedTutorialCount：
likes 当前用户点赞数

followingUserCount：
user_follows 当前用户关注用户数

followingCommunityCount：
community_follows 当前用户关注社区数

submissionCount：
tutorials.author_user_id = 当前用户 id 且 deleted_at IS NULL
```

------

### 6.4 PublicUserStatsDTO

用于他人公开主页 Header。

```ts
interface PublicUserStatsDTO {
  publishedTutorialCount: number
  followerCount: number
  followingUserCount: number
  followingCommunityCount: number
}
```

说明：

```text
他人主页只展示统计数字。
不提供他人点赞详情、收藏详情、学习记录详情、关注详情。
```

------

### 6.5 ViewerStateDTO

```ts
interface ViewerStateDTO {
  authenticated: boolean
  self: boolean
  followed: boolean
}
```

说明：

```text
authenticated：当前请求是否携带合法登录态
self：访问的用户是否为当前登录用户本人
followed：当前登录用户是否已关注该用户
```

------

### 6.6 UserBriefDTO

```ts
interface UserBriefDTO {
  id: number
  username: string
  nickname: string
  avatarUrl: string | null
  level: number
}
```

------

### 6.7 CommunityBriefDTO

```ts
interface CommunityBriefDTO {
  id: number
  name: string
  slug: string
  description?: string | null
  coverUrl?: string | null
}
```

------

### 6.8 TutorialBriefDTO

用于当前用户私有列表，例如学习记录、收藏、点赞、投稿。

```ts
interface TutorialBriefDTO {
  id: number
  title: string
  summary: string | null
  coverUrl: string | null
  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED' | 'DELETED'
  reviewStatus: 'DRAFT' | 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'
  publishedAt: string | null
  updatedAt: string
  author: UserBriefDTO
  community: CommunityBriefDTO
}
```

------

### 6.9 PublishedTutorialBriefDTO

用于他人公开主页的教程列表。

```ts
interface PublishedTutorialBriefDTO {
  id: number
  title: string
  summary: string | null
  coverUrl: string | null
  publishedAt: string | null
  updatedAt: string
  author: UserBriefDTO
  community: CommunityBriefDTO
}
```

说明：

```text
他人公开主页只返回已发布、审核通过、未删除的教程。
不返回草稿、审核中、已驳回、已撤回、已删除教程。
```

------

## 7. 当前登录用户个人中心 API

------

### 7.1 获取当前登录用户个人中心

```http
GET /api/profile
Authorization: Bearer <accessToken>
```

#### 说明

获取当前登录用户个人中心 Header 数据。

该接口只返回用户资料和统计信息，不返回完整学习记录、收藏列表、投稿列表。

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "user": {
      "id": 1,
      "username": "alice",
      "nickname": "Alice",
      "email": "alice@example.com",
      "avatarUrl": "/file/public/avatars/1/avatar.png",
      "profileBackgroundUrl": "/file/public/users/1/background.jpg",
      "role": "USER",
      "status": "ACTIVE",
      "level": 1,
      "createdAt": "2026-05-20T10:00:00Z",
      "updatedAt": "2026-05-29T10:30:00Z"
    },
    "stats": {
      "learningCount": 12,
      "completedLearningCount": 3,
      "savedTutorialCount": 18,
      "likedTutorialCount": 128,
      "followingUserCount": 24,
      "followingCommunityCount": 8,
      "submissionCount": 6
    }
  }
}
```

#### 错误

```text
40101 ACCESS_TOKEN_MISSING
40102 ACCESS_TOKEN_INVALID
40103 ACCESS_TOKEN_EXPIRED
40920 STATUS_INVALID
```

------

### 7.2 修改当前登录用户个人资料

```http
PATCH /api/profile
Authorization: Bearer <accessToken>
Content-Type: application/json
```

#### 请求

```json
{
  "nickname": "新的昵称",
  "avatarUrl": null,
  "profileBackgroundUrl": null
}
```

#### 字段说明

```text
nickname：
可选，1-50 字符。

avatarUrl：
可选。
null 表示清空头像。
非 null 时必须是当前用户 READY 状态的 AVATAR resource URL。

profileBackgroundUrl：
可选。
未传表示不修改个人背景图。
null 表示清空个人背景图。
非 null 时必须是当前用户 READY 状态的公开 IMAGE resource URL，且必须是 `/file/public/users/{currentUserId}/background.{ext}` 相对路径。
```

#### 不允许修改

```text
username
email
role
status
level
createdAt
updatedAt
```

#### avatarUrl 校验规则

如果 `avatarUrl` 非 null，后端必须校验：

```text
1. 必须以 /file/public/avatars/{currentUserId}/ 开头
2. 对应 resources 记录存在
3. resource_type = AVATAR
4. owner_type = USER
5. owner_id = 当前用户 id
6. status = READY
```

#### profileBackgroundUrl 校验规则

如果 `profileBackgroundUrl` 非 null，后端必须校验：

```text
1. 必须以 /file/public/users/{currentUserId}/background. 开头
2. 对应 resources 记录存在
3. resource_type = IMAGE
4. owner_type = USER
5. owner_id = 当前用户 id
6. visibility = PUBLIC
7. status = READY
8. deleted_at 为空
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 1,
    "username": "alice",
    "nickname": "新的昵称",
    "email": "alice@example.com",
    "avatarUrl": null,
    "profileBackgroundUrl": null,
    "role": "USER",
    "status": "ACTIVE",
    "level": 1,
    "createdAt": "2026-05-20T10:00:00Z",
    "updatedAt": "2026-05-29T11:00:00Z"
  }
}
```

#### 错误

```text
40001 PARAM_MISSING
40002 PARAM_INVALID
40003 REQUEST_BODY_INVALID
40102 ACCESS_TOKEN_INVALID
40103 ACCESS_TOKEN_EXPIRED
40300 FORBIDDEN
40400 NOT_FOUND
40920 STATUS_INVALID
```

------

### 7.3 修改密码

```http
PATCH /api/profile/password
Authorization: Bearer <accessToken>
Content-Type: application/json
```

#### 请求

```json
{
  "currentPassword": "old-password",
  "newPassword": "new-password"
}
```

#### 规则

```text
1. 校验 currentPassword。
2. 校验 newPassword 格式。
3. 更新 auth.password_hash。
4. 更新 auth.password_updated_at。
5. 建议撤销除当前 refresh session 外的其他 sessions。
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": null
}
```

#### 错误

```text
40001 PARAM_MISSING
40002 PARAM_INVALID
40003 REQUEST_BODY_INVALID
40102 ACCESS_TOKEN_INVALID
40103 ACCESS_TOKEN_EXPIRED
40104 ACCOUNT_OR_PASSWORD_ERROR
40920 STATUS_INVALID
```

------

### 7.4 软注销账号

```http
DELETE /api/profile/account
Authorization: Bearer <accessToken>
Content-Type: application/json
```

#### 请求

```json
{
  "password": "current-password",
  "confirmText": "注销账号"
}
```

#### 规则

```text
1. 校验登录态。
2. 校验 password。
3. 校验 confirmText 必须等于“注销账号”。
4. 将 users.status 更新为 DISABLED。
5. 撤销该用户所有 sessions。
6. 已发布教程、评论、收藏、点赞、关注不物理删除。
7. 后续该账号不可继续登录。
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": null
}
```

#### 错误

```text
40001 PARAM_MISSING
40002 PARAM_INVALID
40003 REQUEST_BODY_INVALID
40102 ACCESS_TOKEN_INVALID
40103 ACCESS_TOKEN_EXPIRED
40104 ACCOUNT_OR_PASSWORD_ERROR
40920 STATUS_INVALID
```

------

## 8. 头像上传流程

头像上传复用资源上传流程，不新增 `/api/profile/avatar` 文件上传接口。

------

### 8.1 创建头像上传会话

```http
POST /api/resources/upload-sessions
Authorization: Bearer <accessToken>
Content-Type: application/json
```

#### 请求

```json
{
  "resourceType": "AVATAR",
  "ownerType": "USER",
  "ownerId": 1,
  "purpose": "upload_avatar",
  "fileName": "avatar.png",
  "contentType": "image/png",
  "sizeBytes": 123456,
  "sha256": "optional-sha256"
}
```

#### 规则

```text
ownerId 必须等于当前登录用户 id。
后端生成 URL：
/file/public/avatars/{userId}/avatar.{ext}
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "uploadSessionId": "up_abc123",
    "resourceId": 9101,
    "url": "/file/public/avatars/1/avatar.png",
    "uploadUrl": "/file/public/avatars/1/avatar.png",
    "writeToken": "credential-write-token",
    "expiresAt": "2026-05-29T12:00:00Z"
  }
}
```

------

### 8.2 上传文件

```http
PUT <uploadUrl>
Authorization: Bearer <writeToken>
Content-Type: image/png
```

请求体为二进制文件内容。

------

### 8.3 完成上传会话

```http
POST /api/resources/upload-sessions/{uploadSessionId}/complete
Authorization: Bearer <accessToken>
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "resourceId": 9101,
    "url": "/file/public/avatars/1/avatar.png",
    "resourceType": "AVATAR",
    "ownerType": "USER",
    "ownerId": 1,
    "status": "READY"
  }
}
```

#### 重要说明

```text
complete 只负责把 resource 标记为 READY。
绑定头像或个人背景图必须继续调用 PATCH /api/profile。
个人背景图绑定时传 profileBackgroundUrl，清空时传 profileBackgroundUrl: null。
```

------

## 8.4 个人背景图上传流程

个人背景图复用资源上传流程，不新增 `/api/profile/background` 文件上传接口。

### 创建背景图上传会话

```http
POST /api/resources/upload-sessions
Authorization: Bearer <accessToken>
Content-Type: application/json
```

#### 请求

```json
{
  "resourceType": "IMAGE",
  "ownerType": "USER",
  "ownerId": 1,
  "purpose": "upload_profile_background",
  "fileName": "background.jpg",
  "contentType": "image/jpeg",
  "sizeBytes": 123456,
  "sha256": "optional-sha256"
}
```

#### 规则

```text
ownerType 必须是 USER。
ownerId 必须等于当前登录用户 id。
resourceType 必须是 IMAGE。
purpose 必须是 upload_profile_background。
visibility 固定为 PUBLIC。
contentType 只允许 image/jpeg、image/png、image/webp。
后端生成 URL：/file/public/users/{userId}/background.{ext}
```

#### 流程

```text
1. POST /api/resources/upload-sessions 创建会话。
2. PUT uploadUrl 上传文件，使用后端返回的 writeToken。
3. POST /api/resources/upload-sessions/{uploadSessionId}/complete。
4. PATCH /api/profile，传 {"profileBackgroundUrl": "/file/public/users/{userId}/background.{ext}"}。
5. GET /api/profile 和 GET /api/users/{userId} 返回 profileBackgroundUrl。
```

前端展示时可以使用 `resolveFileUrl(profileBackgroundUrl)`；PATCH 回后端时必须传原始 `/file/**` 相对路径。

## 9. 我的学习 / 历史记录 API

------

### 9.1 获取我的学习记录

```http
GET /api/profile/learning?page=1&size=20&status=IN_PROGRESS&sort=LAST_VIEWED_DESC&keyword=vue
Authorization: Bearer <accessToken>
```

#### Query 参数

```text
page：
默认 1。

size：
默认 20，最大 50。

status：
可选，IN_PROGRESS / COMPLETED。

sort：
可选。
LAST_VIEWED_DESC：最近观看倒序
FIRST_VIEWED_DESC：首次观看倒序
PROGRESS_DESC：进度倒序

keyword：
可选，按教程标题搜索。
```

#### 数据来源

```text
record_db.user_tutorial_progress
content_db.tutorials
content_db.communities
content_db.videos
identity_db.users
```

#### 支持展示

```text
lastPositionMs
progressPercent
currentStepIndex
firstViewedAt
lastViewedAt
completedAt
status
```

#### 不支持展示

```text
已完成 Step 数
卡住 Step
跳过 Step
Step 级历史流水
Step 级笔记
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "tutorialId": 101,
        "tutorial": {
          "id": 101,
          "title": "Vue3 交互式播放器实战",
          "summary": "从播放器到 Step 同步的完整教程",
          "coverUrl": "/file/tutorials/101/cover.png",
          "status": "PUBLISHED",
          "reviewStatus": "APPROVED",
          "publishedAt": "2026-05-20T10:00:00Z",
          "updatedAt": "2026-05-29T09:00:00Z",
          "author": {
            "id": 2,
            "username": "bob",
            "nickname": "Bob",
            "avatarUrl": "/file/public/avatars/2/avatar.png",
            "level": 3
          },
          "community": {
            "id": 1,
            "name": "前端开发",
            "slug": "frontend"
          }
        },
        "lastPositionMs": 125000,
        "progressPercent": 0.42,
        "currentStepIndex": 6,
        "firstViewedAt": "2026-05-20T10:00:00Z",
        "lastViewedAt": "2026-05-28T20:00:00Z",
        "completedAt": null,
        "status": "IN_PROGRESS"
      }
    ],
    "page": 1,
    "size": 20,
    "total": 1,
    "hasNext": false
  }
}
```

#### 前端展示建议

```text
教程标题
教程封面
当前停留 Step：第 currentStepIndex 步
观看到：lastPositionMs 格式化为 mm:ss
整体进度：progressPercent * 100%
首次观看时间
最近观看时间
状态：进行中 / 已完成
继续学习按钮
删除记录按钮
```

------

### 9.2 删除单条学习记录

```http
DELETE /api/profile/learning/tutorials/{tutorialId}
Authorization: Bearer <accessToken>
```

#### 说明

删除当前登录用户在指定教程上的学习记录。

#### SQL 语义

```sql
DELETE FROM user_tutorial_progress
WHERE user_id = :currentUserId
  AND tutorial_id = :tutorialId;
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": null
}
```

------

### 9.3 批量删除学习记录

```http
POST /api/profile/learning/batch-delete
Authorization: Bearer <accessToken>
Content-Type: application/json
```

#### 请求

```json
{
  "tutorialIds": [101, 102, 103]
}
```

#### 说明

批量删除当前登录用户指定教程集合的学习记录。

使用 `POST` 而不是 `DELETE + request body`，避免部分网关或客户端对 DELETE 请求体支持不一致。

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "deletedCount": 3
  }
}
```

------

### 9.4 清空全部学习记录

```http
DELETE /api/profile/learning
Authorization: Bearer <accessToken>
```

#### 说明

删除当前登录用户全部学习记录。

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "deletedCount": 12
  }
}
```

------

## 10. 我的收藏 API

前端 UI 可以叫“我的收藏”，但后端 API 统一使用 `saves/save/saved` 命名。

------

### 10.1 获取我的收藏教程

```http
GET /api/profile/saves?page=1&size=20&sort=CREATED_DESC&keyword=vue
Authorization: Bearer <accessToken>
```

#### Query 参数

```text
page：默认 1
size：默认 20，最大 50
sort：CREATED_DESC / CREATED_ASC
keyword：可选，按教程标题搜索
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "tutorialId": 101,
        "savedAt": "2026-05-21T10:00:00Z",
        "tutorial": {
          "id": 101,
          "title": "Spring Boot + Vue3 全栈实战",
          "summary": "从后端接口到前端页面的完整项目实战",
          "coverUrl": "/file/tutorials/101/cover.png",
          "status": "PUBLISHED",
          "reviewStatus": "APPROVED",
          "publishedAt": "2026-05-20T10:00:00Z",
          "updatedAt": "2026-05-29T09:00:00Z",
          "author": {
            "id": 2,
            "username": "bob",
            "nickname": "Bob",
            "avatarUrl": "/file/public/avatars/2/avatar.png",
            "level": 3
          },
          "community": {
            "id": 1,
            "name": "前端开发",
            "slug": "frontend"
          }
        }
      }
    ],
    "page": 1,
    "size": 20,
    "total": 1,
    "hasNext": false
  }
}
```

------

### 10.2 取消收藏教程

不新增 Profile 专用 mutation，复用教程收藏接口。

```http
DELETE /api/tutorials/{tutorialId}/save
Authorization: Bearer <accessToken>
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "saved": false,
    "saveCount": 17
  }
}
```

------

## 11. Header 浮窗详情 API

点赞、关注用户、关注社区不做独立页面，只作为个人中心 Header 的统计项和浮窗详情。

------

### 11.1 获取我点赞过的教程

```http
GET /api/profile/likes?page=1&size=5&keyword=vue
Authorization: Bearer <accessToken>
```

#### Query 参数

```text
page：默认 1
size：默认 5，最大 20
keyword：可选，按教程标题搜索
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "tutorialId": 101,
        "likedAt": "2026-05-22T12:00:00Z",
        "tutorial": {
          "id": 101,
          "title": "Vue3 交互式播放器实战",
          "summary": "从播放器到 Step 同步的完整教程",
          "coverUrl": "/file/tutorials/101/cover.png",
          "status": "PUBLISHED",
          "reviewStatus": "APPROVED",
          "publishedAt": "2026-05-20T10:00:00Z",
          "updatedAt": "2026-05-29T09:00:00Z",
          "author": {
            "id": 2,
            "username": "bob",
            "nickname": "Bob",
            "avatarUrl": "/file/public/avatars/2/avatar.png",
            "level": 3
          },
          "community": {
            "id": 1,
            "name": "前端开发",
            "slug": "frontend"
          }
        }
      }
    ],
    "page": 1,
    "size": 5,
    "total": 1,
    "hasNext": false
  }
}
```

#### 取消点赞

不新增 Profile 专用 mutation，复用教程点赞接口。

```http
DELETE /api/tutorials/{tutorialId}/like
Authorization: Bearer <accessToken>
```

------

### 11.2 获取我关注的用户

```http
GET /api/profile/following/users?page=1&size=5
Authorization: Bearer <accessToken>
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "followedAt": "2026-05-20T10:00:00Z",
        "user": {
          "id": 2,
          "username": "bob",
          "nickname": "Bob",
          "avatarUrl": "/file/public/avatars/2/avatar.png",
          "level": 3
        }
      }
    ],
    "page": 1,
    "size": 5,
    "total": 1,
    "hasNext": false
  }
}
```

#### 取消关注用户

不新增 Profile 专用 mutation，复用用户关注接口。

```http
DELETE /api/users/{userId}/follow
Authorization: Bearer <accessToken>
```

------

### 11.3 获取我关注的社区

```http
GET /api/profile/following/communities?page=1&size=5
Authorization: Bearer <accessToken>
```

#### 说明

当前版本个人中心只需要展示关注社区预览，因此只要求实现 GET。

社区关注 / 取消关注 mutation 可后置：

```http
POST   /api/communities/{communityId}/follow
DELETE /api/communities/{communityId}/follow
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "followedAt": "2026-05-18T10:00:00Z",
        "community": {
          "id": 1,
          "name": "前端开发",
          "slug": "frontend",
          "description": "Vue、React、工程化与 Web 性能优化",
          "coverUrl": "/file/communities/frontend-cover.png"
        }
      }
    ],
    "page": 1,
    "size": 5,
    "total": 1,
    "hasNext": false
  }
}
```

------

## 12. 我的投稿 API

------

### 12.1 获取我的投稿列表

```http
GET /api/profile/submissions?page=1&size=20&status=DRAFT&reviewStatus=PENDING_REVIEW&sort=UPDATED_DESC&keyword=vue
Authorization: Bearer <accessToken>
```

#### Query 参数

```text
page：
默认 1。

size：
默认 20，最大 50。

status：
可选，DRAFT / PUBLISHED / ARCHIVED / DELETED。

reviewStatus：
可选，DRAFT / PENDING_REVIEW / APPROVED / REJECTED / WITHDRAWN。

sort：
可选。
CREATED_DESC
UPDATED_DESC
PUBLISHED_DESC

keyword：
可选，按教程标题搜索。
```

#### 查询范围

```sql
WHERE tutorials.author_user_id = :currentUserId
  AND tutorials.deleted_at IS NULL
```

#### 说明

这是作者自己的投稿管理视图，因此可以返回：

```text
DRAFT
PENDING_REVIEW
APPROVED
REJECTED
WITHDRAWN
PUBLISHED
ARCHIVED
```

不要套用首页 Feed 的公开规则。

#### 响应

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
        "coverUrl": "/file/tutorials/101/cover.png",
        "status": "DRAFT",
        "reviewStatus": "DRAFT",
        "rejectedReason": null,
        "publishedAt": null,
        "createdAt": "2026-05-20T10:00:00Z",
        "updatedAt": "2026-05-29T10:00:00Z",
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
        }
      }
    ],
    "page": 1,
    "size": 20,
    "total": 1,
    "hasNext": false
  }
}
```

#### 状态展示映射

```text
status = DRAFT, reviewStatus = DRAFT
-> 草稿

reviewStatus = PENDING_REVIEW
-> 审核中

status = PUBLISHED, reviewStatus = APPROVED
-> 已发布

reviewStatus = REJECTED
-> 未通过

reviewStatus = WITHDRAWN
-> 已撤回

status = ARCHIVED
-> 已归档
```

------

## 13. 我的笔记 API

当前版本不提供我的笔记后端 API。

前端页面保留占位即可：

```text
我的笔记

当前版本暂未开放笔记聚合功能。
未来这里会展示你在各个教程 Step 中记录的学习笔记。
```

当前不实现：

```http
GET    /api/profile/notes
POST   /api/profile/notes
PATCH  /api/profile/notes/{noteId}
DELETE /api/profile/notes/{noteId}
```

------

## 14. 他人公开主页 API

------

### 14.1 获取他人公开主页

```http
GET /api/users/{userId}
Authorization: Bearer <accessToken> 可选
```

#### 说明

获取指定用户的公开主页信息。

该接口可匿名访问。

如果请求携带合法 token，则返回当前登录用户与目标用户之间的关系状态。

如果请求携带无效 token，则返回 401xx，不降级为匿名访问。

#### 公开返回字段

```text
id
username
nickname
avatarUrl
profileBackgroundUrl
level
createdAt
公开统计数据
viewerState
```

#### 不返回字段

```text
email
status
role
updatedAt
学习记录
收藏列表
点赞详情
关注详情
账号设置
```

#### 响应：未登录

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "user": {
      "id": 2,
      "username": "bob",
      "nickname": "Bob",
      "avatarUrl": "/file/public/avatars/2/avatar.png",
      "profileBackgroundUrl": "/file/public/users/2/background.jpg",
      "level": 3,
      "createdAt": "2026-05-10T08:00:00Z"
    },
    "stats": {
      "publishedTutorialCount": 5,
      "followerCount": 20,
      "followingUserCount": 8,
      "followingCommunityCount": 4
    },
    "viewerState": {
      "authenticated": false,
      "self": false,
      "followed": false
    }
  }
}
```

#### 响应：已登录且不是自己

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "user": {
      "id": 2,
      "username": "bob",
      "nickname": "Bob",
      "avatarUrl": "/file/public/avatars/2/avatar.png",
      "level": 3,
      "createdAt": "2026-05-10T08:00:00Z"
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
      "followed": true
    }
  }
}
```

#### 响应：已登录且访问自己

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "user": {
      "id": 1,
      "username": "alice",
      "nickname": "Alice",
      "avatarUrl": "/file/public/avatars/1/avatar.png",
      "level": 1,
      "createdAt": "2026-05-20T10:00:00Z"
    },
    "stats": {
      "publishedTutorialCount": 2,
      "followerCount": 10,
      "followingUserCount": 24,
      "followingCommunityCount": 8
    },
    "viewerState": {
      "authenticated": true,
      "self": true,
      "followed": false
    }
  }
}
```

#### 错误

```text
40102 ACCESS_TOKEN_INVALID
40103 ACCESS_TOKEN_EXPIRED
40400 NOT_FOUND
40920 STATUS_INVALID
```

------

### 14.2 获取他人已发布教程

```http
GET /api/users/{userId}/tutorials?page=1&size=20&sort=PUBLISHED_DESC&keyword=vue
Authorization: Bearer <accessToken> 可选
```

#### Query 参数

```text
page：
默认 1。

size：
默认 20，最大 50。

sort：
PUBLISHED_DESC / UPDATED_DESC。

keyword：
可选，按教程标题搜索。
```

#### 查询范围

只返回公开可访问教程：

```sql
WHERE tutorials.author_user_id = :userId
  AND tutorials.status = 'PUBLISHED'
  AND tutorials.review_status = 'APPROVED'
  AND tutorials.deleted_at IS NULL
```

视频规则：

```text
如果 tutorials.primary_video_id 不为空，则对应 primary video 应为 READY。
如果 tutorials.primary_video_id 为空，则允许作为纯文本教程展示。
```

#### 不返回

```text
草稿
审核中
被驳回
已撤回
已归档
已删除
```

#### 响应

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
        "coverUrl": "/file/tutorials/101/cover.png",
        "publishedAt": "2026-05-20T10:00:00Z",
        "updatedAt": "2026-05-29T09:00:00Z",
        "author": {
          "id": 2,
          "username": "bob",
          "nickname": "Bob",
          "avatarUrl": "/file/public/avatars/2/avatar.png",
          "level": 3
        },
        "community": {
          "id": 1,
          "name": "前端开发",
          "slug": "frontend"
        }
      }
    ],
    "page": 1,
    "size": 20,
    "total": 1,
    "hasNext": false
  }
}
```

------

### 14.3 关注用户

```http
POST /api/users/{userId}/follow
Authorization: Bearer <accessToken>
```

#### 说明

当前登录用户关注目标用户。

不允许关注自己。

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "followed": true,
    "followerCount": 21
  }
}
```

#### 错误

```text
40102 ACCESS_TOKEN_INVALID
40103 ACCESS_TOKEN_EXPIRED
40400 NOT_FOUND
40060 SELF_OPERATION_NOT_ALLOWED
```

------

### 14.4 取消关注用户

```http
DELETE /api/users/{userId}/follow
Authorization: Bearer <accessToken>
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "followed": false,
    "followerCount": 20
  }
}
```

------

## 15. 前端路由建议

### 15.1 当前登录用户个人中心

```text
/profile
/profile?tab=learning
/profile?tab=saves
/profile?tab=notes
/profile?tab=submissions
/profile?tab=settings
```

Tab：

```text
我的学习
我的收藏
我的笔记
我的投稿
账号设置
```

Header 统计项：

```text
学习记录数
收藏数
点赞数
关注用户数
关注社区数
投稿数
```

Header 浮窗：

```text
点击点赞数：
GET /api/profile/likes?page=1&size=5

点击关注用户数：
GET /api/profile/following/users?page=1&size=5

点击关注社区数：
GET /api/profile/following/communities?page=1&size=5
```

------

### 15.2 他人公开主页

```text
/users/{userId}
```

页面结构：

```text
Header
├── 默认背景图
├── 头像
├── 昵称
├── username
├── level
├── 发布教程数
├── 粉丝数
├── 关注按钮

Content
└── 已发布教程列表
```

他人主页不显示：

```text
邮箱
账号设置
我的学习
我的收藏
我的笔记
我的投稿管理
封面上传按钮
点赞详情浮窗
关注详情浮窗
```

------

## 16. 个人封面前端规则

当前版本个人封面由后端持久化到 `users.profile_background_url`。

自己的个人中心：

```text
1. 默认显示系统背景图。
2. 用户可以上传个人背景图。
3. 背景图通过 Resource 上传流程上传为 IMAGE + USER + PUBLIC 资源。
4. complete 后继续调用 PATCH /api/profile 绑定 profileBackgroundUrl。
5. 清空时 PATCH /api/profile，传 profileBackgroundUrl: null。
6. 页面展示使用 GET /api/profile 返回的 profileBackgroundUrl。
```

他人公开主页：

```text
1. 使用 GET /api/users/{userId} 返回的 profileBackgroundUrl。
2. profileBackgroundUrl 为空时显示系统默认背景图。
3. 不展示封面上传或清空入口。
```

前端实现建议：

```text
展示时使用 resolveFileUrl(profileBackgroundUrl)。
PATCH /api/profile 时必须传后端返回的原始 /file/** 相对路径。
不再使用 IndexedDB/localStorage 持久化个人背景图。
```

------

## 17. 接口清单汇总

### 17.1 当前登录用户个人中心

```http
GET    /api/profile
PATCH  /api/profile
PATCH  /api/profile/password
DELETE /api/profile/account
```

------

### 17.2 头像上传

```http
POST /api/resources/upload-sessions
PUT  <uploadUrl>
POST /api/resources/upload-sessions/{uploadSessionId}/complete
```

------

### 17.3 我的学习

```http
GET    /api/profile/learning
DELETE /api/profile/learning/tutorials/{tutorialId}
POST   /api/profile/learning/batch-delete
DELETE /api/profile/learning
```

------

### 17.4 我的收藏

```http
GET    /api/profile/saves
DELETE /api/tutorials/{tutorialId}/save
```

------

### 17.5 Header 浮窗详情

```http
GET    /api/profile/likes
GET    /api/profile/following/users
GET    /api/profile/following/communities
DELETE /api/tutorials/{tutorialId}/like
DELETE /api/users/{userId}/follow
```

------

### 17.6 我的投稿

```http
GET /api/profile/submissions
```

------

### 17.7 他人公开主页

```http
GET    /api/users/{userId}
GET    /api/users/{userId}/tutorials
POST   /api/users/{userId}/follow
DELETE /api/users/{userId}/follow
```

------

### 17.8 当前不实现

```http
GET    /api/profile/notes
PATCH  /api/profile/settings
POST   /api/profile/cover
PATCH  /api/profile/cover

GET    /api/profile/favorites
DELETE /api/profile/favorites/{tutorialId}

GET    /api/users/{userId}/profile
GET    /api/users/{userId}/learning
GET    /api/users/{userId}/saves
GET    /api/users/{userId}/likes
GET    /api/users/{userId}/following/users
GET    /api/users/{userId}/following/communities
```

------

## 18. 后端实现建议

建议新增模块：

```text
profile/controller/ProfileController
profile/controller/PublicUserController
profile/service/ProfileService
profile/dto/ProfileDtos
```

DataGateway 建议扩展：

```text
query/findProfileUser
query/countProfileStats
query/listProfileLearning
query/listProfileSaves
query/listProfileLikes
query/listProfileFollowingUsers
query/listProfileFollowingCommunities
query/listProfileSubmissions
query/findPublicUserProfile
query/listPublicUserPublishedTutorials

transaction/updateProfile
transaction/changePassword
transaction/disableAccount
transaction/deleteLearningProgress
transaction/batchDeleteLearningProgress
transaction/clearLearningProgress
```

分层约束：

```text
Controller 只处理 HTTP 请求和响应。
Application Service 处理业务流程。
DataGateway 负责跨库查询和事务。
Service 不直接 import Mapper。
DataGateway 不处理 OSS、JWT、HTTP、Media 逻辑。
```

------

## 19. 推荐实施顺序

### Phase 1：个人中心和他人主页基础

```http
GET    /api/profile
PATCH  /api/profile
PATCH  /api/profile/password
DELETE /api/profile/account

GET    /api/users/{userId}
GET    /api/users/{userId}/tutorials
```

目标：

```text
个人 Header 可显示。
账号设置可改昵称、密码、注销。
他人主页可打开。
```

------

### Phase 2：个人中心核心列表

```http
GET    /api/profile/learning
DELETE /api/profile/learning/tutorials/{tutorialId}
POST   /api/profile/learning/batch-delete
DELETE /api/profile/learning

GET    /api/profile/saves
GET    /api/profile/submissions
```

目标：

```text
我的学习、我的收藏、我的投稿可用。
```

------

### Phase 3：Header 浮窗互动

```http
GET /api/profile/likes
GET /api/profile/following/users
GET /api/profile/following/communities
```

目标：

```text
点赞、关注用户、关注社区浮窗可用。
```

------

### Phase 4：社区关注 mutation，可选

```http
POST   /api/communities/{communityId}/follow
DELETE /api/communities/{communityId}/follow
```

目标：

```text
社区页支持关注 / 取消关注。
```
