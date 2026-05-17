# 总体迁移方向

从当前状态：

```text
前端 / 测试脚本
  ↓
Spring Boot 单体
  ├── auth/user
  ├── oss controller/service
  ├── common/security
  └── storage datasource
```

逐步迁移到 P2 目标结构：

```text
前端
  ↓ HTTP/REST JSON
API 主服务
  ├── auth/user
  ├── tutorial
  ├── video metadata
  ├── comment
  ├── user record
  ├── resource API / OSS client
  ├── media client
  └── data access gateway
        ├── identity DB
        ├── content DB
        └── record DB

OSS 服务
  ├── /file/**
  └── oss metadata DB

Media 服务
  └── FFmpeg / 转码 / HLS / 缩略图
```

关键原则：

```text
1. 前端只对接 API 主服务。
2. OSS 是基础设施能力，不承担教程、评论、用户记录等业务逻辑。
3. 业务数据库访问经过数据访问网关。
4. OSS 数据库不经过数据访问网关。
5. 现阶段可以仍然单进程部署，但代码边界要先按 P2 切开。
```

你现在 OSS 数据源已经是独立配置，`StorageDataSourceConfig` 单独扫描 `com.meow.oss.mapper`，使用独立的 `storageDataSource`、`storageSqlSessionFactory` 和 `storageTransactionManager`，这正好支持“OSS 数据库不走数据访问网关”的边界。

---

# 里程碑一：完成 P3 文档与 API 主服务骨架

## 目标定位

这是最紧急、最重要的阶段。P3 要求完成类图设计、API 接口规范、数据库设计、SOLID 检查和设计模式说明，并且 API 文档至少覆盖用户注册/登录、发布需求、浏览列表、接单、订单详情、提交评价等核心接口。 结合你的项目语义，这些可以映射成：

```text
用户注册/登录        -> auth
发布需求/内容        -> 发布教程 / 上传资源 / 创建视频元数据
浏览需求列表        -> 浏览教程列表
接单                -> 可以映射为开始学习/收藏/报名，或如果 P1 是供需平台则按 P1 保留
查看订单详情        -> 查看教程详情/观看页聚合详情，或按 P1 订单详情
提交评价            -> 评论/评分
```

如果你们 P1 实际是教程/视频平台，而 P3 模板里写的是“需求/接单/订单”，建议在 P3 文档里显式说明“按本项目业务语义等价替换”。

## 这一阶段应该完成什么

### 1. 搭 API 主服务包结构

新增或整理：

```text
backend/src/main/kotlin/com/meow/api/
  controller/
    AuthApiController.kt              # 可复用现有 auth controller，或先做文档映射
    TutorialApiController.kt
    VideoApiController.kt
    CommentApiController.kt
    UserRecordApiController.kt
    ResourceApiController.kt
  dto/
    request/
    response/
```

这里的 `api/controller` 是面向前端的“业务入口”。不要让前端直接理解 OSS 的底层细节。

当前安全配置里已经有 `/api/auth/register`、`/api/auth/login`、`/api/auth/refresh` 放行，GET/HEAD `/file/**` 放行，其余请求需要认证。 这可以保留，但后续新的 API 主服务接口要明确哪些公开、哪些需要登录。

### 2. 与前端敲定 API 契约

P3 最重要的实际产物之一就是 API 文档。你应该和前端先敲定这些接口：

```text
Auth:
POST /api/auth/register
POST /api/auth/login
POST /api/auth/refresh
POST /api/auth/logout
GET  /api/users/me

Tutorial:
GET  /api/tutorials
GET  /api/tutorials/{tutorialId}
POST /api/tutorials
PUT  /api/tutorials/{tutorialId}
DELETE /api/tutorials/{tutorialId}

Watching:
GET /api/tutorials/{tutorialId}/watching-page
GET /api/tutorials/{tutorialId}/steps/{stepId}

Resource:
POST /api/resources/upload-token
POST /api/resources/read-url
DELETE /api/resources/{resourceId}

Video:
POST /api/videos
GET  /api/videos/{videoId}
POST /api/videos/{videoId}/transcode

Comment:
GET  /api/comments?targetType=&targetId=
POST /api/comments
DELETE /api/comments/{commentId}

UserRecord:
GET  /api/records/progress?tutorialId=
PUT  /api/records/progress
POST /api/records/favorites
DELETE /api/records/favorites/{targetId}
```

