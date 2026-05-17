# Meow P3 API 规范文档

## 0. 实现范围说明

本文档给出 Meow 后端 API 的完整目标设计；当前阶段采用 **MVP-A / MVP-B / P3 设计保留 / Future 扩展** 四层实现优先级。

本文档包含两类阅读视角：

1. **当前联调视角**：优先关注 MVP-A，其次关注 MVP-B。MVP-A 是最小真实闭环，MVP-B 是有时间再做、允许简化实现的增强联调接口。
2. **详细设计视角**：P3 设计保留接口用于支撑类图、ER 图、SOLID 检查、数据库设计和长期接口边界，不保证当前阶段全部实现。

未标记为 MVP-A 或 MVP-B 的接口不作为当前阶段前后端联调的强制交付内容。若代码中提前暴露未实现接口，应返回明确的未实现错误，而不能返回假成功。

`credential` 是后端内部资源凭据签发基础设施，不直接增加前端公开 API。前端仍通过 Resource API 申请上传会话；API 主服务在完成用户身份、业务权限、资源用途、bucket/key 审查后，内部调用 `credential` 签发短期资源访问凭据。

推荐未实现响应：

```http
HTTP/1.1 501 Not Implemented
Content-Type: application/json
```

```json
{
  "code": 5001,
  "message": "该接口已预留，当前阶段尚未实现",
  "data": null
}
```

### 0.1 实现状态标记

每个模块或接口使用以下状态标记：

| 实现状态    | 含义                                                                                   | 当前承诺                              |
| ----------- | -------------------------------------------------------------------------------------- | ------------------------------------- |
| MVP-A       | 最小真实联调闭环，优先真实实现，不建议使用固定 mock；如果确实做不完，应从 MVP-A 降级   | 当前阶段优先交付                      |
| MVP-B       | 增强联调接口；页面上很有用，但允许使用 seed/dev profile 的简化真实数据；不应返回假成功 | 有时间则实现，允许简化                |
| P3 设计保留 | 用于类图、ER 图、SOLID、数据库设计和后续迭代，不作为当前联调承诺                       | 可只写文档或 skeleton，未实现返回 501 |
| Future 扩展 | 长期扩展能力，当前项目周期内不建议投入                                                 | 当前阶段不承诺                        |

### 0.2 模块级优先级总览

| 模块               | MVP-A                                                      | MVP-B                                                  | P3 设计保留                                             | Future 扩展                                          |
| ------------------ | ---------------------------------------------------------- | ------------------------------------------------------ | ------------------------------------------------------- | ---------------------------------------------------- |
| Auth/User          | register / login / refresh / logout / me                   | profile update / preferences / my tutorials 简化       | history / notes 聚合                                    | delete account / third-party auth / 他人主页关注系统 |
| Tutorial / Creator | list / detail / create / update                            | workspace / publish / simple steps / creator tutorials | delete / advanced step editor / analytics               | 复杂推荐流                                           |
| Resource           | upload session / single raw upload / meta / 公开小文件读取 | Range / 大文件流式 / 私有资源读取 / delete             | multipart / upload resume / HLS 子资源代理              | CDN 或外部对象存储直连优化                           |
| Record             | progress / favorite                                        | continue-learning                                      | history / notes                                         | 更复杂的学习画像                                     |
| Comment            | list / create                                              | delete / step-time comment 简化                        | thread moderation / rating 预留                         | 完整评分体系与反作弊                                 |
| Community / Search | community list / community tutorials                       | community detail / simple search                       | stuck steps / fine-grained search over step-code-text   | 社区治理与推荐                                       |
| Video / Media      | none                                                       | video metadata stub / media task stub                  | real transcode / playback / HLS                         | AI 锚点识别 / 字幕语义分析                           |

### 0.3 MVP-A：最小真实联调闭环

> 必须优先真实实现；不建议使用固定 mock。该层用于答辩时跑通一条最小真实路径：登录 → 浏览教程 → 查看详情 → 创建/编辑教程草稿 → 上传封面或附件 → 更新学习进度 → 收藏 → 评论 → 社区浏览。

| 模块      | 方法   | 路径                                                       | 说明                             |
| --------- | ------ | ---------------------------------------------------------- | -------------------------------- |
| Auth/User | POST   | `/api/auth/register`                                       | 用户注册                         |
| Auth/User | POST   | `/api/auth/login`                                          | 用户登录                         |
| Auth/User | POST   | `/api/auth/refresh`                                        | 刷新 Access Token                |
| Auth/User | POST   | `/api/auth/logout`                                         | 登出                             |
| Auth/User | GET    | `/api/users/me`                                            | 当前用户信息                     |
| Tutorial  | GET    | `/api/tutorials`                                           | 教程列表，支持基础筛选           |
| Tutorial  | GET    | `/api/tutorials/{tutorialId}`                              | 教程详情                         |
| Tutorial  | POST   | `/api/tutorials`                                           | 创建教程草稿                     |
| Tutorial  | PUT    | `/api/tutorials/{tutorialId}`                              | 更新教程基础信息                 |
| Resource  | POST   | `/api/resources/upload-sessions`                           | 创建上传会话                     |
| Resource  | PUT    | `/api/resources/upload-sessions/{uploadSessionId}/content` | 上传完整文件，推荐 raw bytes     |
| Resource  | GET    | `/api/resources/{resourceId}`                              | 获取资源元数据                   |
| Resource  | GET    | `/api/resources/{resourceId}/content`                      | 公开小文件内容读取，不要求 Range |
| Record    | PUT    | `/api/tutorials/{tutorialId}/progress`                     | 更新学习进度                     |
| Record    | POST   | `/api/tutorials/{tutorialId}/favorite`                     | 收藏教程                         |
| Record    | DELETE | `/api/tutorials/{tutorialId}/favorite`                     | 取消收藏                         |
| Comment   | GET    | `/api/comments`                                            | 评论列表                         |
| Comment   | POST   | `/api/comments`                                            | 发布评论                         |
| Community | GET    | `/api/communities`                                         | 社区列表                         |
| Community | GET    | `/api/communities/{communityId}/tutorials`                 | 社区教程列表                     |

### 0.4 MVP-B：增强联调接口

> 有时间则实现；允许使用 seed/dev profile 的简化真实数据；不做时应返回 501 或不暴露接口，不能返回假成功。

| 模块      | 方法     | 路径                                    | 说明                                                  |
| --------- | -------- | --------------------------------------- | ----------------------------------------------------- |
| Tutorial  | GET      | `/api/tutorials/{tutorialId}/workspace` | 工作台聚合数据，可先返回简化结构                      |
| Tutorial  | PUT      | `/api/tutorials/{tutorialId}/steps`     | 保存简化步骤和 Markdown 内容                          |
| Tutorial  | POST     | `/api/tutorials/{tutorialId}/publish`   | 最小发布状态切换                                      |
| Creator   | GET      | `/api/creator/tutorials`                | 我的投稿 / 创作者教程列表                             |
| Resource  | GET      | `/api/resources/{resourceId}/content`   | 增强内容读取：Range、大文件流式代理、私有资源访问控制 |
| Resource  | DELETE   | `/api/resources/{resourceId}`           | 删除资源，可先做软删除                                |
| Record    | GET      | `/api/users/me/continue-learning`       | 继续学习列表，可先聚合最近若干条                      |
| Comment   | DELETE   | `/api/comments/{commentId}`             | 删除评论                                              |
| Comment   | GET/POST | `/api/comments`                         | 支持 `targetType=STEP` 或时间戳评论的简化版           |
| User      | PUT      | `/api/users/me/profile`                 | 修改资料                                              |
| User      | PUT      | `/api/users/me/preferences`             | 修改偏好设置                                          |
| Community | GET      | `/api/communities/{communityId}`        | 社区详情                                              |
| Search    | GET      | `/api/search`                           | 全局搜索简化版；复杂 step/code 搜索可留到 P3 保留     |

### 0.5 P3 设计保留接口

> 用于详细设计、类图、ER 图、SOLID 检查和后续迭代。代码中提前暴露时应返回 501，不作为当前联调承诺。

