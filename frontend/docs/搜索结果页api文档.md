# Search API 文档

## 1. 模块定位

搜索模块用于支持：

```text
/search
```

搜索对象：

```text
1. 教程 Tutorial
2. 作者 User
3. 社区 Community
```

当前版本不支持：

```text
1. Step 搜索
2. Markdown 全文搜索
3. 评论搜索
4. 代码块搜索
5. 搜索建议
6. 搜索历史云同步
7. 拼写纠错
8. Elasticsearch / OpenSearch
9. 有视频 / 纯文本筛选
10. 播放量 / 浏览量统计
```

------

## 2. 通用约定

### 2.1 Base URL

```http
/api
```

### 2.2 统一响应格式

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

### 2.3 分页格式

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
page：默认 1
size：默认 20，最大 50
```

### 2.4 认证规则

```text
未登录：
返回公开搜索结果。

已登录且 token 合法：
返回公开搜索结果，并补充 liked / saved / followed / self 等 viewerState。

已登录但 token 无效：
返回 401xx，不降级为匿名访问。
```

------

## 3. 错误码

搜索模块使用当前项目五位错误码体系。

```text
0      SUCCESS

40001 PARAM_MISSING
40002 PARAM_INVALID
40003 REQUEST_BODY_INVALID

40101 ACCESS_TOKEN_MISSING
40102 ACCESS_TOKEN_INVALID
40103 ACCESS_TOKEN_EXPIRED

50000 INTERNAL_SERVER_ERROR
```

规则：

```text
q 缺失：40001 PARAM_MISSING
q trim 后为空：40002 PARAM_INVALID
q 超过 100 字符：40002 PARAM_INVALID
type 非法：40002 PARAM_INVALID
sort 非法：40002 PARAM_INVALID
page / size 非法：40002 PARAM_INVALID
```

------

## 4. 枚举定义

### 4.1 SearchType

```text
ALL
TUTORIAL
USER
COMMUNITY
```

### 4.2 SearchSort

```text
RELEVANCE
LATEST
HOT
```

### 4.3 SearchResultType

```text
TUTORIAL
USER
COMMUNITY
```

### 4.4 MatchedField

```text
TITLE
SUMMARY
AUTHOR_NICKNAME
USERNAME
NICKNAME
COMMUNITY_NAME
COMMUNITY_SLUG
COMMUNITY_DESCRIPTION
```

------

## 5. DTO 定义

### 5.1 SearchResponseDTO

```ts
interface SearchResponseDTO {
  query: string
  type: 'ALL' | 'TUTORIAL' | 'USER' | 'COMMUNITY'
  sort: 'RELEVANCE' | 'LATEST' | 'HOT'
  items: SearchResultItemDTO[]
  page: number
  size: number
  total: number
  hasNext: boolean
}
```

------

### 5.2 SearchResultItemDTO

```ts
interface SearchResultItemDTO {
  type: 'TUTORIAL' | 'USER' | 'COMMUNITY'
  score: number
  matchedFields: MatchedField[]

  tutorial?: TutorialSearchDTO
  user?: UserSearchDTO
  community?: CommunitySearchDTO
}
```

说明：

```text
type = TUTORIAL 时只返回 tutorial。
type = USER 时只返回 user。
type = COMMUNITY 时只返回 community。
```

------

### 5.3 TutorialSearchDTO

```ts
interface TutorialSearchDTO {
  id: number
  title: string
  summary: string | null

  cover: {
    resourceId: number | null
    url: string
  } | null

  durationMs: number | null
  publishedAt: string | null

  author: {
    id: number
    nickname: string
    avatar: {
      resourceId: number | null
      url: string
    } | null
  }

  community: {
    id: number
    slug: string
    name: string
  }

  stats: {
    likeCount: number
    commentCount: number
    saveCount: number
  }

  viewerState: {
    liked: boolean
    saved: boolean
  } | null
}
```

查询范围：

```sql
tutorials.status = 'PUBLISHED'
AND tutorials.review_status = 'APPROVED'
AND tutorials.deleted_at IS NULL
AND communities.status = 'ACTIVE'
AND communities.deleted_at IS NULL
```

搜索字段：

```text
tutorials.title
tutorials.summary
users.nickname
communities.name
```

说明：

```text
当前版本不返回 viewCount。
当前版本不展示播放量 / 浏览量。
```

------

### 5.4 UserSearchDTO

```ts
interface UserSearchDTO {
  id: number
  username: string
  nickname: string
  avatarUrl: string | null
  level: number