注意：`ResourceApiController` 是 API 主服务包装 OSS 的关键。前端以后不要直接调用：

```text
POST /file/{bucket}/{key}?tokenWrite=1
```

而应该调用：

```text
POST /api/resources/upload-token
```

由 API 主服务决定 bucket、key、权限、资源类型，再返回 uploadUrl 和 writeToken。

### 3. 搭最小 Resource API，迁移 OSS 使用边界

新增：

```kotlin
@RestController
@RequestMapping("/api/resources")
class ResourceApiController(
    private val resourceApplicationService: ResourceApplicationService
)
```

内部调用：

```text
ResourceApplicationService
  -> OssFacade / StorageService
```

当前可以先同进程调用现有 `StorageService`，未来替换为 HTTP `OssClient`。

建议先实现或至少定义：

```text
POST /api/resources/upload-token
POST /api/resources/read-url
GET  /api/resources/{resourceId}/meta
DELETE /api/resources/{resourceId}
```

这样你的 P3 API 文档会很自然地体现 P2 中“API 主服务调用 OSS 服务”的关系。

### 4. 数据访问网关在 P3 阶段要做多少？

我的建议：**P3 阶段必须设计数据访问网关，但不必完整实现。**

它对 P3 有作用，而且作用很大：

```text
1. 类图设计：能体现业务模块不直接依赖多个 Mapper。
2. SOLID 检查：能展示依赖倒转、接口隔离、单一职责。
3. 数据库设计：能解释三库分离和禁止跨库 join。
4. API 设计：能解释观看页/教程详情这种聚合接口的数据来源。
```

但此时不需要把所有 gateway 方法都做成真实查询。你可以先写接口、DTO 和一个最小实现/Stub。

建议新增：

```text
backend/src/main/kotlin/com/meow/gateway/
  TutorialQueryGateway.kt
  WatchingPageGateway.kt
  UserRecordGateway.kt
  CommentQueryGateway.kt
  dto/
    TutorialDetailAggregate.kt
    WatchingPageAggregate.kt
    TutorialSummary.kt
    UserProgressView.kt
```

接口示例：

```kotlin
interface WatchingPageGateway {
    fun getWatchingPage(
        tutorialId: Long,
        stepId: Long?,
        viewerId: Long?
    ): WatchingPageAggregate
}
```

P3 文档里你可以写：

```text
本阶段实现数据访问网关接口和聚合 DTO，用于支撑类图、API 契约和数据库边界设计；完整跨库查询逻辑在里程碑二实现。
```

这比完全不做 gateway 更好。

### 5. P3 文档交付物

放在：

```text
docs/P3/
  01-class-diagram.md
  02-solid-review.md
  03-api-spec.md
  04-er-and-sql.md
  05-design-patterns.md
  06-ai-reflection-log.md
  P3-详细设计.md
```

P3 要求交付类图、SOLID 检查、API 文档、ER 图与 SQL、设计模式、AI 协作反思日志。

## 里程碑一完成标准

```text
1. API 主服务 controller/dto 包结构已建立。
2. 与前端确认核心 API 路径、请求、响应、错误码。
3. Resource API 已经包装 OSS 上传 token / read url 逻辑，或至少完成接口定义。
4. DataAccessGateway 接口和聚合 DTO 已建，不要求所有真实查询完成。
5. docs/P3/ 下有类图、API 文档、ER 图、SQL、SOLID 检查。
6. 原有 auth/oss 测试仍通过。
7. OSS e2e 仍通过。
```

---

# 里程碑二：搭建数据访问网关，并把现有后端迁移到 P2 架构

## 目标定位

这个阶段开始做真正的代码结构迁移。目标不是补完所有业务，而是把后端从“auth + oss 并列”迁移成：

```text
API 主服务
  -> 业务应用服务
      -> 数据访问网关
      -> OSS Facade / Client
      -> Media Client
```

