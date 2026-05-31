# Community API 文档

## 1. 模块定位

社区模块用于支持：

```text
/community
  社区目录页，用于浏览全部社区、热门社区、最新社区和我关注的社区。

/community/{slug}
  社区详情页，用于展示单个社区信息，以及该社区下的教程 Feed。
```

社区不是帖子系统，不是分类系统；当前社区的内容实体是：

```text
Tutorial
```

不是：

```text
Post
```

---

## 2. 当前版本支持范围

支持：

```text
1. 获取社区广场统计信息。
2. 获取社区分页列表。
3. 按 ALL / HOT / LATEST / FOLLOWED 查看社区。
4. 创建社区。
5. 获取单个社区详情。
6. 获取单个社区下的教程列表。
7. 关注社区。
8. 取消关注社区。
```

不支持：

```text
1. 社区分类。
2. 社区标签。
3. 社区内搜索。
4. 在线人数。
5. 社区规则。
6. 社区公告。
7. 帖子系统。
8. 社区成员列表。
9. 社区管理员列表。
10. 社区审核流程。
11. 创建社区时上传封面。
12. 编辑/删除社区。
```

---

## 3. 通用约定

### 3.1 响应格式

```ts
interface ApiResponse<T> {
  code: number;
  message: string;
  data: T | null;
}
```

### 3.2 分页格式

```ts
interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
  hasNext: boolean;
}
```

分页参数：

```text
page: 从 1 开始，默认 1。
size: 默认 24，最大 100。
```

### 3.3 认证规则

公开接口：

```text
未登录：
  返回公开数据，followed=false。

已登录且 token 合法：
  返回公开数据，并返回当前用户 followed 状态。

已登录但 token 无效：
  返回 401xx，不降级匿名。
```

需要登录接口：

```text
POST /api/communities
POST /api/communities/{idOrSlug}/follow
DELETE /api/communities/{idOrSlug}/follow
```

---

## 4. 错误码

社区模块使用当前五位码体系。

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
50000 INTERNAL_SERVER_ERROR
```

社区创建冲突保留细分码：

```text
40941 COMMUNITY_NAME_EXISTS
40942 COMMUNITY_SLUG_EXISTS
```

规则：

```text
1. 社区不存在、已删除、不可公开访问：40400。
2. 无权创建社区：40300。
3. 社区状态不允许操作：40920。
4. 社区名称重复：40941。
5. 社区 slug 重复：40942。
6. follow/unfollow 幂等，不返回 ALREADY_FOLLOWED / NOT_FOLLOWING。
```

---

## 5. 枚举

```ts
type CommunityStatus = "ACTIVE" | "ARCHIVED" | "DELETED";

type CommunityListView = "ALL" | "HOT" | "LATEST" | "FOLLOWED";
```

公开页面只返回：

```text
status = ACTIVE
deleted_at IS NULL
```

---

## 6. DTO

### 6.1 CommunityOverviewDTO

```ts
interface CommunityOverviewDTO {
  communityCount: number;
  tutorialCount: number;
  followCount: number;
}
```

统计规则：

```text
communityCount:
  ACTIVE 且未删除的社区数量。

tutorialCount:
  PUBLISHED + APPROVED 且未删除，且所属社区 ACTIVE 的教程数量。

followCount:
  ACTIVE 社区的 community_follows 总数。
```

---

### 6.2 CommunitySummaryDTO

```ts
interface CommunitySummaryDTO {
  id: number;
  slug: string;
  name: string;
  description: string | null;
  coverUrl: string | null;

  status: "ACTIVE";

  followerCount: number;
  tutorialCount: number;
  followed: boolean;

  createdAt: string;
  updatedAt: string;
  latestTutorialPublishedAt: string | null;
}
```

---

### 6.3 CommunityDetailDTO

当前与 `CommunitySummaryDTO` 一致，后续可扩展：

```ts
interface CommunityDetailDTO extends CommunitySummaryDTO {}
```

---

### 6.4 CreateCommunityRequest

```ts
interface CreateCommunityRequest {
  name: string;
  slug: string;
  description?: string | null;
}
```

校验：

```text
name:
  必填，trim 后 1-100 字符，全局唯一。

slug:
  必填，trim 后 1-100 字符，全局唯一。
  只允许小写字母、数字、短横线。
  正则：^[a-z0-9]+(?:-[a-z0-9]+)*$

description:
  可选，trim 后最多 500 字符。
  空字符串按 null 处理。
```

保留 slug：

```text
overview
search
me
```

当前版本不接受：

```text
categoryId
tags
rules
announcement
coverUrl
members
```

---

### 6.5 CreateCommunityResponseDTO

创建成功后返回完整详情：

```ts
type CreateCommunityResponseDTO = CommunityDetailDTO;
```

创建规则：

```text
1. 当前登录用户必须是 CREATOR 或 ADMIN。
2. communities.status = ACTIVE。
3. communities.cover_url = null。
4. 插入 community_members：
   role = OWNER
   status = ACTIVE。
5. 创建者自动关注该社区。
6. 返回 followed=true。
```

备注：创建社区涉及 content_db 与 record_db，后端不做跨库强事务；Service 层按 DataGateway 规则分别调用 content transaction 与 record transaction。

---

### 6.6 CommunityFollowStateDTO

```ts
interface CommunityFollowStateDTO {
  communityId: number;
  followed: boolean;
  followerCount: number;
}
```

---

### 6.7 CommunityTutorialDTO

社区教程列表复用当前 Home 教程卡片结构，并补充 community 字段。

建议结构：

```ts
interface CommunityTutorialDTO {
  id: number;
  title: string;
  summary: string | null;