| 模块                 | 接口范围                                                                                                                                                                       | 说明                                           |
| -------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ---------------------------------------------- |
| Resource             | `PUT /api/resources/upload-sessions/{id}/parts/{partNumber}`、`GET /api/resources/upload-sessions/{id}`、`POST /api/resources/upload-sessions/{id}/complete`                   | 完整分片上传、断点续传、完成分片               |
| Video/Media          | `POST /api/videos`、`POST /api/videos/{videoId}/transcode`、`GET /api/media/tasks/{taskId}`、`GET /api/videos/{videoId}/playback`、`GET /api/videos/{videoId}/playback/{path}` | 视频元数据、转码任务、播放信息、HLS 子资源代理 |
| Record/Notes/History | `PUT /api/notes/tutorials/{tutorialId}/steps/{stepId}`、`GET /api/users/me/notes`、`GET /api/users/me/history`                                                                 | Step 笔记、全局笔记聚合、历史记录              |
| Community/Creator    | `GET /api/communities/{communityId}/stuck-steps`、`GET /api/creator/dashboard`、`GET /api/tutorials/{tutorialId}/analytics`、`GET /api/tutorials/{tutorialId}/steps/analytics` | 求助广场、创作者看板、教程和步骤统计           |

### 0.6 Future 扩展

以下能力保留方向，但当前阶段不承诺实现：

1. `DELETE /api/users/me` 账号注销与资源匿名化。
2. 第三方账号绑定与解绑。
3. 他人主页的公开收藏、关注、粉丝完整系统。
4. 教程评分体系、反作弊与评分聚合。
5. AI 锚点识别、字幕语义分析、自动章节切分。
6. 复杂推荐流、社区治理和创作者增长分析。

---

## 1. 设计依据与范围

### 1.1 本项目业务边界说明

P3 模板中“发布需求 / 浏览需求列表 / 接单 / 查看订单详情 / 提交评价”等表述主要面向课程通用示例中的“学生订单平台”。Meow 项目实际定位为 **教程学习与创作平台**，核心业务不是订单交易，也不引入接单、订单、履约等冗余概念。

因此，本 API 文档不强行设计“需求-接单-订单”链路，而是围绕 Meow 的真实核心功能展开：

1. 用户认证与用户资料。
2. 教程浏览、搜索、详情与观看页聚合。
3. 创作者发布教程、上传视频/Markdown/封面等资源。
4. 视频元数据、时间轴映射、转码任务与播放信息。
5. 学习进度、继续学习、收藏、历史、笔记。
6. 评论与互动。
7. 社区列表与社区内教程浏览。
8. 资源上传、下载与播放统一经由 API 主服务代理到 OSS。

### 1.2 对 P3 模板接口要求的项目化解释

| P3 模板项              | Meow 中的处理方式                                              | 是否纳入本文档                              |
| ---------------------- | -------------------------------------------------------------- | ------------------------------------------- |
| 用户注册 / 登录        | 登录注册页 Auth API                                            | 是，MVP-A                                   |
| 发布需求               | 对 Meow 来说等价于“发布教程内容”或“创作者提交教程草稿并发布”   | 是，使用 Tutorial/Creator API               |
| 浏览需求列表（含筛选） | 对 Meow 来说等价于“浏览教程列表 / 社区教程列表 / 搜索结果列表” | 是，使用 Tutorial/Search API                |
| 接单                   | 教程平台无订单接单业务，避免强行引入冗余模块                   | 不适用，文档中说明原因                      |
| 查看订单详情           | 教程平台无订单实体，核心详情页是“教程详情 / 观看页聚合详情”    | 使用 Tutorial Detail / Workspace 替代       |
| 提交评价               | 对 Meow 来说等价于评论、Step 精确评论，后续也可扩展教程评分    | 是，Comment 为 MVP-A；Rating 为 Future 扩展 |

### 1.3 架构约束

本 API 设计遵循 P2 中“前端 → API 主服务 → 业务模块 / 数据访问网关 / credential / OSS / Media”的方向：

1. 前端所有 HTTP 请求统一访问 `/api/**`。
2. 前端不直接调用 `/file/{bucket}/{key}` 等 OSS 底层接口。
3. API 主服务负责鉴权、参数校验、资源归属校验、业务记录创建与权限判断。
4. API 主服务通过内部 `OssClient` 或同进程 `StorageService` 与 OSS 模块通信。
5. API 主服务通过内部 `MediaClient` 与 Media 服务通信。
6. API 主服务在资源上传场景中通过内部 `CredentialService` 签发短期资源访问凭据。
7. 复合查询通过数据访问网关完成，不允许业务模块随意跨库 join。
8. OSS 只承担对象存储能力，不保存教程、评论、学习记录等业务语义。
9. credential 只持有签发私钥并生成资源访问凭据，不访问业务库，不判断业务权限，不接管用户登录。

当前 P3 API 设计采用“前端统一访问 API 主服务”的契约，资源上传、下载与播放也通过 `/api/resources/**` 暴露。该方案优先保证接口统一、权限集中和前后端联调简单。后续若视频、大文件或 HLS 分片压力增大，可在不改变前端业务语义的前提下，将 `/api/resources/**` 背后的文件流转发优化为 Nginx 内部转发、`X-Accel-Redirect` 或 OSS 数据面直连。若启用 OSS 数据面直连，前端只能使用 API 主服务签发并返回的短期资源凭据，不能获得长期 bucket/key 权限或任何私钥材料。

---

## 2. 通用约定

### 2.1 Base URL

```text
http://localhost:8080
```

> 注意,所有接口路劲以`\api`开头
> 当前阶段暂不强制 URL 版本号。若后续接口出现破坏性变更，可迁移为：

```text
/api/v1/...
```

### 2.2 数据格式

普通 JSON 接口：

```http
Content-Type: application/json
Accept: application/json
```

资源上传接口推荐 raw bytes：

```http
PUT /api/resources/upload-sessions/{uploadSessionId}/content
Content-Type: image/png
Content-Length: 204800
```

> 视频上传使用相同接口语义，但大视频、Range 播放和分片上传不属于 MVP-A。

资源上传接口也可兼容 `multipart/form-data`，但不作为主推荐方式：

```http
Content-Type: multipart/form-data
```

资源下载接口：

```http
GET /api/resources/{resourceId}/content
Range: bytes=0-1048575
```

### 2.3 ApiResponse 与文件流例外

普通 JSON API 统一返回：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

文件流下载、视频播放和 Range 响应不包裹 `ApiResponse`，直接返回二进制流或文本播放列表：

```http
HTTP/1.1 206 Partial Content
Content-Type: video/mp4
Content-Range: bytes 0-1048575/734003200
Accept-Ranges: bytes
```

文件上传成功后仍返回 JSON `ApiResponse`。

### 2.4 认证方式

需要登录的接口使用：

```http
Authorization: Bearer <accessToken>
```

公开接口包括注册、登录、教程公开列表、教程公开详情、社区列表、公开资源读取等。涉及创建、修改、删除、上传、下载私有资源、进度记录、收藏、评论等接口必须认证。

资源相关安全机制分为三类：

1. 用户登录使用 `auth` 模块签发的 HS256 用户 JWT，通过 `Authorization: Bearer <accessToken>` 访问 API 主服务。
2. 上传 / Media 资源访问使用 credential 模块签发的短期资源凭据，由 API 主服务完成业务审查后内部签发。
3. 私有对象临时读取 URL 使用 OSS HMAC 读签名，仍由 `MEOW_STORAGE_TOKEN_SECRET` 管理，不进入 credential。

### 2.5 通用成功响应

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

| 字段    |                  类型 | 必填 | 说明                 |
| ------- | --------------------: | ---: | -------------------- |
| code    |               integer |   是 | 业务码。`0` 表示成功 |
| message |                string |   是 | 响应信息             |
| data    | object / array / null |   是 | 业务数据             |

### 2.6 通用失败响应

```json
{
  "code": 400,
  "message": "title: 不能为空",
  "data": null
}
```

前端处理建议：

1. 先按 HTTP 状态码处理大类错误，例如 401 登录失效、403 权限不足、404 资源不存在。
2. 再按 `code` 展示业务提示。
3. 表单校验错误直接展示 `message`。
4. 501 或 `code=5001` 表示接口预留但未实现，前端不应按成功流程处理。

### 2.7 分页结构

```json
{
  "items": [],
  "page": 1,
  "size": 20,
  "total": 135,
  "hasNext": true
}
```

| 参数 |    类型 | 必填 | 默认值 | 说明                 |
| ---- | ------: | ---: | -----: | -------------------- |
| page | integer |   否 |      1 | 页码，从 1 开始      |
| size | integer |   否 |     20 | 每页条数，范围 1-100 |

