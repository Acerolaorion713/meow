# Bug修复日志

## 基本信息

项目：交互式视频教程系统

日志版本：V1.0

记录范围：Profile 模块接口问题、视频转码元数据异常问题

------

## Bug 1：公开用户主页接口匿名访问返回 401

### 1. 问题现象

前端匿名访问以下公开接口时，直接返回 **401 未授权**，无法正常加载公开主页数据：

1. `GET /api/users/{userId}`
2. `GET /api/users/{userId}/tutorials`

业务规则要求：上述接口支持匿名访问，未登录返回公开数据；携带无效 Token 返回 401；登录后额外返回 `viewerState`；**关注类增删接口仍需登录鉴权**。

### 2. 根因分析

项目安全配置类 `SecurityConfig.kt` 未对指定 GET 接口单独放行，未区分请求方法与接口路径。若直接全量放行 `/api/users/**` 会导致 `POST/DELETE /api/users/{userId}/follow` 关注接口失去鉴权，存在安全风险。

### 3. 修复方案

1. 在 Spring Security 配置中，**精准放行指定 GET 请求**，不开放全部 `/api/users/**` 路径；
2. 配置代码：

```kotlin
.requestMatchers(HttpMethod.GET, "/api/users/*").permitAll()
.requestMatchers(HttpMethod.GET, "/api/users/*/tutorials").permitAll()
```

1. 保留 `POST /api/users/{userId}/follow`、`DELETE /api/users/{userId}/follow` 接口的登录鉴权限制。

### 4. 验证结果

1. 无 Token 访问两个公开 GET 接口：返回 200，正常展示公开数据；
2. 携带无效 Token 访问：返回 401，符合规则；
3. 携带合法 Token 访问：返回 200，响应体包含 `viewerState.authenticated=true`；
4. 匿名访问关注相关 POST/DELETE 接口：返回 401，鉴权生效；
5. 所有功能符合接口文档要求，修复生效。

------

## Bug 2：`PATCH /api/profile` 无法通过 `avatarUrl: null` 清空头像

### 1. 问题现象

前端按照协议请求 `PATCH /api/profile` 并传入 `{"avatarUrl": null}` 清空头像，后端未执行清空操作；当前仅支持传入 `clearAvatar=true` 实现头像清空，前后端协议不匹配。

### 2. 根因分析

1. 后端未兼容 `avatarUrl: null` 的语义，仅识别 `clearAvatar` 字段；
2. Kotlin 可空类型无法天然区分**请求字段缺失**和**字段显式传 null**，缺少对应解析逻辑。

### 3. 修复方案

采用最小改动方案，双向兼容两种清空逻辑，规则如下：

1. 请求体显式传入 `avatarUrl: null` 或 `clearAvatar=true`，均执行头像清空，将数据库 `avatar_url` 置为 `null`；
2. 请求未携带 `avatarUrl` 字段：不修改原有头像数据；
3. `avatarUrl` 传入非空字符串：正常执行头像绑定逻辑；
4. 不要求前端修改原有调用方式。

### 4. 验证结果

1. 请求 `{"avatarUrl": null}`：接口返回 200，数据库头像字段清空；
2. 仅修改昵称等其他字段：头像数据保持不变；
3. 原有 `clearAvatar=true` 清空逻辑正常可用；
4. 接口行为与协议一致，问题修复。

------

## Bug 3：头像 URL 非空时未校验资源合法性

### 1. 问题现象

前端传入任意格式的 `avatarUrl` 均可绑定为头像，仅做 URL 前缀简单校验，未校验资源归属、资源类型与状态，存在非法资源盗用、恶意链接风险。

### 2. 根因分析

原有 `validateAvatarUrl()` 方法仅校验 URL 路径前缀，未查询 `resources` 表做权限与状态校验，未遵循文档安全约束。

### 3. 修复方案

1. 保留 URL 前缀校验：头像地址必须以 `/file/public/avatars/{currentUserId}/` 开头；
2. 增加数据库校验逻辑：非空 `avatarUrl` 必须满足：资源归属当前用户、`resource_type=AVATAR`、`owner_type=USER`、`status=READY`、`deleted_at IS NULL`；
3. 校验不通过统一返回错误码 `40002 PARAM_INVALID`。

### 4. 验证结果

1. 传入当前用户合法头像地址：校验通过，头像绑定成功；
2. 传入其他用户头像地址、不存在资源、非 READY 状态资源：均返回 40002；
3. 前缀不匹配的非法 URL：拦截并返回错误码；安全校验逻辑生效。

------

## Bug 4：头像上传完成后未自动更新用户头像信息

### 1. 问题现象