## 1. 建立三类业务数据库访问框架

P2 中有身份与安全数据库、内容主数据库、用户记录数据库三类数据库。 你应该新增类似：

```text
backend/src/main/kotlin/com/meow/datasource/identity/
  IdentityDataSourceConfig.kt
  mapper/
  entity/

backend/src/main/kotlin/com/meow/datasource/content/
  ContentDataSourceConfig.kt
  mapper/
  entity/

backend/src/main/kotlin/com/meow/datasource/record/
  RecordDataSourceConfig.kt
  mapper/
  entity/
```

也可以保守一点，先不物理拆三个数据库，但代码上先按三域隔离。更贴近 P2 的做法是三组 DataSource：

```yaml
meow:
  identity:
    datasource:
      url: jdbc:postgresql://localhost:5432/meow_identity
  content:
    datasource:
      url: jdbc:postgresql://localhost:5432/meow_content
  record:
    datasource:
      url: jdbc:postgresql://localhost:5432/meow_record
```

OSS 保持：

```yaml
meow:
  storage:
    datasource:
      url: jdbc:postgresql://localhost:5432/meow_storage
```

不要把 OSS 的 `object_meta`、`multipart_upload` 等表纳入数据访问网关。当前 OSS 已经有独立 storage datasource 和 storage transaction manager。

## 2. 抽象 DataAccessGateway

建议不要做一个巨大的万能 Gateway，而是拆成几个小接口：

```text
gateway/
  TutorialReadGateway
  TutorialWriteGateway
  WatchingPageGateway
  CommentGateway
  UserRecordGateway
  UserProfileGateway
```

比如：

```kotlin
interface TutorialReadGateway {
    fun listTutorials(filter: TutorialFilter): PageResult<TutorialSummary>
    fun getTutorialDetail(tutorialId: Long, viewerId: Long?): TutorialDetailAggregate
}
```

```kotlin
interface WatchingPageGateway {
    fun getWatchingPage(tutorialId: Long, stepId: Long?, viewerId: Long?): WatchingPageAggregate
}
```

```kotlin
interface UserRecordGateway {
    fun getProgress(userId: Long, tutorialId: Long): UserProgressView?
    fun updateProgress(command: UpdateProgressCommand)
}
```

如果你需要统一门面，可以再组合：

```kotlin
interface DataAccessGateway :
    TutorialReadGateway,
    WatchingPageGateway,
    UserRecordGateway,
    CommentGateway
```

但 Controller/Service 不要依赖一个过胖接口，避免违反接口隔离原则。

## 3. 迁移 auth/user 到 identity 域

当前后端已有 auth/user 能力，README 中已经列出注册、登录、刷新、登出和 `/api/users/me` 等接口。

迁移顺序：

```text
1. 保持现有 API 不变，避免影响前端。
2. 把 user/auth entity/mapper 归入 identity datasource 或 identity domain。
3. AuthService 不直接依赖跨域 mapper。
4. Security/JWT 仍作为 common/security 基础设施。
5. 增加 IdentityGateway 或 UserProfileGateway，供其他模块读取用户基础信息。
```

不要一开始重写认证。认证模块已经可用，先稳定迁移包结构和数据源边界。

## 4. 新增内容主库基础表与 Mapper

最小内容域：

```text
tutorials
tutorial_steps
content_blocks
video_metadata
comments
tags
tutorial_tags
```

你不必一次实现全部业务，但至少让：

```text
GET /api/tutorials
GET /api/tutorials/{id}
GET /api/tutorials/{id}/watching-page
```

能从 content DB + record DB 聚合数据。

## 5. 新增用户记录库基础表与 Mapper

最小记录域：

```text
user_progress
watch_history
favorites
likes
```

优先实现：

```text
GET /api/records/progress
PUT /api/records/progress
POST/DELETE /api/records/favorites
```

这些接口最能体现 P2 的前端观看页状态同步。

## 6. 让 API 主服务走 Gateway，而不是直接 mapper

例如：

```text
TutorialApiController
  -> TutorialApplicationService
      -> TutorialReadGateway
```

而不是：