### 2.8 时间格式

统一使用 ISO-8601 字符串：

```text
2026-05-13T18:30:00+08:00
```

---

## 3. 错误码定义

### 3.1 已实现或当前后端已有错误码

| code | 名称                         | HTTP | 说明                   |
| ---: | ---------------------------- | ---: | ---------------------- |
|  400 | BAD_REQUEST                  |  400 | 请求参数错误           |
|  401 | UNAUTHORIZED                 |  401 | 未登录或登录已失效     |
|  403 | FORBIDDEN                    |  403 | 无权限访问             |
| 1001 | USERNAME_ALREADY_EXISTS      |  400 | 用户名已存在           |
| 1002 | EMAIL_ALREADY_EXISTS         |  400 | 邮箱已存在             |
| 1003 | USER_NOT_FOUND               |  404 | 用户不存在             |
| 1004 | ACCOUNT_OR_PASSWORD_ERROR    |  400 | 账号或密码错误         |
| 1005 | USER_STATUS_INVALID          |  403 | 当前用户状态不可用     |
| 1006 | ACCOUNT_LOCKED               |  403 | 账号已被临时锁定       |
| 1007 | TOKEN_INVALID                |  401 | Token 无效             |
| 1008 | TOKEN_EXPIRED                |  401 | Token 已过期           |
| 1009 | SESSION_INVALID              |  401 | 会话无效或已登出       |
| 1010 | AUTH_RECORD_NOT_FOUND        |  404 | 认证信息不存在         |
| 2001 | STORAGE_OBJECT_NOT_FOUND     |  404 | 文件不存在             |
| 2002 | STORAGE_UPLOAD_INIT_FAILED   |  500 | 初始化分片上传失败     |
| 2003 | STORAGE_UPLOAD_NOT_FOUND     |  404 | 上传任务不存在         |
| 2004 | STORAGE_PART_INVALID         |  400 | 分片编号无效           |
| 2005 | STORAGE_MULTIPART_INCOMPLETE |  400 | 分片上传不完整         |
| 2006 | STORAGE_SIZE_MISMATCH        |  400 | 文件总大小与声明不符   |
| 2007 | STORAGE_HASH_MISMATCH        |  400 | 文件哈希校验失败       |
| 2008 | STORAGE_PART_TOO_SMALL       |  400 | 分片大小未达到最小阈值 |
| 2500 | STORAGE_IO_ERROR             |  500 | 存储读写异常           |
| 5000 | INTERNAL_SERVER_ERROR        |  500 | 服务器内部异常         |

### 3.2 建议新增业务错误码

| code | 名称                          | HTTP | 说明                         |
| ---: | ----------------------------- | ---: | ---------------------------- |
| 3001 | TUTORIAL_NOT_FOUND            |  404 | 教程不存在                   |
| 3002 | TUTORIAL_STATUS_INVALID       |  400 | 教程状态不允许当前操作       |
| 3003 | TUTORIAL_PERMISSION_DENIED    |  403 | 无权修改该教程               |
| 3004 | STEP_NOT_FOUND                |  404 | 教程步骤不存在               |
| 3005 | COMMUNITY_NOT_FOUND           |  404 | 社区不存在                   |
| 3006 | TAG_NOT_FOUND                 |  404 | 标签不存在                   |
| 3101 | VIDEO_NOT_FOUND               |  404 | 视频元数据不存在             |
| 3102 | VIDEO_STATUS_INVALID          |  400 | 视频状态不允许当前操作       |
| 3103 | TIMELINE_MAPPING_INVALID      |  400 | 时间轴映射不合法             |
| 3201 | RESOURCE_NOT_FOUND            |  404 | 资源记录不存在               |
| 3202 | RESOURCE_PERMISSION_DENIED    |  403 | 无权访问该资源               |
| 3203 | RESOURCE_TYPE_INVALID         |  400 | 资源类型不合法               |
| 3204 | RESOURCE_SIZE_EXCEEDED        |  413 | 资源大小超过限制             |
| 3205 | UPLOAD_SESSION_NOT_FOUND      |  404 | 上传会话不存在               |
| 3206 | UPLOAD_SESSION_STATUS_INVALID |  400 | 上传会话状态不允许当前操作   |
| 3207 | RESOURCE_NOT_READY            |  409 | 资源尚未上传完成或仍在处理中 |
| 4101 | COMMENT_NOT_FOUND             |  404 | 评论不存在                   |
| 4102 | COMMENT_TARGET_INVALID        |  400 | 评论目标不合法               |
| 4103 | RATING_ALREADY_EXISTS         |  400 | 已提交过评分                 |
| 4201 | RECORD_NOT_FOUND              |  404 | 用户记录不存在               |
| 4202 | PROGRESS_STATUS_INVALID       |  400 | 学习进度状态不合法           |
| 4301 | FAVORITE_ALREADY_EXISTS       |  400 | 已收藏                       |
| 4302 | LIKE_ALREADY_EXISTS           |  400 | 已点赞                       |
| 4401 | NOTE_NOT_FOUND                |  404 | 笔记不存在                   |
| 4501 | FOLLOW_ALREADY_EXISTS         |  400 | 已关注                       |
| 6001 | MEDIA_TASK_NOT_FOUND          |  404 | 媒体任务不存在               |
| 6002 | MEDIA_TASK_STATUS_INVALID     |  400 | 媒体任务状态不允许当前操作   |
| 5001 | NOT_IMPLEMENTED               |  501 | 接口已预留，当前阶段尚未实现 |

---

## 4. Auth 与 User API

### 4.1 用户注册

实现状态：MVP-A

```http
POST /api/auth/register
```

认证：无需登录。

请求体：

```json
{
  "username": "demo_user",
  "nickname": "Demo",
  "email": "demo@example.com",
  "password": "123456"
}
```

| 字段     | 类型   | 必填 | 约束            | 说明                                   |
| -------- | ------ | ---: | --------------- | -------------------------------------- |
| username | string |   是 | 4-50            | 用户名，唯一                           |
| nickname | string |   是 | 2-50            | 昵称                                   |
| email    | string |   是 | email，最长 100 | 邮箱，唯一                             |
| password | string |   是 | 6-20            | 明文密码，仅用于传输；后端必须哈希存储 |

成功响应：

```json
{
  "code": 0,
  "message": "注册成功",
  "data": null
}
```

可能错误：`BAD_REQUEST`、`USERNAME_ALREADY_EXISTS`、`EMAIL_ALREADY_EXISTS`。

### 4.2 用户登录

实现状态：MVP-A

```http
POST /api/auth/login
```

认证：无需登录。

请求体：

```json
{
  "account": "demo_user",
  "password": "123456"
}
```

| 字段     | 类型   | 必填 | 约束     | 说明         |
| -------- | ------ | ---: | -------- | ------------ |
| account  | string |   是 | 最长 100 | 用户名或邮箱 |
| password | string |   是 | 6-20     | 密码         |

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "accessToken": "...",
    "refreshToken": "...",
    "tokenType": "Bearer",
    "expiresIn": 1800,
    "user": {
      "id": 1,
      "username": "demo_user",
      "nickname": "Demo",
      "email": "demo@example.com",
      "avatarUrl": null,
      "role": "USER",
      "status": "ACTIVE",
      "level": 1,
      "createdAt": "2026-05-13T18:30:00+08:00"
    }
  }
}
```

可能错误：`ACCOUNT_OR_PASSWORD_ERROR`、`USER_STATUS_INVALID`、`ACCOUNT_LOCKED`。

### 4.3 刷新 Token

实现状态：MVP-A

```http
POST /api/auth/refresh
```

请求体：

```json
{
  "refreshToken": "..."
}
```

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "accessToken": "...",
    "tokenType": "Bearer",
    "expiresIn": 1800
  }
}
```

可能错误：`TOKEN_INVALID`、`TOKEN_EXPIRED`、`SESSION_INVALID`。

### 4.4 登出

实现状态：MVP-A

```http
POST /api/auth/logout
```

请求体：

```json
{
  "refreshToken": "..."
}
```

成功响应：

```json
{
  "code": 0,
  "message": "登出成功",
  "data": null
}
```

可能错误：`SESSION_INVALID`、`TOKEN_INVALID`。

### 4.5 获取当前用户信息

实现状态：MVP-A

```http
GET /api/users/me
```