用户完成头像上传并调用 `complete` 接口后，后端未自动更新用户表 `avatar_url`，需要前端额外调用 `PATCH /api/profile` 手动绑定，不符合设计规范。

### 2. 根因分析

上传完成链路中，`ResourceService.completeUploadSession()` 未针对 `upload_avatar` 场景自动同步更新用户头像字段。

### 3. 修复方案

1. 保留原有头像上传链路，在上传完成逻辑中增加判断：若上传用途为 `upload_avatar`，自动将用户表 `avatar_url` 更新为当前上传资源地址；
2. 明确 `PATCH /api/profile` 仅用于手动清空 / 切换头像，上传场景无需前端额外调用。

### 4. 验证结果

1. 头像上传 + 调用 complete 后，用户头像自动更新；
2. 重新查询个人资料，返回最新头像地址；功能符合设计要求。

------

## Bug 5：学习 / 收藏 / 点赞列表关键词过滤分页数据错乱

### 1. 问题现象

接口 `GET /api/profile/learning`、`GET /api/profile/saves`、`GET /api/profile/likes` 携带 `keyword` 分页查询时，出现**数据条数、总条数、hasNext 状态不准确**问题：先分页再过滤关键字，导致分页统计失效。

### 2. 根因分析

执行顺序错误：先对记录表分页，再对结果做关键词过滤，过滤逻辑后置，分页统计口径不一致。

### 3. 修复方案

1. 调整执行顺序：**关键词过滤前置，分页后置**；
2. 分两种逻辑处理：
   - 无 keyword：直接按用户 ID 分页查询；
   - 有 keyword：先在内容库根据标题、简介筛选出匹配的教程 ID，再根据教程 ID + 用户 ID 做分页、总数统计；
3. 无匹配数据时，直接返回空列表、总条数为 0。

### 4. 验证结果

1. 搜索不存在关键词：返回空列表，`total=0`、`hasNext=false`；
2. 搜索有效关键词：分页数据、总条数、翻页状态完全匹配过滤后的数据；分页逻辑正常。

------

## Bug 6：关注接口存放位置不合理，代码结构混乱

### 1. 问题现象

用户关注 / 取关接口 `POST/DELETE /api/users/{userId}/follow` 定义在 `TutorialMediaController.kt` 中，领域划分不合理；同时存在重复的 `follow/unfollow` 业务实现，维护成本高。

### 2. 根因分析

接口归属模块错误，未按照领域分层设计，Controller 与 Service 调用关系混乱。

### 3. 修复方案

1. 接口对外路径保持不变，将关注接口迁移至 `profile/controller/PublicUserController.kt`；
2. 统一调用 `ProfileService` 中 `followUser/unfollowUser` 方法，删除重复代码；
3. 清理 `TutorialMediaController.kt` 中无关的关注逻辑。

### 4. 验证结果

1. 接口请求路径、入参、响应格式无变化，前端无需改造；
2. 代码分层清晰，仅保留一套关注逻辑，结构符合设计规范。

------

## Bug 7：视频转码后 duration_ms 固定为 2000ms，审核误判时间戳越界

### 1. 问题现象

视频上传转码完成后，数据库 `videos.duration_ms` 固定写入 2000ms（2 秒）；提交教程审核时，后端校验步骤时间戳，误判正常时间戳超出视频时长，抛出 `timestamp exceeds video duration`。

### 2. 根因分析

1. `VideosMapper.markReady` 方法 SQL 使用 `COALESCE(duration_ms, 2000)`，无真实时长时硬编码兜底为 2000ms；
2. Media Service 探测到的真实视频时长，未通过通信链路传递到主服务；
3. 视频重新上传原始文件时，未清空旧转码元数据，存在数据残留。

### 3. 修复方案

1. 修改 `markReady` 方法，删除 `COALESCE` 硬编码兜底，强制写入 Media Service 传回的真实 `durationMs`、宽高等元数据；
2. 扩展跨服务命令 `CompleteMediaPipelineCommand`、Proto 协议、客户端 DTO，新增 `durationMs`、`width`、`height` 字段，保证视频真实时长可正常回传；
3. Media Service 基于 ffprobe 解析视频时长，统一转换为毫秒单位；
4. 原始视频上传完成后，清空旧播放地址、时长、封面等转码数据；
5. 增加合法性校验：转码成功但时长无效时，不标记视频为 READY，标记为转码失败。

### 4. 验证结果

1. 视频转码完成后，`duration_ms` 写入真实视频毫秒时长，不再固定为 2000ms；
2. 正常步骤时间戳提交审核，不再触发越界报错，审核流程正常；
3. 重新上传视频后，旧转码数据自动清空，无数据残留；
4. 异常视频（无法解析时长）会标记为转码失败，不会非法上线。