```text
TutorialApiController
  -> TutorialMapper
  -> UserProgressMapper
  -> UserMapper
```

P2 明确说所有复合查询、联动删除、聚合读取和跨库两步查询都应通过数据访问网关暴露函数接口，禁止业务模块随意跨库 join。

## 7. 把 OSS 从“直接前端能力”迁移成“API 主服务依赖能力”

保留 `/file/**` 作为对象流接口，这个仍然可以由浏览器直接 PUT/GET，尤其是大文件上传下载。但前端不应该直接生成规则或调用底层 token 生成接口。

建议迁移成：

```text
前端 -> POST /api/resources/upload-token
API 主服务 -> StorageService.createWriteToken()
前端 -> PUT /file/{bucket}/{key} + X-Write-Token
```

这样大文件流量仍然可以直达 OSS，但业务授权和 key 生成在 API 主服务。

当前 OSS 写、读、分片、Range、GC 已经比较成熟，并且 `LocalStorageServiceImpl` 已经修复签名时间、upsert、同 key 锁、orphan 清理等问题。 `ObjectMetaDataMapper` 也已经按 PostgreSQL/H2 分别实现 advisory lock、upsert/MERGE。 这些都应该作为 OSS 服务内部能力保留。

## 里程碑二完成标准

```text
1. identity/content/record 三个业务数据域的配置和 mapper 包结构完成。
2. DataAccessGateway 小接口和默认实现完成。
3. 至少一个聚合接口真实走 gateway，例如 watching-page。
4. auth/user 迁移到 identity 域或至少明确其 identity 边界。
5. Resource API 包装 OSS，前端不再直接申请底层 OSS token。
6. OSS storage DB 仍保持独立，不进入 DataAccessGateway。
7. 默认单元/集成测试通过。
8. OSS e2e + stress 通过。
9. 新增 API 主服务 e2e 或至少 MockMvc 测试。
```

---

# 里程碑三：完整后端实现与验收

## 目标定位

这个阶段是在架构完整之后补齐业务模块。此时你不再纠结“模块边界怎么切”，而是沿着已有 API 主服务、数据访问网关、OSS、Media 的边界填功能。

## 1. 完整实现业务模块

按优先级：

```text
1. Auth/User 完整化
   - 注册、登录、刷新、登出
   - 用户资料
   - 角色权限

2. Tutorial 内容模块
   - 教程 CRUD
   - 步骤 CRUD
   - 内容块
   - 标签/分类
   - 列表筛选

3. Video metadata 模块
   - 视频元数据
   - 视频与教程/步骤关联
   - 字幕、时间锚点、语义锚点
   - 播放入口

4. Resource 模块
   - 上传 token
   - 读 URL
   - resource record
   - 资源归属与权限

5. Comment 模块
   - 评论发布
   - 评论列表
   - 删除/隐藏
   - 和教程/视频/步骤绑定

6. User Record 模块
   - 观看进度
   - 历史记录
   - 收藏
   - 点赞
   - 关注

7. Media Client / Media Service
   - 提交转码任务
   - HLS 切片任务
   - 缩略图任务
   - 任务状态回调或轮询
```

P2 中 Media 服务是独立处理视频转码、HLS 切片、抽帧、缩略图的支撑能力，并从 OSS 拉源文件、向 OSS 回写产物。 里程碑三可以先做 `StubMediaClient`，再接真实 Go/FFmpeg 进程。

## 2. 完整数据库设计落地

将 P3 的 ER/SQL 从文档变成：

```text
src/main/resources/sql/schema-identity.sql
src/main/resources/sql/schema-content.sql
src/main/resources/sql/schema-record.sql
src/main/resources/sql/schema-storage.sql
```

如果课程时间紧，可以保留 `schema.sql` 作为主业务库，但文档和配置中说明逻辑分库。更符合 P2 的是物理三库。

## 3. 完整 API 文档与 Swagger

所有前端接口必须能在 Swagger UI 中看到：

```text
/api/auth/**
/api/users/**
/api/tutorials/**
/api/videos/**
/api/resources/**
/api/comments/**
/api/records/**
```

并统一响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

当前 README 已经定义了统一响应结构和主要 auth/oss API 契约。 后续应扩展到所有 API 主服务接口。