认证：需要登录。

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 1,
    "username": "demo_user",
    "nickname": "Demo",
    "email": "demo@example.com",
    "avatarUrl": "/api/resources/9001/content",
    "bio": "喜欢底层系统与机器人控制",
    "role": "USER",
    "status": "ACTIVE",
    "level": 1,
    "createdAt": "2026-05-13T18:30:00+08:00"
  }
}
```

> MVP-A 阶段，`avatarUrl` 仅要求支持公开小图片资源读取；完整 Range 下载、大文件播放和私有资源读取属于 MVP-B。

### 4.6 修改个人资料

实现状态：MVP-B

```http
PUT /api/users/me/profile
```

请求体：

```json
{
  "nickname": "Demo",
  "avatarResourceId": 9001,
  "bio": "喜欢底层系统与机器人控制"
}
```

### 4.7 修改偏好设置

实现状态：MVP-B

```http
PUT /api/users/me/preferences
```

请求体：

```json
{
  "defaultViewMode": "FOLLOW",
  "messageDoNotDisturb": true
}
```

| 字段                | 类型    | 必填 | 说明                                                         |
| ------------------- | ------- | ---: | ------------------------------------------------------------ |
| defaultViewMode     | enum    |   否 | 默认光谱模式：`IMMERSIVE`、`FOLLOW`、`PRACTICE`、`CHECKLIST` |
| messageDoNotDisturb | boolean |   否 | 消息免打扰                                                   |

### 4.8 我的收藏、历史、投稿与笔记聚合

实现状态：MVP-B / P3 设计保留（收藏、投稿可简化；历史、笔记聚合保留）

```http
GET /api/users/me/favorites
GET /api/users/me/history
GET /api/users/me/tutorials
GET /api/users/me/notes?keyword=&tag=&tutorialId=
```

说明：这些接口用于个人中心聚合页。MVP 阶段可以先只实现收藏写入和继续学习列表，不强制实现完整个人中心聚合。

### 4.9 注销账号

实现状态：Future 扩展

```http
DELETE /api/users/me
```

说明：涉及数据保留、资源归属、评论匿名化、合规处理和二次确认，当前不作为 MVP。

### 4.10 他人主页

实现状态：P3 设计保留 / Future 扩展

```http
GET    /api/users/{userId}/public-profile
GET    /api/users/{userId}/tutorials
GET    /api/users/{userId}/public-favorites
GET    /api/users/{userId}/followers
GET    /api/users/{userId}/following
POST   /api/users/{userId}/follow
DELETE /api/users/{userId}/follow
```

说明：公开资料、公开收藏和 Ta 的贡献属于他人主页核心展示；关注/粉丝系统可作为后续扩展。

---

## 5. Tutorial、Search 与 Community API

### 5.1 浏览教程列表

实现状态：MVP-A

```http
GET /api/tutorials
```

认证：可匿名访问；登录后可返回用户相关状态，例如是否收藏、是否点赞、学习进度摘要。

查询参数：

| 参数        | 类型    | 必填 | 默认值        | 说明                                                         |
| ----------- | ------- | ---: | ------------- | ------------------------------------------------------------ |
| keyword     | string  |   否 | null          | 标题、摘要关键词                                             |
| communityId | long    |   否 | null          | 社区 ID                                                      |
| tagIds      | string  |   否 | null          | 标签 ID 列表，逗号分隔                                       |
| difficulty  | enum    |   否 | null          | `BEGINNER`、`INTERMEDIATE`、`ADVANCED`                       |
| sort        | enum    |   否 | `RECOMMENDED` | `RECOMMENDED`、`LATEST`、`MOST_PRACTICED`、`COMPLETION_RATE` |
| page        | integer |   否 | 1             | 页码                                                         |
| size        | integer |   否 | 20            | 每页条数                                                     |

数据来源：

- content DB：tutorial、tag、community、video metadata 摘要。
- record DB：用户收藏、学习进度、完赛率聚合。
- identity DB：作者公开资料。
- resource module：封面资源 URL。

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "id": 101,
        "title": "用 Kotlin 实现一个迷你解释器",
        "summary": "从词法分析到求值器的完整教程",
        "coverUrl": "/api/resources/9001/content",
        "author": { "id": 1, "nickname": "Demo" },
        "community": { "id": 10, "name": "编程语言" },
        "difficulty": "INTERMEDIATE",
        "stepCount": 12,
        "durationSeconds": 3600,
        "practiceCount": 238,
        "completionRate": 0.64,
        "viewerState": {
          "favorite": true,
          "progressPercent": 0.42,
          "currentStepId": 1006
        }
      }
    ],
    "page": 1,
    "size": 20,
    "total": 135,
    "hasNext": true
  }
}
```

> MVP-A 阶段，`coverUrl` 仅要求支持公开小图片资源读取；完整 Range 下载、大文件播放和私有资源读取属于 MVP-B。

### 5.2 全局搜索

实现状态：MVP-B / P3 设计保留（简化关键词搜索可做 MVP-B，Step/Code/Text 细粒度搜索保留）

```http
GET /api/search
```

说明：页面清单要求全局搜索支持搜教程、搜步骤、搜代码和报错信息。MVP 可以先通过 `/api/tutorials?keyword=...` 提供基础教程搜索；完整搜索接口作为 P3 设计保留。

查询参数：

| 参数        | 类型    | 必填 | 默认值      | 说明                                     |
| ----------- | ------- | ---: | ----------- | ---------------------------------------- |
| q           | string  |   是 | -           | 搜索关键词                               |
| scope       | enum    |   否 | `ALL`       | `ALL`、`TUTORIAL`、`STEP`、`CODE`        |
| communityId | long    |   否 | null        | 社区过滤                                 |
| difficulty  | enum    |   否 | null        | 难度过滤                                 |
| tagIds      | string  |   否 | null        | 标签过滤                                 |
| sort        | enum    |   否 | `RELEVANCE` | `RELEVANCE`、`LATEST`、`COMPLETION_RATE` |
| page        | integer |   否 | 1           | 页码                                     |
| size        | integer |   否 | 20          | 每页条数                                 |

成功响应片段：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "resultType": "STEP",
        "tutorialId": 101,
        "tutorialTitle": "用 Kotlin 实现一个迷你解释器",
        "stepId": 1006,
        "stepTitle": "实现 parseList",
        "timeMs": 312000,
        "matchedField": "CODE",
        "snippet": "fun parseList(): LList { ... }",
        "jump": {
          "route": "TutorialWorkspace",
          "params": {
            "tutorialId": 101,
            "stepId": 1006,
            "timeMs": 312000
          }
        }
      }
    ],
    "page": 1,
    "size": 20,
    "total": 8,
    "hasNext": false
  }
}
```

### 5.3 查看教程详情

实现状态：MVP-A

```http
GET /api/tutorials/{tutorialId}
```

认证：可匿名访问；登录后附带 `viewerState`。

路径参数：

| 参数       | 类型 | 必填 | 说明    |
| ---------- | ---- | ---: | ------- |
| tutorialId | long |   是 | 教程 ID |

数据来源：

- content DB：tutorial、steps、tags、community、video metadata。
- record DB：学习人数、收藏状态、点赞状态、当前用户进度。
- identity DB：作者公开资料。
- resource module：封面、预览视频或附件 URL。

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 101,
    "title": "用 Kotlin 实现一个迷你解释器",
    "summary": "从词法分析到求值器的完整教程",
    "descriptionMarkdown": "# 课程介绍...",
    "coverUrl": "/api/resources/9001/content",
    "author": {
      "id": 1,
      "nickname": "Demo",
      "avatarUrl": "/api/resources/801/content"
    },
    "community": { "id": 10, "name": "编程语言" },
    "tags": ["Kotlin", "Interpreter"],
    "difficulty": "INTERMEDIATE",
    "status": "PUBLISHED",
    "stepCount": 12,
    "durationSeconds": 3600,
    "stepsPreview": [
      { "id": 1001, "orderIndex": 1, "title": "项目初始化" },
      { "id": 1002, "orderIndex": 2, "title": "词法分析" }
    ],
    "viewerState": {
      "favorite": false,
      "liked": false,
      "progressPercent": 0.0,
      "currentStepId": null
    }
  }
}
```

可能错误：`TUTORIAL_NOT_FOUND`。

> MVP-A 阶段，`coverUrl` 和作者 `avatarUrl` 仅要求支持公开小图片资源读取；完整 Range 下载、大文件播放和私有资源读取属于 MVP-B。