  cover: {
    resourceId: number | null;
    url: string;
  } | null;

  durationMs: number | null;
  publishedAt: string | null;

  author: {
    id: number;
    nickname: string;
    avatar: {
      resourceId: number | null;
      url: string;
    } | null;
  };

  stats: {
    viewCount: number;
    likeCount: number;
    commentCount: number;
    saveCount: number;
  };

  viewerState: {
    liked: boolean;
    saved: boolean;
  } | null;

  community: {
    id: number;
    slug: string;
    name: string;
  };
}
```

不要在本接口额外引入当前 Home DTO 不支持的 `author.username / author.level`，除非后续统一扩展 Home 卡片 DTO。

---

## 7. API

### 7.1 获取社区广场统计

```http
GET /api/communities/overview
Authorization: Bearer <accessToken> 可选
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "communityCount": 12,
    "tutorialCount": 86,
    "followCount": 248
  }
}
```

---

### 7.2 获取社区分页列表

```http
GET /api/communities?view=ALL&page=1&size=24
Authorization: Bearer <accessToken> 可选
```

参数：

```text
view: ALL / HOT / LATEST / FOLLOWED，默认 ALL。
page: 默认 1。
size: 默认 24，最大 100。
```

规则：

```text
ALL:
  ACTIVE 社区，created_at DESC。

LATEST:
  ACTIVE 社区，created_at DESC。

HOT:
  ACTIVE 社区，followerCount DESC、tutorialCount DESC、latestTutorialPublishedAt DESC。

FOLLOWED:
  仅当前登录用户关注的 ACTIVE 社区。
  未登录返回 40101。
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "id": 1,
        "slug": "frontend-development",
        "name": "Frontend Development",
        "description": "Vue、React、CSS 工程化与前端项目实践",
        "coverUrl": null,
        "status": "ACTIVE",
        "followerCount": 128,
        "tutorialCount": 32,
        "followed": false,
        "createdAt": "2026-05-30T10:00:00+09:00",
        "updatedAt": "2026-05-30T10:00:00+09:00",
        "latestTutorialPublishedAt": "2026-05-29T20:00:00+09:00"
      }
    ],
    "page": 1,
    "size": 24,
    "total": 12,
    "hasNext": false
  }
}
```

---

### 7.3 创建社区

```http
POST /api/communities
Authorization: Bearer <accessToken>
Content-Type: application/json
```

请求：

```json
{
  "name": "Frontend Development",
  "slug": "frontend-development",
  "description": "Vue、React、CSS 工程化与前端项目实践"
}
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 1,
    "slug": "frontend-development",
    "name": "Frontend Development",
    "description": "Vue、React、CSS 工程化与前端项目实践",
    "coverUrl": null,
    "status": "ACTIVE",
    "followerCount": 1,
    "tutorialCount": 0,
    "followed": true,
    "createdAt": "2026-05-30T10:00:00+09:00",
    "updatedAt": "2026-05-30T10:00:00+09:00",
    "latestTutorialPublishedAt": null
  }
}
```

错误：

```text
40002: name/slug/description 非法
40300: 当前用户不是 CREATOR 或 ADMIN
40941: name 已存在
40942: slug 已存在
```

---

### 7.4 获取社区详情

```http
GET /api/communities/{communityIdOrSlug}
Authorization: Bearer <accessToken> 可选
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 1,
    "slug": "frontend-development",
    "name": "Frontend Development",
    "description": "Vue、React、CSS 工程化与前端项目实践",
    "coverUrl": null,
    "status": "ACTIVE",
    "followerCount": 128,
    "tutorialCount": 32,
    "followed": false,
    "createdAt": "2026-05-30T10:00:00+09:00",
    "updatedAt": "2026-05-30T10:00:00+09:00",
    "latestTutorialPublishedAt": "2026-05-29T20:00:00+09:00"
  }
}
```

规则：

```text
communityIdOrSlug:
  全数字按 id 解析；
  非全数字按 slug 解析。

只返回 ACTIVE + deleted_at IS NULL。
不存在、ARCHIVED、DELETED 均返回 40400。
```

---

### 7.5 获取社区教程列表

```http
GET /api/communities/{communityIdOrSlug}/tutorials?page=1&size=20
Authorization: Bearer <accessToken> 可选
```

规则：

```text
只返回：
  tutorials.status = PUBLISHED
  tutorials.review_status = APPROVED
  tutorials.deleted_at IS NULL
  communities.status = ACTIVE
  communities.deleted_at IS NULL
```

排序：

```text
published_at DESC, id DESC
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [],
    "page": 1,
    "size": 20,
    "total": 0,
    "hasNext": false
  }
}
```

---

### 7.6 关注社区

```http
POST /api/communities/{communityIdOrSlug}/follow
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "communityId": 1,
    "followed": true,
    "followerCount": 129
  }
}
```

幂等：

```text
已关注再次关注仍返回 followed=true。
```

---

### 7.7 取消关注社区

```http
DELETE /api/communities/{communityIdOrSlug}/follow
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "communityId": 1,
    "followed": false,
    "followerCount": 128
  }
}
```

幂等：

```text
未关注时取消关注仍返回 followed=false。
```