## 4. 完整测试体系

保留你现在已经建立的三层测试：

```text
1. MockMvc/H2 快速测试
2. PostgreSQL 真实 e2e
3. OSS stress/perf
```

当前 README 已经区分默认测试、OSS 真实 e2e、stress、perf，并说明 H2 与 PostgreSQL SQL 方言差异都要测试。

里程碑三要新增：

```text
API 主服务 e2e:
  auth -> create tutorial -> upload resource token -> upload OSS -> create video metadata -> watching page -> progress -> comment

DataAccessGateway tests:
  watching-page 聚合
  tutorial detail 聚合
  progress update
  favorite/like 状态

Media workflow tests:
  submit transcode task
  status transition
  output resource registration
```

## 5. 最终验收标准

```text
1. 前端可通过 API 主服务完成主要业务流程。
2. OSS 不承担业务逻辑，只提供对象能力。
3. Media 不承担业务管理，只做媒体处理。
4. 所有跨库聚合通过 DataAccessGateway。
5. 不存在跨库 join。
6. auth/user/content/record/storage 边界清晰。
7. Swagger/API 文档完整。
8. 默认测试通过。
9. PostgreSQL e2e 通过。
10. OSS stress/perf 通过。
11. 前后端联调通过。
```

---

# 数据访问网关对 P3 是否必要？

我的结论是：

```text
对 P3 文档：必要。
对 P3 代码：需要接口骨架，不需要完整实现。
```

原因：

## 它对 P3 类图有直接作用

P3 要求核心类图和 SOLID 检查。 如果没有 DataAccessGateway，你的类图会变成：

```text
Controller -> Service -> 多个 Mapper
```

这很容易被指出：

```text
1. Service 直接依赖多个低层 Mapper，违反依赖倒转。
2. 聚合查询散落在业务服务中，违反单一职责。
3. 跨库访问边界不清晰。
```

有 Gateway 后，可以设计成：

```text
Controller -> ApplicationService -> Gateway Interface -> Mapper Implementations
```

这更符合 SOLID。

## 它对 P3 数据库设计有直接作用

P2 明确三库设计，不允许跨库 join，跨域查询通过数据访问网关完成。 P3 的 ER 图和 SQL 需要解释：

```text
identity DB
content DB
record DB
storage DB
```

其中前三个由 Gateway 协调，storage DB 属于 OSS 内部。

没有 Gateway，你很难说清楚“禁止跨库 join 后怎么查询观看页聚合数据”。

## 它对 P3 API 文档有间接作用

像：

```text
GET /api/tutorials/{id}/watching-page
```

这类接口的响应来自多个数据域。API 文档写出来后，需要解释后端如何组织数据。Gateway 就是答案。

所以 P3 阶段建议至少完成：

```text
1. Gateway 接口
2. 聚合 DTO
3. 一两个示例实现或 stub
4. 类图/文档说明
```

不必完整实现所有跨库查询。

---

# 建议时间顺序

## 里程碑一：P3 文档与 API 主服务骨架

```text
第 1-2 天：
  梳理当前 auth/oss API
  与前端敲定 API 主服务接口
  定义 DTO

第 3 天：
  建 API controller skeleton
  建 Resource API 包装 OSS

第 4 天：
  建 DataAccessGateway 接口和聚合 DTO
  建 P3 类图

第 5 天：
  写 API 文档、ER 图、SQL 草案
  写 SOLID 检查与设计模式说明
```

## 里程碑二：数据访问网关与架构迁移

```text
第 1 周：
  三个业务 datasource/config/schema
  gateway 默认实现
  auth/user identity 边界迁移

第 2 周：
  tutorial/video/comment/record 最小真实表
  watching-page 聚合接口
  Resource API 正式接入 OSS
  API 主服务测试
```

## 里程碑三：完整后端验收

```text
第 1 阶段：
  补齐 tutorial/video/comment/record 业务

第 2 阶段：
  接入 Media stub/真实 FFmpeg 流程

第 3 阶段：
  前后端联调
  全量 API 文档
  e2e/stress/perf
  验收报告
```

---