### 5.4 获取教程执行工作台聚合数据

实现状态：MVP-B

```http
GET /api/tutorials/{tutorialId}/workspace
```

认证：可匿名访问公开教程；登录后返回个人进度、笔记、收藏等状态。

查询参数：

| 参数     | 类型 | 必填 | 默认值   | 说明                                           |
| -------- | ---- | ---: | -------- | ---------------------------------------------- |
| stepId   | long |   否 | null     | 指定跳转到某一步                               |
| viewMode | enum |   否 | 用户偏好 | `IMMERSIVE`、`FOLLOW`、`PRACTICE`、`CHECKLIST` |

数据来源：

- content DB：tutorial、steps、markdown blocks、video metadata、anchors、subtitle segments。
- record DB：progress、notes、favorite/like state、stuck state。
- identity DB：author profile。
- resource module：poster、video playback URL、markdown 附件、代码资源 URL。

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorial": {
      "id": 101,
      "title": "用 Kotlin 实现一个迷你解释器",
      "author": { "id": 1, "nickname": "Demo" }
    },
    "viewerState": {
      "viewMode": "FOLLOW",
      "favorite": true,
      "liked": false,
      "progressPercent": 0.42,
      "currentStepId": 1006
    },
    "video": {
      "id": 501,
      "status": "READY",
      "playbackUrl": "/api/resources/9100/content",
      "durationMs": 3600000
    },
    "steps": [
      {
        "id": 1006,
        "orderIndex": 6,
        "title": "实现 parseList",
        "startMs": 312000,
        "endMs": 430000,
        "status": "IN_PROGRESS",
        "note": "这里要注意递归终止条件",
        "contentBlocks": [
          { "type": "MARKDOWN", "content": "## 实现 parseList..." },
          {
            "type": "CODE",
            "language": "kotlin",
            "content": "fun parseList() { ... }"
          }
        ]
      }
    ]
  }
}
```

### 5.5 社区列表

实现状态：MVP-A

```http
GET /api/communities
```

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": [
    {
      "id": 10,
      "name": "底层系统",
      "description": "操作系统、编译器、网络协议等",
      "tutorialCount": 38,
      "followerCount": 1200,
      "hotScore": 98.6
    }
  ]
}
```

### 5.6 社区详情

实现状态：MVP-B

```http
GET /api/communities/{communityId}
```

返回社区简介、社区规范、活跃贡献者、版主、统计信息等。

### 5.7 社区下教程列表

实现状态：MVP-A

```http
GET /api/communities/{communityId}/tutorials
```

查询参数：同 `/api/tutorials`，但 communityId 固定来自路径。

### 5.8 社区求助广场：卡住步骤聚合

实现状态：P3 设计保留

```http
GET /api/communities/{communityId}/stuck-steps
```

说明：该接口只做“卡住 Step 聚合展示”，不是订单/接单业务。

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "tutorialId": 101,
        "tutorialTitle": "用 Kotlin 实现一个迷你解释器",
        "stepId": 1006,
        "stepTitle": "配置数据库",
        "stuckCount": 18,
        "latestHelpRequestAt": "2026-05-13T18:30:00+08:00"
      }
    ],
    "page": 1,
    "size": 20,
    "total": 1,
    "hasNext": false
  }
}
```

---

## 6. Creator Studio 与 Tutorial Authoring API

### 6.1 创建教程草稿

实现状态：MVP-A

```http
POST /api/tutorials
```

认证：需要登录。

请求体：

```json
{
  "title": "用 Kotlin 实现一个迷你解释器",
  "summary": "从词法分析到求值器的完整教程",
  "communityId": 10,
  "difficulty": "INTERMEDIATE"
}
```

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 101,
    "status": "DRAFT"
  }
}
```

### 6.2 更新教程基础信息

实现状态：MVP-A

```http
PUT /api/tutorials/{tutorialId}
```

请求体：

```json
{
  "title": "用 Kotlin 实现一个迷你解释器",
  "summary": "从词法分析到求值器的完整教程",
  "coverResourceId": 9001,
  "communityId": 10,
  "difficulty": "INTERMEDIATE",
  "tagIds": [1, 2, 3]
}
```

可能错误：`TUTORIAL_NOT_FOUND`、`TUTORIAL_PERMISSION_DENIED`、`COMMUNITY_NOT_FOUND`、`TAG_NOT_FOUND`。

### 6.3 保存教程步骤与 Markdown 内容

实现状态：MVP-B（可先保存 title/order/markdown 的简化结构）

```http
PUT /api/tutorials/{tutorialId}/steps
```

请求体：

```json
{
  "steps": [
    {
      "clientId": "step-1",
      "title": "项目初始化",
      "orderIndex": 1,
      "markdown": "## 项目初始化\n...",
      "startMs": 0,
      "endMs": 120000,
      "codeBlocks": [
        {
          "language": "bash",
          "content": "mkdir meow-demo"
        }
      ]
    }
  ]
}
```

说明：完整版本需要支持 Markdown 解析出的结构化步骤、时间轴拖拽映射、代码块、图片等内容块。MVP 可先保存步骤标题、顺序、Markdown 文本和时间段。

### 6.4 发布教程

实现状态：MVP-B（可先做最小状态切换）

```http
POST /api/tutorials/{tutorialId}/publish
```

请求体：

```json
{
  "visibility": "PUBLIC"
}
```

发布校验建议：

1. 标题、摘要、社区、难度不能为空。
2. 至少包含一个 Step。
3. 若是视频教程，必须绑定 READY 或 PROCESSING 状态可接受的视频资源。
4. 封面可选，但建议存在。

### 6.5 删除教程

实现状态：P3 设计保留

```http
DELETE /api/tutorials/{tutorialId}
```

说明：软删除优先。删除后不直接删除 OSS 对象，可通过资源引用计数或后台清理处理。

### 6.6 我的投稿/创作者教程列表

实现状态: MVP-B

```http
GET /api/creator/tutorials
```

### 6.7 创作者数据看板

实现状态：P3 设计保留

```http
GET /api/creator/dashboard
GET /api/tutorials/{tutorialId}/analytics
GET /api/tutorials/{tutorialId}/steps/analytics
```

说明：页面清单中创作中心包含播放量、跟练率、步骤完播率、易卡住节点分析。这些接口的数据主要来自用户记录库的聚合统计，MVP 不强制实现。

---

## 7. Resource API：所有 OSS 流量经由 API 主服务

### 7.1 设计说明

实现状态：MVP-A 负责上传会话、单文件上传、资源元数据与公开小文件读取；MVP-B 负责 Range 下载、大文件流式代理、私有资源访问控制与删除；分片上传、断点续传与 HLS 为 P3 设计保留

Resource API 是 API 主服务包装 OSS 的关键边界。

#### 7.1.1 Credential 与资源上传边界

credential 是后端内部资源凭据签发模块，不直接向前端暴露业务 API。前端申请上传资源时，仍然请求 API 主服务的 Resource API。API 主服务负责用户身份校验、业务权限判断、资源用途检查、bucket/key 生成和上传会话创建。只有在业务判断通过后，API 主服务才调用 credential 签发短期上传凭据。

credential 持有受解密口令保护的私钥，负责生成带有 `action`、`bucket`、`key`、`subject`、`purpose`、`audience`、`expires` 等声明的 RS256 令牌。OSS 不持有私钥，只通过 JWKS 公钥验签，并检查令牌中的资源范围是否与当前请求匹配。

私有对象读取的 `expires + sign` 临时读 URL 不进入 credential，仍由 OSS 使用 HMAC 读签名机制处理。

资源相关的三套安全机制必须分清：

1. 用户登录：`auth` 模块签发 HS256 用户 JWT。
2. 上传 / Media 访问凭据：API 主服务审查业务权限后调用 credential 签发 RS256 资源凭据。
3. private 读 URL：OSS 使用 `MEOW_STORAGE_TOKEN_SECRET` 做 HMAC 读签名。

核心约束：

1. `resourceId` 是 API 主服务中的业务资源 ID。
2. `bucket/key` 是 OSS 内部对象定位信息。
3. 前端只能看到 `resourceId` 和 `/api/resources/{resourceId}/content`。
4. `bucket/key` 不作为前端契约的一部分，不应暴露给前端长期依赖。
5. API 主服务负责生成 objectKey、判断资源归属、维护 resource 表、调用 credential 签发上传凭据，并调用 OSS 上传/读取/删除对象。
6. credential 持有私钥并签发上传凭据；OSS 不持有私钥。
7. OSS 只持有 JWKS 公钥，用于验证上传凭据，并检查 issuer、audience、signature、expiration、`action`、`bucket`、`key` 等范围。
8. OSS 保存对象元数据与物理文件，不保存教程、视频、评论等业务关系。