  stats: {
    publishedTutorialCount: number
    followerCount: number
  }

  viewerState: {
    followed: boolean
    self: boolean
  } | null
}
```

查询范围：

```sql
users.status = 'ACTIVE'
```

搜索字段：

```text
users.username
users.nickname
```

说明：

```text
Search UserSearchDTO 当前返回 avatarUrl。
不返回 ResourceRef avatar。
```

不返回：

```text
email
role
status
updatedAt
```

------

### 5.5 CommunitySearchDTO

```ts
interface CommunitySearchDTO {
  id: number
  slug: string
  name: string
  description: string | null
  coverUrl: string | null

  stats: {
    tutorialCount: number
    followerCount: number
  }

  followed: boolean

  createdAt: string
  updatedAt: string
  latestTutorialPublishedAt: string | null
}
```

查询范围：

```sql
communities.status = 'ACTIVE'
AND communities.deleted_at IS NULL
```

搜索字段：

```text
communities.name
communities.slug
communities.description
```

------

## 6. API

### 6.1 全局搜索

```http
GET /api/search?q=vue&type=ALL&sort=RELEVANCE&page=1&size=20
Authorization: Bearer <accessToken> 可选
```

#### Query 参数

```text
q：
必填，搜索关键词，trim 后 1-100 字符。

type：
可选，ALL / TUTORIAL / USER / COMMUNITY，默认 ALL。

sort：
可选，RELEVANCE / LATEST / HOT，默认 RELEVANCE。

page：
可选，默认 1。

size：
可选，默认 20，最大 50。
```

#### 响应

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "query": "vue",
    "type": "ALL",
    "sort": "RELEVANCE",
    "items": [
      {
        "type": "TUTORIAL",
        "score": 90,
        "matchedFields": ["TITLE"],
        "tutorial": {
          "id": 101,
          "title": "Vue3 交互式播放器实战",
          "summary": "从播放器到 Step 同步的完整教程",
          "cover": {
            "resourceId": 9001,
            "url": "/file/public/tutorials/101/cover.png"
          },
          "durationMs": 720000,
          "publishedAt": "2026-05-30T10:00:00+09:00",
          "author": {
            "id": 2,
            "nickname": "Bob",
            "avatar": null
          },
          "community": {
            "id": 1,
            "slug": "frontend-development",
            "name": "Frontend Development"
          },
          "stats": {
            "likeCount": 80,
            "commentCount": 12,
            "saveCount": 40
          },
          "viewerState": {
            "liked": false,
            "saved": true
          }
        }
      },
      {
        "type": "USER",
        "score": 80,
        "matchedFields": ["NICKNAME"],
        "user": {
          "id": 2,
          "username": "bob",
          "nickname": "Bob",
          "avatarUrl": "/file/public/avatars/2/avatar.png",
          "level": 3,
          "stats": {
            "publishedTutorialCount": 12,
            "followerCount": 128
          },
          "viewerState": {
            "followed": false,
            "self": false
          }
        }
      },
      {
        "type": "COMMUNITY",
        "score": 70,
        "matchedFields": ["COMMUNITY_DESCRIPTION"],
        "community": {
          "id": 1,
          "slug": "frontend-development",
          "name": "Frontend Development",
          "description": "Vue、React、CSS 工程化与前端项目实践",
          "coverUrl": null,
          "stats": {
            "tutorialCount": 32,
            "followerCount": 128
          },
          "followed": false,
          "createdAt": "2026-05-30T10:00:00+09:00",
          "updatedAt": "2026-05-30T10:00:00+09:00",
          "latestTutorialPublishedAt": "2026-05-30T09:00:00+09:00"
        }
      }
    ],
    "page": 1,
    "size": 20,
    "total": 3,
    "hasNext": false
  }
}
```

------

### 6.2 只搜索教程

```http
GET /api/search?q=spring&type=TUTORIAL&sort=HOT&page=1&size=20
Authorization: Bearer <accessToken> 可选
```

说明：

```text
只返回 type = TUTORIAL 的结果。
```

------

### 6.3 只搜索作者

```http
GET /api/search?q=alice&type=USER&sort=RELEVANCE&page=1&size=20
Authorization: Bearer <accessToken> 可选
```

说明：

```text
只返回 type = USER 的结果。
```

------

### 6.4 只搜索社区

```http
GET /api/search?q=frontend&type=COMMUNITY&sort=LATEST&page=1&size=20
Authorization: Bearer <accessToken> 可选
```