资源状态枚举：

| 状态           | 说明                                  |
| -------------- | ------------------------------------- |
| PENDING_UPLOAD | 已创建业务资源记录，等待上传          |
| UPLOADING      | 上传中                                |
| READY          | 文件已可用                            |
| PROCESSING     | 文件可用但正在被 Media 处理，例如转码 |
| FAILED         | 上传或处理失败                        |
| DELETED        | 已删除                                |

> `PROCESSING` 主要用于 Media 转码、HLS 生成等后续阶段；MVP-A/MVP-B 可暂不产生该状态。

上传会话状态枚举：

| 状态       | 说明                   |
| ---------- | ---------------------- |
| CREATED    | 已创建上传会话         |
| UPLOADING  | 上传中                 |
| COMPLETING | 正在完成校验与资源入库 |
| READY      | 上传完成，资源可用     |
| FAILED     | 上传失败               |
| EXPIRED    | 会话过期               |
| CANCELLED  | 用户取消               |

### 7.2 创建资源上传会话

实现状态：MVP-A

```http
POST /api/resources/upload-sessions
```

认证：需要登录。

请求体：

```json
{
  "resourceType": "IMAGE",
  "fileName": "cover.png",
  "contentType": "image/png",
  "size": 204800,
  "sha256": "optional-full-file-sha256",
  "visibility": "PUBLIC",
  "ownerType": "TUTORIAL",
  "ownerId": 101
}
```

| 字段         | 类型   | 必填 | 说明                                                                  |
| ------------ | ------ | ---: | --------------------------------------------------------------------- |
| resourceType | enum   |   是 | `VIDEO`、`IMAGE`、`MARKDOWN`、`ATTACHMENT`、`HLS_SEGMENT`、`SUBTITLE` |
| fileName     | string |   是 | 原始文件名，仅展示和推断类型使用                                      |
| contentType  | string |   是 | MIME 类型                                                             |
| size         | long   |   是 | 文件大小，字节                                                        |
| sha256       | string |   否 | 完整文件 SHA-256；可用于后端校验或秒传                                |
| visibility   | enum   |   是 | `PUBLIC`、`PRIVATE`                                                   |
| ownerType    | enum   |   否 | `TUTORIAL`、`VIDEO`、`USER_AVATAR` 等                                 |
| ownerId      | long   |   否 | 业务归属 ID                                                           |

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "uploadSessionId": "us_01HX...",
    "resourceId": 9001,
    "status": "CREATED",
    "uploadMode": "SINGLE",
    "contentUploadUrl": "/api/resources/upload-sessions/us_01HX/content",
    "credential": "...",
    "credentialExpiresAt": "2026-05-13T19:00:00+08:00",
    "expiresAt": "2026-05-13T19:00:00+08:00"
  }
}
```

说明：如果文件超过单次上传阈值，后端可返回 `uploadMode = MULTIPART`，并附带分片大小建议。`credential` 是 credential 模块签发的短期资源凭据，用于授权本次会话对应的精确 `bucket/key` 上传范围。若历史字段仍命名为 `writeToken`，其本质也应说明为 credential 签发的短期资源凭据，不表示 OSS 持有私钥或负责签发。

> 注意：`VIDEO` 类型保留在枚举中，但大视频上传、Range 播放和分片上传不属于 MVP-A。MVP-A 阶段上传建议以 `IMAGE`、`MARKDOWN`、`ATTACHMENT` 等中小文件为主。

### 7.3 上传完整文件

实现状态：MVP-A

```http
PUT /api/resources/upload-sessions/{uploadSessionId}/content
```

认证：需要登录。

推荐请求：raw bytes。

```http
PUT /api/resources/upload-sessions/us_01HX/content
Content-Type: image/png
Content-Length: 204800
Authorization: Bearer <accessToken>
X-Resource-Credential: <credential>
```

请求体：文件二进制内容。

兼容请求：`multipart/form-data`，字段名 `file`。但后端代理 OSS 时，推荐 raw body，避免 multipart 边界解析与重复缓冲。

上传凭据说明：

1. `X-Resource-Credential` 携带上传会话创建时返回的 `credential`。
2. 若当前实现仍使用 `X-Write-Token`，该值本质上也是 credential 签发的短期资源凭据。
3. API 主服务可以代理上传并在内部向 OSS 传递该凭据；若后续改为 OSS 数据面直连，前端也只能携带该短期凭据上传。
4. OSS 收到上传请求后只使用 JWKS 公钥验签，并检查 issuer、audience、signature、expiration、`action`、`bucket`、`key` 与当前请求匹配。

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "resourceId": 9001,
    "status": "READY",
    "contentUrl": "/api/resources/9001/content",
    "size": 204800,
    "sha256": "..."
  }
}
```

可能错误：`UPLOAD_SESSION_NOT_FOUND`、`UPLOAD_SESSION_STATUS_INVALID`、`RESOURCE_SIZE_EXCEEDED`、`STORAGE_HASH_MISMATCH`、`STORAGE_IO_ERROR`。

> 注意：成功响应中的 `contentUrl` 字段指向内容下载接口。MVP-A 阶段支持公开小文件的简化流式读取（如头像、封面）；完整 Range 下载、大文件播放和私有资源读取属于 MVP-B。

### 7.4 上传分片

实现状态：P3 设计保留

```http
PUT /api/resources/upload-sessions/{uploadSessionId}/parts/{partNumber}
```

认证：需要登录。

请求体：raw bytes。

说明：该接口代理 OSS multipart 上传能力，但前端不需要知道 OSS 的 `uploadId`、bucket 和 key。

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "partNumber": 1,
    "size": 104857600,
    "partHash": "..."
  }
}
```

### 7.5 查询上传会话与已上传分片

实现状态：P3 设计保留

```http
GET /api/resources/upload-sessions/{uploadSessionId}
```

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "uploadSessionId": "us_01HX...",
    "resourceId": 9001,
    "status": "UPLOADING",
    "uploadMode": "MULTIPART",
    "totalSize": 2147483648,
    "partSize": 104857600,
    "totalParts": 21,
    "uploadedParts": [{ "partNumber": 1, "size": 104857600, "partHash": "..." }]
  }
}
```

### 7.6 完成分片上传

实现状态：P3 设计保留

```http
POST /api/resources/upload-sessions/{uploadSessionId}/complete
```

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "resourceId": 9001,
    "status": "READY",
    "contentUrl": "/api/resources/9001/content"
  }
}
```

### 7.7 获取资源元数据

实现状态：MVP-A

```http
GET /api/resources/{resourceId}
```

认证：公开资源可匿名访问；私有资源必须登录且有权限。

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 9001,
    "resourceType": "VIDEO",
    "fileName": "demo.mp4",
    "contentType": "video/mp4",
    "size": 734003200,
    "status": "READY",
    "visibility": "PRIVATE",
    "contentUrl": "/api/resources/9001/content",
    "createdAt": "2026-05-13T18:30:00+08:00"
  }
}
```

> 注意：响应中的 `contentUrl` 字段指向内容下载接口。MVP-A 阶段支持公开小文件的简化流式读取（见 7.8）；完整 Range 下载、大文件播放和私有资源读取属于 MVP-B。

### 7.8 下载或播放资源内容

实现状态：MVP-A 支持公开小文件简化读取；MVP-B 支持 Range、大文件流式代理和私有资源访问控制

```http
GET /api/resources/{resourceId}/content
```

请求头：

| Header        |         必填 | 说明                                |
| ------------- | -----------: | ----------------------------------- |
| Authorization | 私有资源需要 | Bearer Token                        |
| Range         |           否 | `bytes=start-end`，用于视频拖拽播放 |

成功响应不包 `ApiResponse`。

```http
HTTP/1.1 206 Partial Content
Content-Type: video/mp4
Content-Length: 1048576
Content-Range: bytes 0-1048575/734003200
Accept-Ranges: bytes
```

MVP-A 要求（公开小文件读取）：

1. 公开资源可通过该接口简化流式读取，不要求 `Range` 支持。
2. 适用于头像、封面、Markdown 附件等中小文件。
3. 公开资源应限制路径穿越和异常 content type。

MVP-B 增强（Range、大文件、私有读取）：

1. API 主服务必须流式代理 OSS，不允许把完整文件读入内存。
2. 支持 `Range`，避免视频拖拽时重新传输整个文件。
3. 私有资源必须校验当前用户对业务资源的访问权限。

### 7.9 删除资源

实现状态：MVP-B

```http
DELETE /api/resources/{resourceId}
```

认证：需要登录，且必须是资源所有者或管理员。

说明：删除业务资源记录，并由 API 主服务通知 OSS 删除底层对象。若资源仍被多个业务对象引用，可先软删除或引用计数递减。

---

## 8. Video 与 Media API

### 8.1 创建视频元数据

实现状态：MVP-B / P3 设计保留（仅 resourceId 绑定的简化视频元数据可做 MVP-B；完整视频模型保留）

```http
POST /api/videos
```

请求体：

```json
{
  "tutorialId": 101,
  "sourceResourceId": 9001,
  "title": "主视频",
  "durationMs": 3600000
}
```

### 8.2 提交转码任务

实现状态：P3 设计保留

```http
POST /api/videos/{videoId}/transcode
```

请求体：

```json
{
  "profile": "HLS_720P",
  "generateThumbnail": true,
  "generateSubtitles": false
}
```

说明：当前可以使用 `StubMediaClient` 返回任务记录，不必真正调用 FFmpeg。

### 8.3 查询转码任务状态

实现状态：P3 设计保留

```http
GET /api/media/tasks/{taskId}
```

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "taskId": 7001,
    "status": "RUNNING",
    "progress": 0.42,
    "message": "Transcoding segment 12/30"
  }
}
```

### 8.4 获取视频播放信息

实现状态：P3 设计保留

```http
GET /api/videos/{videoId}/playback
```

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "videoId": 501,
    "status": "READY",
    "playbackType": "MP4",
    "durationMs": 3600000,
    "url": "/api/resources/9100/content",
    "posterUrl": "/api/resources/9101/content"
  }
}
```

### 8.5 HLS 子资源代理

实现状态：P3 设计保留

HLS 场景有两种设计，二选一即可：

方案 A：Media 服务生成 playlist 时，所有 segment URL 被 API 主服务重写为：

```text
/api/resources/{segmentResourceId}/content
```

方案 B：API 主服务提供 HLS 子资源代理：

```http
GET /api/videos/{videoId}/playback/{path}
```

例如：

```http
GET /api/videos/501/playback/720p/seg-00001.ts
```

说明：如果直接返回 `/api/resources/9100/content` 作为 master playlist，需要保证 playlist 内部引用的 `.m3u8`、`.ts` 等子资源也能被浏览器正确请求，否则 HLS 播放会失败。

---

## 9. User Record API

### 9.1 获取继续学习列表

实现状态：MVP-B

```http
GET /api/users/me/continue-learning
```

认证：需要登录。

数据来源：

- record DB：progress、watch_history。
- content DB：tutorial、steps。
- resource module：cover URL。

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": [
    {
      "tutorialId": 101,
      "title": "用 Kotlin 实现一个迷你解释器",
      "coverUrl": "/api/resources/9001/content",
      "currentStepId": 1006,
      "currentStepTitle": "实现 parseList",
      "completedSteps": 5,
      "totalSteps": 12,
      "progressPercent": 0.42,
      "updatedAt": "2026-05-13T18:30:00+08:00"
    }
  ]
}
```

### 9.2 更新学习进度

实现状态：MVP-A

```http
PUT /api/tutorials/{tutorialId}/progress
```

请求体：

```json
{
  "stepId": 1006,
  "status": "COMPLETED",
  "positionMs": 430000,
  "viewMode": "FOLLOW"
}
```

| 字段       | 类型 | 必填 | 说明                                                          |
| ---------- | ---- | ---: | ------------------------------------------------------------- |
| stepId     | long |   是 | 当前步骤 ID                                                   |
| status     | enum |   是 | `NOT_STARTED`、`IN_PROGRESS`、`COMPLETED`、`SKIPPED`、`STUCK` |
| positionMs | long |   否 | 视频播放位置                                                  |
| viewMode   | enum |   否 | 当前光谱模式                                                  |

成功响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "currentStepId": 1006,
    "progressPercent": 0.5,
    "completedSteps": 6,
    "totalSteps": 12
  }
}
```

### 9.3 收藏教程

实现状态：MVP-A

```http
POST /api/tutorials/{tutorialId}/favorite
```

请求体：

```json
{
  "folderName": "默认收藏夹"
}
```

### 9.4 取消收藏教程

实现状态：MVP-A

```http
DELETE /api/tutorials/{tutorialId}/favorite
```

### 9.5 保存 Step 私有笔记

实现状态：P3 设计保留

```http
PUT /api/notes/tutorials/{tutorialId}/steps/{stepId}
```

请求体：

```json
{
  "content": "这里要注意数据库连接字符串",
  "tags": ["database", "pitfall"]
}
```

说明：如果只允许每个用户每个 Step 一条笔记，可用 PUT 覆盖；如果未来支持多条笔记，可改为 `POST /api/notes`。

### 9.6 我的笔记聚合

实现状态：P3 设计保留

```http
GET /api/users/me/notes?keyword=&tag=&tutorialId=
```

说明：对应个人中心“我的笔记”全局聚合视图。

### 9.7 历史记录

实现状态：P3 设计保留

```http
GET /api/users/me/history
```

说明：对应个人中心历史记录页，可按 tutorialId、communityId、时间范围过滤。

---

## 10. Comment 与 Rating API

### 10.1 获取评论列表

实现状态：MVP-A

```http
GET /api/comments
```

查询参数：

| 参数       | 类型    | 必填 | 说明                                                                        |
| ---------- | ------- | ---: | --------------------------------------------------------------------------- |
| targetType | enum    |   是 | `TUTORIAL`、`STEP`、`VIDEO_TIME`                                            |
| targetId   | long    |   是 | 目标 ID。若 targetType 为 TUTORIAL，则是 tutorialId；若为 STEP，则是 stepId |
| timeMs     | long    |   否 | 视频时间戳评论可用                                                          |
| page       | integer |   否 | 页码                                                                        |
| size       | integer |   否 | 每页条数                                                                    |