说明：

```text
只返回 type = COMMUNITY 的结果。
```

------

## 7. 排序规则

### 7.1 RELEVANCE

默认排序。

固定相关度分值：

```text
标题 / 名称完全匹配：100
标题 / 名称前缀匹配：80
标题 / 名称包含：60
简介 / description 包含：40
作者昵称匹配：30
username / slug 匹配：30
```

最终排序：

```text
score DESC
hotScore DESC
updatedAt DESC
id DESC
```

说明：

```text
score 和 matchedFields 必须由同一套规则生成。
```

------

### 7.2 LATEST

```text
教程：publishedAt DESC
作者：createdAt DESC
社区：createdAt DESC
```

混合搜索时按统一时间倒序排列。

最终排序：

```text
latestTime DESC
score DESC
id DESC
```

------

### 7.3 HOT

热度分：

```text
教程 hotScore =
likeCount * 5
+ saveCount * 5
+ commentCount * 3

作者 hotScore =
followerCount * 5
+ publishedTutorialCount * 3

社区 hotScore =
followerCount * 5
+ tutorialCount * 3
```

最终排序：

```text
hotScore DESC
score DESC
updatedAt DESC
id DESC
```

说明：

```text
HOT 不使用播放量 / 浏览量。
当前版本不返回 viewCount。
```

------

## 8. ALL 混合分页规则

当：

```text
type = ALL
```

后端处理规则：

```text
1. 分别查询 Tutorial / User / Community 的 page * size 个候选结果。
2. 分别计算 score / hotScore / latestTime / matchedFields。
3. 合并三类候选结果。
4. 按 sort 规则统一排序。
5. 对合并后的结果进行最终分页切片。
6. total = tutorialTotal + userTotal + communityTotal。
```

禁止做法：

```text
不能每一类只查当前 page / size 后直接合并。
```

原因：

```text
避免第二页、第三页结果重复、漏项或排序不稳定。
```

当：

```text
type = TUTORIAL / USER / COMMUNITY
```

只查询对应类型，并对该类型独立分页。

------

## 9. 前端展示规则

### 9.1 页面路由

```text
/search?q=vue&type=ALL&sort=RELEVANCE
```

### 9.2 Tab

```text
全部 -> type=ALL
教程 -> type=TUTORIAL
作者 -> type=USER
社区 -> type=COMMUNITY
```

### 9.3 排序

```text
相关度 -> sort=RELEVANCE
最新 -> sort=LATEST
最热 -> sort=HOT
```

### 9.4 跳转规则

```text
TUTORIAL:
进入 /canvas/{tutorialId}

USER:
进入 /users/{userId}

COMMUNITY:
进入 /community/{slug}
```

### 9.5 matchedFields 展示建议

```text
TITLE -> 标题匹配
SUMMARY -> 简介匹配
AUTHOR_NICKNAME -> 作者匹配
USERNAME -> 用户名匹配
NICKNAME -> 昵称匹配
COMMUNITY_NAME -> 社区匹配
COMMUNITY_SLUG -> Slug 匹配
COMMUNITY_DESCRIPTION -> 简介匹配
```

### 9.6 教程卡片展示建议

教程搜索卡片展示：

```text
封面
标题
简介
作者
社区
发布时间
时长
点赞数
收藏数
评论数
匹配标签
开始学习 / 继续学习按钮
```

不展示：

```text
播放量
浏览量
```

------

## 10. 后端实现建议

建议新增模块：

```text
search/controller/SearchController
search/service/SearchService
search/dto/SearchDtos
```

DataGateway 建议新增：

```text
query/searchTutorials
query/searchUsers
query/searchCommunities
```

实现建议：

```text
1. 不接 Elasticsearch / OpenSearch。
2. 使用数据库 LIKE / ILIKE 完成搜索。
3. type != ALL 时只查对应类型。
4. type = ALL 时分别查询三类候选，Service 层合并排序分页。
5. Tutorial DTO 尽量复用 Home 教程卡片聚合逻辑。
6. Community DTO 尽量复用 Community Summary 聚合逻辑。
7. liked / saved / followed / self 复用现有互动状态聚合逻辑。
```

SQL 匹配示例：

```sql
LOWER(title) LIKE LOWER('%' || :q || '%')
```

------

## 11. 接口清单汇总

```http
GET /api/search
```

当前不新增：

```http
GET /api/search/suggestions
GET /api/search/history
DELETE /api/search/history
GET /api/search/hot-keywords
```