成功响应（MVP-A，教程级评论）：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "id": 5001,
        "author": {
          "id": 2,
          "nickname": "Alice",
          "avatarUrl": "/api/resources/802/content"
        },
        "content": "这个教程讲得很清楚，适合入门",
        "targetType": "TUTORIAL",
        "targetId": 101,
        "createdAt": "2026-05-13T18:30:00+08:00"
      }
    ],
    "page": 1,
    "size": 20,
    "total": 1,
    "hasNext": false
  }
}
```

> MVP-B 示例：Step 精确评论（`targetType=STEP`，含时间戳锚点）

```json
{
  "items": [
    {
      "id": 5002,
      "author": {
        "id": 2,
        "nickname": "Alice",
        "avatarUrl": "/api/resources/802/content"
      },
      "content": "这里的 parseList 讲得很清楚",
      "targetType": "STEP",
      "targetId": 1006,
      "timeMs": 312000,
      "createdAt": "2026-05-13T18:30:00+08:00"
    }
  ]
}
```

> 注意：MVP-A 阶段至少支持 `targetType=TUTORIAL`；`targetType=STEP` 和 `VIDEO_TIME` 可作为 MVP-B 增强。

### 10.2 发布评论

实现状态：MVP-A

```http
POST /api/comments
```

认证：需要登录。

请求体（MVP-A，教程级评论）：

```json
{
  "targetType": "TUTORIAL",
  "targetId": 101,
  "content": "这个教程讲得很清楚，适合入门"
}
```

> MVP-B 示例：Step 精确评论（`targetType=STEP`，含时间戳锚点）

```json
{
  "targetType": "STEP",
  "targetId": 1006,
  "timeMs": 312000,
  "content": "这里的 parseList 讲得很清楚"
}
```

可能错误：`COMMENT_TARGET_INVALID`、`BAD_REQUEST`、`UNAUTHORIZED`。

> 注意：MVP-A 阶段至少支持 `targetType=TUTORIAL`；`targetType=STEP` 和 `VIDEO_TIME` 可作为 MVP-B 增强。

### 10.3 删除评论

实现状态：MVP-B

```http
DELETE /api/comments/{commentId}
```

认证：需要登录。评论作者或管理员可删除。

### 10.4 提交教程评分

实现状态：Future 扩展

```http
POST /api/tutorials/{tutorialId}/rating
```

请求体：

```json
{
  "score": 5,
  "content": "非常适合跟练"
}
```

说明：评分系统不是当前 MVP 必要能力，可作为教程质量排序的长期扩展。

---

## 11. 安全与校验要求

### 11.1 认证与权限

1. 所有写操作必须认证。
2. 教程修改、发布、删除只能由作者或管理员执行。
3. 资源访问必须校验 resource 业务归属，不能只依赖 OSS bucket/key。
4. 私有资源下载必须校验当前用户是否拥有访问权限。
5. 删除评论只能由评论作者或管理员执行。

### 11.2 参数校验

1. 所有请求体使用 Bean Validation 或等价校验。
2. 分页参数限制 `size <= 100`。
3. 枚举字段必须白名单校验。
4. Markdown、评论、昵称等文本字段要限制长度。
5. 文件上传必须校验 contentType、size、resourceType、ownerType。
6. 搜索关键词要限制长度并进行必要转义，避免 SQL 注入或日志污染。

### 11.3 资源流代理安全

1. API 主服务不能信任前端传入的 objectKey。
2. objectKey 由后端生成，建议包含用户 ID、资源类型、日期和随机 ID。
3. 文件下载响应头中避免直接回显危险文件名。
4. 对可预览内容设置合理 `Content-Type` 与 `Content-Disposition`。
5. 支持 Range，但要限制非法 Range 和超大并发 Range 请求。

### 11.4 资源凭据（Resource Credential）机制

credential 模块不是用户鉴权中心，不负责判断用户是否有权限上传某个资源。API 主服务在完成用户身份、业务权限、资源用途和 objectKey 审查后，调用 credential 模块签发短期资源访问凭据。

资源凭据使用 RS256 非对称签名。credential 持有受解密口令保护的私钥，OSS 持有 JWKS 公钥。OSS 验证令牌签名后，还必须检查 issuer、audience、signature、expiration、`action`、`bucket`、`key`、`purpose` 是否与当前请求匹配。

私有读 URL 不进入 credential，仍由 OSS 使用 HMAC 读签名机制生成。

三类令牌 / 签名的边界如下：

| 机制 | 负责模块 | 用途 |
| --- | --- | --- |
| 用户 JWT | auth | 用户登录态、API 主服务鉴权 |
| 资源凭据 | credential | 已通过业务审查后的上传 / Media 资源访问授权 |
| 私有读签名 | OSS | 私有对象临时读取 URL，使用 `MEOW_STORAGE_TOKEN_SECRET` HMAC |

### 11.5 API 主服务代理大文件的性能风险与缓解

当前设计要求前端所有请求都经过 API 主服务，包括资源上传、下载和播放。这会带来额外带宽、连接数和线程/协程占用压力。P3 阶段接受该设计，原因是它能统一前端契约、集中鉴权和降低联调复杂度。

缓解策略：

1. 上传和下载必须使用流式转发，不把完整文件读入 JVM 内存。
2. 下载接口必须支持 Range。
3. 大文件使用上传会话和分片上传。
4. API 主服务调用 OSS 时使用连接池和超时控制。
5. 对上传大小、下载速率、并发连接数进行限制。
6. 部署层可用 Nginx 做请求缓冲、超时和最大体积限制。
7. 后续可在 `/api/resources/**` 前端语义不变的情况下使用 `X-Accel-Redirect`、内部转发或 OSS 直连优化数据面。

---

## 12. 数据访问网关与聚合接口说明

P2 架构要求跨域数据访问由数据访问网关统一承接，禁止跨库 join。API 文档中以下接口尤其依赖聚合查询：

credential 不属于数据访问网关，也不负责聚合查询。它是内部签名基础设施，只接收 API 主服务已经审查完成的 `action`、`bucket`、`key`、`subject`、`purpose`、`audience` 和过期时间，返回短期资源凭据。credential 不访问 content DB、record DB、identity DB 或 storage DB，也不判断业务权限。

| 接口                                             | 数据来源                                               | Gateway 建议                            |
| ------------------------------------------------ | ------------------------------------------------------ | --------------------------------------- |
| `GET /api/tutorials`                             | content DB + record DB + identity DB + resource module | `TutorialReadGateway.listTutorials`     |
| `GET /api/tutorials/{tutorialId}`                | content DB + record DB + identity DB + resource module | `TutorialReadGateway.getTutorialDetail` |
| `GET /api/tutorials/{tutorialId}/workspace`      | content DB + record DB + identity DB + resource module | `WatchingPageGateway.getWorkspace`      |
| `GET /api/users/me/continue-learning`            | record DB + content DB + resource module               | `UserRecordGateway.getContinueLearning` |
| `GET /api/creator/dashboard`                     | record DB 聚合 + content DB                            | `CreatorAnalyticsGateway.getDashboard`  |
| `GET /api/communities/{communityId}/stuck-steps` | record DB stuck 状态 + content DB step 信息            | `CommunityGateway.getStuckSteps`        |

建议类图中体现：

```text
Controller -> ApplicationService -> Gateway Interface -> Mapper Implementations
```

而不是：

```text
Controller -> Service -> 多个 Mapper
```

这样可以避免业务服务直接依赖多个低层 Mapper，降低违反单一职责、接口隔离和依赖倒转原则的风险。

---

## 13. AI/SOLID 审查补充

1. 将资源凭据私钥签发从 OSS 中剥离到 credential，符合单一职责原则：credential 负责签名，OSS 负责存储与验签，API 主服务负责业务权限判断。
2. credential 通过内部 `CredentialService` 暴露能力，不直接面向前端暴露 HTTP API，避免把基础设施能力误建模为业务接口。
3. Resource API 的公开接口数量不因 credential 引入而增加，MVP-A/MVP-B 前端联调边界保持稳定。
4. 私有读 URL 继续由 OSS HMAC 读签名机制负责，避免 credential 同时承接上传凭据和私有读签名两类不同职责。

---

## 14. 当前阶段不承诺实现的能力

以下能力保留在设计中，但不作为本阶段必做：

### 14.1 P3 设计保留但不承诺实现

1. 完整分片上传、断点续传和上传会话恢复。
2. 视频转码真实执行、播放信息和 HLS 子资源代理。
3. Step 私有笔记、全局笔记聚合与历史记录。
4. 社区 stuck steps 聚合与求助广场完整互动。
5. 创作者数据看板、教程 analytics 和步骤 analytics。
6. 全局细粒度搜索，尤其是 Step / Code / Text 级精确定位。

### 14.2 Future 扩展

1. 第三方账号绑定与解绑。
2. 账号注销的完整合规流程。
3. 他人主页完整关注/粉丝系统与公开收藏。
4. 评分系统和复杂推荐流。
5. AI 锚点识别、字幕语义分析和自动关键动作识别。
6. CDN、Nginx 内部转发、`X-Accel-Redirect` 或外部 OSS 数据面直连优化。
## Credential / OSS 边界更新

当前 credential 只作为 API 主服务/业务模块内部 Spring Service 使用，不暴露独立 HTTP API，也不能通过 OSS HTTP 路径间接暴露。通用签发入口已经删除：

```text
POST /file/{bucket}/{key}?tokenWrite=1
POST /file/{bucket}/{key}?signRead=1
```

OSS 数据面只负责验证 `X-Write-Token` 或 private read HMAC sign，并执行对象操作。`PUT`、multipart 写入和 multipart parts 查询使用 `oss:PutObject`；`DELETE` 使用 `oss:DeleteObject`，两种 action 不可互用。

Credential 签发的资源 token 包含 `jti`，`action` 仅允许 `oss:PutObject`、`oss:DeleteObject`，`audience` 仅允许 `meow-oss`。`subject` 应由业务模块传真实主体，例如 `user:{id}`、`service:{name}` 或 `media-task:{id}`。

`PrivateReadUrlSigner` 是 OSS 内部 HMAC signer/verifier，使用 storage token secret，不属于 credential，不暴露 HTTP API。Credential 私钥仅支持 PKCS#8 `BEGIN PRIVATE KEY` / `BEGIN ENCRYPTED PRIVATE KEY`，不支持传统 PKCS#1 `BEGIN RSA PRIVATE KEY`。
