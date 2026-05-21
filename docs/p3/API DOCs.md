# Meow 当前阶段前后端 API 契约（修订版）

---

## 0. 文档定位

### 0.1 当前覆盖范围

```text
1. Auth 登录注册
2. Home 首页教程流
3. Home 最近一次继续学习
4. Workspace 播放页
5. Workspace 播放进度上报
6. 评论
7. 点赞 / 收藏 / 关注用户
8. Resource 控制面
9. OSS 文件访问边界
```

### 0.2 当前不覆盖范围

```text
1. 个人中心完整页
2. 他人主页完整页
3. 社区完整页面
4. 创作中心完整编辑流程
5. Step 级状态
6. Step 级评论
7. Step 级笔记
8. 私有笔记 my-note
9. 全局搜索系统
10. Media 转码流水线
11. watch_history 历史流水
```

### 0.3 当前后端已实现

```http
POST /api/auth/register
POST /api/auth/login
POST /api/auth/logout
POST /api/auth/refresh
GET  /api/users/me
```

后端也已有：

```text
OSS /file/** data plane
credential 内部签发模块
```

### 0.4 当前后端待实现

```http
GET    /api/tutorials
GET    /api/me/continue-learning
GET    /api/tutorials/{tutorialId}/workspace
PATCH  /api/tutorials/{tutorialId}/progress
GET    /api/tutorials/{tutorialId}/comments
POST   /api/tutorials/{tutorialId}/comments
POST   /api/tutorials/{tutorialId}/like
DELETE /api/tutorials/{tutorialId}/like
POST   /api/tutorials/{tutorialId}/save
DELETE /api/tutorials/{tutorialId}/save
POST   /api/users/{userId}/follow
DELETE /api/users/{userId}/follow
POST   /api/resources/upload-sessions
GET    /api/resources/upload-sessions/{uploadSessionId}
POST   /api/resources/upload-sessions/{uploadSessionId}/complete
POST   /api/resources/upload-sessions/{uploadSessionId}/cancel
GET    /api/resources/{resourceId}
POST   /api/resources/{resourceId}/access-url
DELETE /api/resources/{resourceId}
```

---

# 1. 核心架构边界

## 1.1 API 主服务是 control plane

API 主服务负责：

```text
1. 用户身份鉴权
2. 业务权限校验
3. Tutorial / Resource 元数据管理
4. 上传会话管理
5. OSS bucket/key 生成
6. 调用 credential 签发 OSS 写令牌
7. 上传完成后的 OSS HEAD 校验
8. 生成资源可访问 URL
9. 聚合 Home / Workspace DTO
10. 聚合当前登录用户的 viewerState / progress / followed 状态
```

API 主服务不负责：

```text
1. 直接传输文件内容
2. 代理大文件上传
3. 直接返回 Markdown 源文件正文
4. 直接返回视频文件流
```

---

## 1.2 OSS 是 data plane

OSS 负责真实对象读写：

```http
PUT  /file/{bucket}/{key}
GET  /file/{bucket}/{key}
HEAD /file/{bucket}/{key}
```

前端可以访问 OSS URL，但必须满足：

```text
1. URL 必须由 API 主服务返回。
2. 前端不能自己拼 bucket/key。
3. 写入 OSS 必须使用 API 主服务返回的短期 writeToken。
4. 读取 private 资源必须使用 API 主服务返回的短期签名 URL。
```

---

## 1.3 credential 是内部签名模块

credential 只负责：

```text
1. 加载私钥
2. 管理 kid
3. 签发短期 OSS 写 token
4. 对 action / audience / purpose 做 allowlist 限制
```

credential 不负责：

```text
1. 用户登录
2. 业务权限判断
3. Resource 元数据管理
4. private read URL
5. 对前端暴露 HTTP API
```

---

## 1.4 Resource API 是控制面，不是文件流接口

Resource API 的职责：

```text
1. API 创建 upload session。
2. API 返回 OSS uploadUrl + writeToken。
3. 前端 PUT 文件到 OSS。
4. 前端调用 API complete upload session。
5. API 对 OSS 做 HEAD 校验。
6. API 更新 resource 状态。
7. API 返回 resource metadata 和 accessUrl。
```

当前阶段不设计：

```http
GET /api/resources/{resourceId}/content
PUT /api/resources/upload-sessions/{uploadSessionId}/content
```

---

# 2. 通用约定

## 2.1 Base Path

业务接口统一使用：

```text
/api/**
```

OSS data plane 使用：

```text
/file/**
```

---

## 2.2 JSON 响应格式

除 OSS 文件流外，所有 API 主服务接口统一返回：

```ts
interface ApiResponse<T> {
  code: number;
  message: string;
  data: T | null;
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
  "code": 40420,
  "message": "教程不存在",
  "data": null
}
```

---

## 2.3 分页格式

请求参数：

```text
page: number，默认 1
size: number，默认 20，最大 100
```

响应：

```ts
interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
  hasNext: boolean;
}
```

---

## 2.4 鉴权

需要登录的 API 主服务接口必须携带：

```http
Authorization: Bearer <accessToken>
```

当前前端第一阶段：

```text
1. 请求前自动注入 Authorization。
2. 遇到 401 清空登录态。
3. 跳转 /auth 或提示重新登录。
4. 暂不接入 refresh retry。
```

重要规则：

```text
如果某个接口允许匿名访问，但请求携带了 Authorization 且 token 无效，后端必须返回 401，不能降级成匿名访问。
```

---

## 2.5 时间和数值格式

时间使用 ISO-8601：

```text
2026-05-13T18:30:00+08:00
```

所有视频时长、播放位置统一使用毫秒：

```text
durationMs
lastPositionMs
```

禁止混用：

```text
durationSeconds
```

---

## 2.6 HTTP 方法语义

```text
GET：
  查询资源或列表。

POST：
  创建资源，或执行动作型状态转换。

PATCH：
  局部更新业务实体，或局部更新当前用户状态。

PUT：
  整体替换资源，或 OSS 对象内容整体上传。

DELETE：
  删除、取消、移除关系。
```

因此：

```http
PATCH /api/tutorials/{tutorialId}/progress
POST  /api/resources/upload-sessions/{uploadSessionId}/complete
PUT   /file/{bucket}/{key}
```

当前阶段不使用：

```http
PUT /api/resources/upload-sessions/{uploadSessionId}/content
PUT /api/tutorials/{tutorialId}/source
```

---


# 3. 错误码设计

## 3.1 当前后端已有错误码回顾

当前后端已有基础错误码：

```text
400  BAD_REQUEST                    请求参数错误
401  UNAUTHORIZED                   未登录或登录已失效
403  FORBIDDEN                      无权限访问

1001 USERNAME_ALREADY_EXISTS        用户名已存在
1002 EMAIL_ALREADY_EXISTS           邮箱已存在
1003 USER_NOT_FOUND                 用户不存在
1004 ACCOUNT_OR_PASSWORD_ERROR      账号或密码错误
1005 USER_STATUS_INVALID            当前用户状态不可用
1006 ACCOUNT_LOCKED                 账号已被临时锁定
1007 TOKEN_INVALID                  Token 无效
1008 TOKEN_EXPIRED                  Token 已过期
1009 SESSION_INVALID                会话无效或已登出
1010 AUTH_RECORD_NOT_FOUND          认证信息不存在

2001 STORAGE_OBJECT_NOT_FOUND       文件不存在
2002 STORAGE_UPLOAD_INIT_FAILED     初始化分片上传失败
2003 STORAGE_UPLOAD_NOT_FOUND       上传任务不存在
2004 STORAGE_PART_INVALID           分片编号无效
2005 STORAGE_MULTIPART_INCOMPLETE   分片上传不完整
2006 STORAGE_SIZE_MISMATCH          文件总大小与声明不符
2007 STORAGE_HASH_MISMATCH          文件哈希校验失败
2008 STORAGE_PART_TOO_SMALL         分片大小未达到最小阈值
2500 STORAGE_IO_ERROR               存储读写异常

5000 INTERNAL_SERVER_ERROR          服务器内部异常
```

后续 API 文档与实现逐步迁移为：**HTTP 返回码 + 两位业务码**。

---

## 3.2 新错误码格式

错误码统一采用五位数字：

```text
HTTP 状态码 + 两位业务细分码
```

格式：

```text
finalCode = httpStatus * 100 + businessCode
```

接口返回时，HTTP status 与 body 中的 `code` 前三位应保持一致。

示例：

```json
{
  "code": 40103,
  "message": "Access Token 已过期",
  "data": null
}
```

```json
{
  "code": 40400,
  "message": "请求资源不存在",
  "data": null
}
```

---

## 3.3 细分原则

保留两位业务细分码，但不按模块设计错误码。

只在以下情况新增细分码：

```text
1. 前端需要根据不同错误做不同 UI 处理。
2. 上传、资源访问、会话状态等流程需要明确恢复策略。
3. 后端排障需要稳定定位具体失败原因，且该原因对 API 使用者也有意义。
```

不允许为了模块归属而细分，例如：

```text
USER_NOT_FOUND
TUTORIAL_NOT_FOUND
RESOURCE_NOT_FOUND
COMMENT_NOT_FOUND
STORAGE_OBJECT_NOT_FOUND
```

这些都应合并为：

```text
40400 NOT_FOUND
```

原因：

```text
1. HTTP 404 已经表达“请求目标不存在”。
2. 请求路径已经表达用户请求的是什么。
3. 前端无需从错误码再次判断模块类型。
4. 后端需要排障时，可以在日志中记录 internalReason，而不是暴露 module-specific code。
```

安全敏感场景不得细分到泄露信息。例如登录失败统一返回：

```text
40104 ACCOUNT_OR_PASSWORD_ERROR
```

禁止区分：

```text
账号不存在
密码错误
```

---

## 3.4 404 统一规则

所有“请求目标不存在”统一返回：

```text
40400 NOT_FOUND
```

包括：

```text
1. API 路由不存在。
2. 请求的用户不存在。
3. 请求的教程不存在。
4. 请求的资源不存在。
5. 请求的评论不存在。
6. 请求的上传会话不存在。
7. 请求的 OSS 对象不存在。
8. 请求的互动目标不存在。
9. 请求的关注目标不存在。
```

示例：

```http
GET /api/not-exists
```

```json
{
  "code": 40400,
  "message": "请求资源不存在",
  "data": null
}
```

```http
GET /api/tutorials/101/workspace
```

```json
{
  "code": 40400,
  "message": "请求资源不存在",
  "data": null
}
```

```http
GET /api/resources/upload-sessions/us_01HX
```

```json
{
  "code": 40400,
  "message": "请求资源不存在",
  "data": null
}
```

后端日志可以记录内部原因，例如：

```text
internalReason = TUTORIAL_NOT_FOUND
internalReason = UPLOAD_SESSION_NOT_FOUND
internalReason = OSS_OBJECT_NOT_FOUND
```

但 API 响应不暴露这些模块细节。

---

## 3.5 当前阶段错误码清单

### 通用错误码

| HTTP Status |  Code | 名称                  | 说明                            |
| ----------: | ----: | --------------------- | ------------------------------- |
|         400 | 40000 | BAD_REQUEST           | 请求参数错误                    |
|         400 | 40001 | PARAM_MISSING         | 缺少必要参数                    |
|         400 | 40002 | PARAM_INVALID         | 参数格式非法或参数组合非法      |
|         400 | 40003 | REQUEST_BODY_INVALID  | 请求体格式非法                  |
|         401 | 40100 | UNAUTHORIZED          | 未登录或登录已失效              |
|         401 | 40101 | ACCESS_TOKEN_MISSING  | Access Token 缺失               |
|         401 | 40102 | ACCESS_TOKEN_INVALID  | Access Token 无效               |
|         401 | 40103 | ACCESS_TOKEN_EXPIRED  | Access Token 已过期             |
|         403 | 40300 | FORBIDDEN             | 无权限访问或无权操作            |
|         404 | 40400 | NOT_FOUND             | 请求资源不存在，包括 API 不存在 |
|         405 | 40500 | METHOD_NOT_ALLOWED    | 请求方法不支持                  |
|         409 | 40900 | CONFLICT              | 当前资源状态冲突                |
|         500 | 50000 | INTERNAL_SERVER_ERROR | 服务器内部异常                  |

---

### Auth / User

| 旧错误码 | 新 HTTP Status | 新 Code | 名称                      | 说明               |
| -------: | -------------: | ------: | ------------------------- | ------------------ |
|     1001 |            409 |   40901 | USERNAME_ALREADY_EXISTS   | 用户名已存在       |
|     1002 |            409 |   40902 | EMAIL_ALREADY_EXISTS      | 邮箱已存在         |
|     1003 |            404 |   40400 | NOT_FOUND                 | 用户不存在         |
|     1004 |            401 |   40104 | ACCOUNT_OR_PASSWORD_ERROR | 账号或密码错误     |
|     1005 |            403 |   40302 | USER_STATUS_INVALID       | 当前用户状态不可用 |
|     1006 |            403 |   40303 | ACCOUNT_LOCKED            | 账号已被临时锁定   |
|     1007 |            401 |   40102 | ACCESS_TOKEN_INVALID      | Token 无效         |
|     1008 |            401 |   40103 | ACCESS_TOKEN_EXPIRED      | Token 已过期       |
|     1009 |            401 |   40105 | SESSION_INVALID           | 会话无效或已登出   |
|     1010 |            404 |   40400 | NOT_FOUND                 | 认证信息不存在     |

说明：

```text
1. 登录失败统一返回 40104 ACCOUNT_OR_PASSWORD_ERROR。
2. 不区分账号不存在和密码错误。
3. 注册时用户名或邮箱冲突使用 40901 / 40902。
4. Token/session 类错误统一使用 401。
5. 用户状态不可用、账号锁定使用 40302 / 40303。
6. USER_NOT_FOUND / AUTH_RECORD_NOT_FOUND 不再单独暴露错误码，统一为 40400。
```

---

### Storage / OSS

| 旧错误码 | 新 HTTP Status | 新 Code | 名称                 | 说明                   |
| -------: | -------------: | ------: | -------------------- | ---------------------- |
|     2001 |            404 |   40400 | NOT_FOUND            | 文件不存在             |
|     2002 |            500 |   50010 | UPLOAD_INIT_FAILED   | 初始化分片上传失败     |
|     2003 |            404 |   40400 | NOT_FOUND            | 上传任务不存在         |
|     2004 |            400 |   40010 | PART_INVALID         | 分片编号无效           |
|     2005 |            409 |   40910 | MULTIPART_INCOMPLETE | 分片上传不完整         |
|     2006 |            409 |   40911 | SIZE_MISMATCH        | 文件总大小与声明不符   |
|     2007 |            409 |   40912 | HASH_MISMATCH        | 文件哈希校验失败       |
|     2008 |            400 |   40011 | PART_TOO_SMALL       | 分片大小未达到最小阈值 |
|     2500 |            500 |   50011 | IO_ERROR             | 存储读写异常           |

说明：

```text
1. STORAGE_OBJECT_NOT_FOUND / STORAGE_UPLOAD_NOT_FOUND 统一为 40400 NOT_FOUND。
2. 分片编号、分片过小属于请求参数问题，使用 40010 / 40011。
3. size/hash/multipart 校验失败属于状态冲突或校验冲突，使用 409。
4. 存储 IO 或初始化失败使用 500。
```

---

### Tutorial

| HTTP Status |  Code | 名称           | 说明                                  |
| ----------: | ----: | -------------- | ------------------------------------- |
|         404 | 40400 | NOT_FOUND      | 教程不存在、不可访问或 API 路径不存在 |
|         403 | 40300 | FORBIDDEN      | 无权访问教程                          |
|         409 | 40920 | STATUS_INVALID | 教程状态非法                          |

说明：

```text
1. TUTORIAL_NOT_FOUND / TUTORIAL_NOT_AVAILABLE 统一为 40400 NOT_FOUND。
2. 无权访问教程统一为 40300 FORBIDDEN。
3. 如果教程存在，但状态不允许当前操作，例如未发布、已归档、不能发布，使用 40920 STATUS_INVALID。
```

---

### Resource

| HTTP Status |  Code | 名称                   | 说明                                                   |
| ----------: | ----: | ---------------------- | ------------------------------------------------------ |
|         404 | 40400 | NOT_FOUND              | 资源、上传会话、底层 OSS 对象不存在                    |
|         403 | 40300 | FORBIDDEN              | 无权访问资源或上传会话                                 |
|         400 | 40002 | PARAM_INVALID          | purpose、resourceType、ownerType、ownerId 或其组合非法 |
|         409 | 40930 | UPLOAD_SESSION_EXPIRED | 上传会话已过期                                         |
|         409 | 40931 | UPLOAD_SESSION_INVALID | 上传会话状态非法                                       |
|         409 | 40932 | UPLOAD_VERIFY_FAILED   | 上传完成校验失败                                       |
|         409 | 40934 | SIZE_MISMATCH          | 文件大小不匹配                                         |
|         409 | 40935 | SHA256_MISMATCH        | sha256 不匹配                                          |
|         409 | 40936 | NOT_READY              | 资源尚未就绪                                           |
|         409 | 40937 | PROCESSING             | 资源处理中                                             |
|         409 | 40938 | UPLOAD_NOT_COMPLETED   | 资源尚未上传完成                                       |

说明：

```text
1. RESOURCE_NOT_FOUND / RESOURCE_UPLOAD_SESSION_NOT_FOUND / RESOURCE_OBJECT_NOT_FOUND_IN_OSS 统一为 40400 NOT_FOUND。
2. RESOURCE_ACCESS_DENIED / RESOURCE_UPLOAD_SESSION_FORBIDDEN 统一为 40300 FORBIDDEN。
3. RESOURCE_PURPOSE_INVALID / RESOURCE_TYPE_PURPOSE_MISMATCH / RESOURCE_OWNER_INVALID 统一为 40002 PARAM_INVALID。
4. 上传流程中前端需要不同恢复策略的状态保留 40930 / 40931 / 40932 / 40934 / 40935。
5. RESOURCE_OBJECT_NOT_FOUND_IN_OSS 不单独暴露，complete 校验时统一归入 40932 UPLOAD_VERIFY_FAILED 或 40400 NOT_FOUND，具体由后端实现选择。
```

前端建议处理：

```text
40930：上传会话过期，重新创建上传会话。
40931：上传会话状态非法，重新创建上传会话或刷新状态。
40932：上传完成校验失败，提示重新上传。
40934：文件大小不匹配，提示文件校验失败。
40935：sha256 不匹配，提示文件校验失败。
40937：资源处理中，显示 processing 状态。
```

---

### Comment

| HTTP Status |  Code | 名称            | 说明                         |
| ----------: | ----: | --------------- | ---------------------------- |
|         404 | 40400 | NOT_FOUND       | 评论、父评论或目标教程不存在 |
|         400 | 40040 | CONTENT_INVALID | 评论内容非法                 |
|         400 | 40041 | INVALID_PARENT  | 父评论参数非法               |

说明：

```text
1. COMMENT_NOT_FOUND / COMMENT_PARENT_NOT_FOUND 统一为 40400 NOT_FOUND。
2. COMMENT_CONTENT_INVALID / COMMENT_CONTENT_EMPTY / COMMENT_CONTENT_TOO_LONG 统一为 40040 CONTENT_INVALID。
3. COMMENT_PARENT_INVALID / COMMENT_PARENT_MISMATCH 统一为 40041 INVALID_PARENT。
```

---

### User Interaction：点赞 / 收藏

| HTTP Status |  Code | 名称          | 说明               |
| ----------: | ----: | ------------- | ------------------ |
|         404 | 40400 | NOT_FOUND     | 互动目标不存在     |
|         403 | 40300 | FORBIDDEN     | 无权操作该互动目标 |
|         400 | 40002 | PARAM_INVALID | 互动参数非法       |

说明：

```text
1. INTERACTION_TARGET_NOT_FOUND 统一为 40400 NOT_FOUND。
2. INTERACTION_FORBIDDEN 统一为 40300 FORBIDDEN。
3. INTERACTION_TARGET_INVALID 统一为 40002 PARAM_INVALID。
4. 点赞 / 收藏接口应设计为幂等，因此不设计 LIKE_ALREADY_EXISTS / SAVE_NOT_FOUND 等状态错误码。
```

---

### Follow：关注用户

| HTTP Status |  Code | 名称                       | 说明             |
| ----------: | ----: | -------------------------- | ---------------- |
|         404 | 40400 | NOT_FOUND                  | 被关注用户不存在 |
|         403 | 40300 | FORBIDDEN                  | 无权关注该用户   |
|         400 | 40002 | PARAM_INVALID              | 关注对象参数非法 |
|         400 | 40060 | SELF_OPERATION_NOT_ALLOWED | 不能关注自己     |

说明：

```text
1. FOLLOW_TARGET_NOT_FOUND 统一为 40400 NOT_FOUND。
2. FOLLOW_FORBIDDEN 统一为 40300 FORBIDDEN。
3. FOLLOW_TARGET_INVALID 统一为 40002 PARAM_INVALID。
4. 不能关注自己是明确产品规则，保留 40060 SELF_OPERATION_NOT_ALLOWED。
```

---

### Progress：播放进度

| HTTP Status |  Code | 名称                     | 说明             |
| ----------: | ----: | ------------------------ | ---------------- |
|         400 | 40070 | PROGRESS_PAYLOAD_INVALID | 学习进度参数非法 |
|         409 | 40970 | STATE_INVALID            | 学习进度状态非法 |
|         404 | 40400 | NOT_FOUND                | 教程不存在       |
|         403 | 40300 | FORBIDDEN                | 无权访问教程     |

说明：

```text
lastPositionMs < 0 -> 40070
progressPercent < 0 或 > 1 -> 40070
教程不可访问 -> 40300 / 40400
教程不存在 -> 40400
```

---

## 3.6 当前阶段实际采用清单

```text
40000 BAD_REQUEST
40001 PARAM_MISSING
40002 PARAM_INVALID
40003 REQUEST_BODY_INVALID
40010 PART_INVALID
40011 PART_TOO_SMALL
40040 CONTENT_INVALID
40041 INVALID_PARENT
40060 SELF_OPERATION_NOT_ALLOWED
40070 PROGRESS_PAYLOAD_INVALID

40100 UNAUTHORIZED
40101 ACCESS_TOKEN_MISSING
40102 ACCESS_TOKEN_INVALID
40103 ACCESS_TOKEN_EXPIRED
40104 ACCOUNT_OR_PASSWORD_ERROR
40105 SESSION_INVALID

40300 FORBIDDEN
40302 USER_STATUS_INVALID
40303 ACCOUNT_LOCKED

40400 NOT_FOUND

40500 METHOD_NOT_ALLOWED

40900 CONFLICT
40901 USERNAME_ALREADY_EXISTS
40902 EMAIL_ALREADY_EXISTS
40910 MULTIPART_INCOMPLETE
40911 SIZE_MISMATCH
40912 HASH_MISMATCH
40920 STATUS_INVALID
40930 UPLOAD_SESSION_EXPIRED
40931 UPLOAD_SESSION_INVALID
40932 UPLOAD_VERIFY_FAILED
40934 SIZE_MISMATCH
40935 SHA256_MISMATCH
40936 NOT_READY
40937 PROCESSING
40938 UPLOAD_NOT_COMPLETED
40970 STATE_INVALID

50000 INTERNAL_SERVER_ERROR
50010 UPLOAD_INIT_FAILED
50011 IO_ERROR
```

注意：

```text
1. 404 类只保留 40400 NOT_FOUND。
2. 403 类只保留 40300 FORBIDDEN，账号状态异常除外。
3. 参数非法类尽量合并到 40002 PARAM_INVALID。
4. 只有上传流程、内容校验、父评论、关注自己、播放进度这类需要前端特殊处理的场景保留细分码。
```

---

# 4. 当前阶段 API 总览

## 4.1 Auth

| 接口                 | 方法 | 认证 | 状态                     |
| -------------------- | ---: | ---: | ------------------------ |
| `/api/auth/register` | POST |   否 | 已实现                   |
| `/api/auth/login`    | POST |   否 | 已实现                   |
| `/api/auth/logout`   | POST |   是 | 已实现                   |
| `/api/auth/refresh`  | POST |   否 | 已实现，前端暂不接 retry |
| `/api/users/me`      |  GET |   是 | 已实现                   |

## 4.2 Home

| 接口                         | 方法 | 认证 | 状态   |
| ---------------------------- | ---: | ---: | ------ |
| `/api/tutorials`             |  GET | 可选 | 待实现 |
| `/api/tutorials?keyword=xxx` |  GET | 可选 | 待实现 |
| `/api/me/continue-learning`  |  GET |   是 | 待实现 |

## 4.3 Workspace

| 接口                                    |   方法 | 认证 | 状态   |
| --------------------------------------- | -----: | ---: | ------ |
| `/api/tutorials/{tutorialId}/workspace` |    GET | 可选 | 待实现 |
| `/api/tutorials/{tutorialId}/progress`  |  PATCH |   是 | 待实现 |
| `/api/tutorials/{tutorialId}/comments`  |    GET | 可选 | 待实现 |
| `/api/tutorials/{tutorialId}/comments`  |   POST |   是 | 待实现 |
| `/api/tutorials/{tutorialId}/like`      |   POST |   是 | 待实现 |
| `/api/tutorials/{tutorialId}/like`      | DELETE |   是 | 待实现 |
| `/api/tutorials/{tutorialId}/save`      |   POST |   是 | 待实现 |
| `/api/tutorials/{tutorialId}/save`      | DELETE |   是 | 待实现 |

## 4.4 User Interaction

| 接口                         |   方法 | 认证 | 状态   |
| ---------------------------- | -----: | ---: | ------ |
| `/api/users/{userId}/follow` |   POST |   是 | 待实现 |
| `/api/users/{userId}/follow` | DELETE |   是 | 待实现 |

## 4.5 Resource Control Plane

| 接口                                                        |   方法 | 认证 | 状态                         |
| ----------------------------------------------------------- | -----: | ---: | ---------------------------- |
| `/api/resources/upload-sessions`                            |   POST |   是 | 待实现                       |
| `/api/resources/upload-sessions/{uploadSessionId}`          |    GET |   是 | 待实现                       |
| `/api/resources/upload-sessions/{uploadSessionId}/complete` |   POST |   是 | 待实现                       |
| `/api/resources/upload-sessions/{uploadSessionId}/cancel`   |   POST |   是 | 待实现                       |
| `/api/resources/{resourceId}`                               |    GET | 可选 | 待实现                       |
| `/api/resources/{resourceId}/access-url`                    |   POST | 可选 | 待实现，播放页 P0 不直接依赖 |
| `/api/resources/{resourceId}`                               | DELETE |   是 | 待实现                       |

## 4.6 OSS Data Plane

| 接口                   | 方法 |                            认证 | 说明           |
| ---------------------- | ---: | ------------------------------: | -------------- |
| `/file/{bucket}/{key}` |  PUT |                      writeToken | 上传对象       |
| `/file/{bucket}/{key}` |  GET |            public 或 signed URL | 读取对象       |
| `/file/{bucket}/{key}` | HEAD | public 或 signed URL / 内部调用 | 读取对象元数据 |

前端只能使用 API 返回的 `/file/**` URL。

OSS data plane 的 PUT 不接受用户 accessToken，只接受 credential-issued writeToken：

```http
Authorization: Bearer <writeToken>
```

---

# 5. Auth API

## 5.1 注册

```http
POST /api/auth/register
```

请求：

```json
{
  "username": "demo_user",
  "nickname": "Demo",
  "email": "demo@example.com",
  "password": "123456"
}
```

响应：

```json
{
  "code": 0,
  "message": "注册成功",
  "data": null
}
```

---

## 5.2 登录

```http
POST /api/auth/login
```

请求：

```json
{
  "account": "demo_user",
  "password": "123456"
}
```

响应：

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

登录失败统一返回：

```json
{
  "code": 40104,
  "message": "账号或密码错误",
  "data": null
}
```

---

## 5.3 登出

```http
POST /api/auth/logout
Authorization: Bearer <accessToken>
```

请求：

```json
{
  "refreshToken": "..."
}
```

响应：

```json
{
  "code": 0,
  "message": "登出成功",
  "data": null
}
```

---

## 5.4 当前用户

```http
GET /api/users/me
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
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
```

---

# 6. Home API

## 6.1 首页教程流

```http
GET /api/tutorials?sort=RECOMMENDED&page=1&size=20
```

查询参数：

| 参数    | 类型   | 必填 | 说明                       |
| ------- | ------ | ---: | -------------------------- |
| keyword | string |   否 | 搜索关键词                 |
| sort    | string |   否 | RECOMMENDED / LATEST / HOT |
| page    | number |   否 | 默认 1                     |
| size    | number |   否 | 默认 20                    |

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "id": 101,
        "title": "Full Stack React & Node.js Tutorial for Beginners",
        "summary": "Learn how to build full-stack applications.",
        "cover": {
          "resourceId": 9001,
          "url": "/file/public/tutorials/101/cover.png"
        },
        "durationMs": 2720000,
        "publishedAt": "2026-05-13T18:30:00+08:00",
        "author": {
          "id": 1,
          "nickname": "CodeMaster",
          "avatar": {
            "resourceId": 801,
            "url": "/file/public/avatars/1/avatar.png"
          }
        },
        "stats": {
          "viewCount": 1200000,
          "likeCount": 4200,
          "commentCount": 342,
          "saveCount": 900
        },
        "viewerState": {
          "liked": false,
          "saved": false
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

说明：

```text
1. 首页展示 Tutorial，不以 Video 作为主对象。
2. cover.url 和 author.avatar.url 是 API 主服务返回的 OSS 可访问 URL。
3. 前端不得自己拼 OSS bucket/key。
4. 登录用户可返回 viewerState。
5. 匿名用户 viewerState 可为空或默认 false。
```

---

## 6.2 首页搜索

```http
GET /api/tutorials?keyword=react&page=1&size=20
```

响应结构与 `/api/tutorials` 相同。

说明：

```text
1. 当前阶段搜索只搜索教程。
2. keyword 可匹配 tutorial.title / tutorial.summary / author.nickname。
3. 不实现全局搜索系统。
4. 不搜索 Step、代码块、全文内容。
```

---

## 6.3 最近一次继续学习

```http
GET /api/me/continue-learning
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "title": "Full Stack React & Node.js Tutorial for Beginners",
    "summary": "Learn how to build full-stack applications.",
    "cover": {
      "resourceId": 9001,
      "url": "/file/public/tutorials/101/cover.png"
    },
    "author": {
      "id": 1,
      "nickname": "CodeMaster",
      "avatar": {
        "resourceId": 801,
        "url": "/file/public/avatars/1/avatar.png"
      }
    },
    "durationMs": 2720000,
    "lastPositionMs": 312000,
    "progressPercent": 0.42,
    "currentStepIndex": 6,
    "updatedAt": "2026-05-13T18:30:00+08:00"
  }
}
```

如果没有学习记录：

```json
{
  "code": 0,
  "message": "success",
  "data": null
}
```

说明：

```text
1. 该接口只返回最近一次学习进度，不返回列表。
2. 未登录用户不调用该接口，首页隐藏继续学习面板或展示登录引导。
3. 点击后进入 /canvas/{tutorialId}。
4. 播放页可使用 lastPositionMs 恢复视频位置。
5. currentStepIndex 来自前端上报；currentStepTitle 当前阶段不由后端返回。
```

---

# 7. Workspace API

## 7.1 获取播放页聚合数据

```http
GET /api/tutorials/{tutorialId}/workspace
```

认证：

```text
可选。
公开教程可匿名访问。
登录后返回 viewerState 和当前用户进度。
如果 Authorization 存在但 token 无效，返回 401，不降级匿名。
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorial": {
      "id": 101,
      "title": "Full Stack React & Node.js Tutorial for Beginners",
      "summary": "Learn how to build full-stack applications.",
      "cover": {
        "resourceId": 9001,
        "url": "/file/public/tutorials/101/cover.png"
      },
      "durationMs": 2720000,
      "publishedAt": "2026-05-13T18:30:00+08:00",
      "stats": {
        "viewCount": 1200000,
        "likeCount": 4200,
        "commentCount": 342,
        "saveCount": 900
      }
    },
    "author": {
      "id": 1,
      "nickname": "CodeMaster",
      "avatar": {
        "resourceId": 801,
        "url": "/file/public/avatars/1/avatar.png"
      },
      "followerCount": 1200,
      "followed": false
    },
    "video": {
      "id": 501,
      "resourceId": 9100,
      "playbackType": "MP4",
      "playbackUrl": "/file/meow-media/tutorials/101/video/source.mp4?expires=1760000000&sign=...",
      "posterUrl": "/file/public/tutorials/101/poster.png",
      "durationMs": 2720000,
      "tracks": [
        {
          "kind": "subtitles",
          "label": "中文",
          "srclang": "zh-CN",
          "url": "/file/meow-media/tutorials/101/subtitles/zh.vtt?expires=1760000000&sign=...",
          "format": "VTT",
          "default": true
        }
      ]
    },
    "source": {
      "resourceId": 9200,
      "url": "/file/meow-media/tutorials/101/source/tutorial.md?expires=1760000000&sign=...",
      "contentType": "text/markdown",
      "sha256": "optional-sha256",
      "updatedAt": "2026-05-13T18:30:00+08:00"
    },
    "viewerState": {
      "liked": false,
      "saved": false,
      "lastPositionMs": 312000,
      "progressPercent": 0.42,
      "currentStepIndex": 6
    }
  }
}
```

说明：

```text
1. Workspace 不返回 Markdown 正文。
2. source.url 指向 OSS 上的 Markdown / DSL 源文件。
3. 前端拿到 source.url 后自行 fetch 文本并 parseDSL。
4. video.playbackUrl 指向 OSS 视频资源。
5. private 资源 URL 由 API 主服务签发短期 read URL。
6. public 资源 URL 可直接返回 public OSS URL。
7. author.followed 是当前登录用户是否关注该作者，字段扁平放在 author 内，不额外引入 author.viewerState。
8. 匿名用户的 author.followed 默认为 false。
9. 匿名用户 viewerState 可返回默认值，或由前端按 null 兼容；推荐返回默认值。
```

video.tracks 字段说明：

```text
1. tracks 表示视频字幕 / 文本轨道。
2. kind 当前阶段主要使用 subtitles。
3. url 为 API 主服务返回的 OSS 可访问 URL，前端不得自行拼接。
4. format 表示字幕文件格式，当前推荐 VTT，后续可支持 SRT。
5. default 表示播放器默认启用的字幕轨道。
6. 前端初始化播放器时，将 tracks[].url 映射为 HTML track 的 src。
```

---

## 7.2 Workspace private URL 安全规则

```text
1. 如果 tutorial.visibility = PUBLIC：
   即使底层 video/source/subtitle resource.visibility = PRIVATE，
   匿名用户也可以通过 workspace 获取短期 read URL。
   这些 URL 只能由 workspace 受控签发，不能直接公开对象。

2. 如果 tutorial.visibility != PUBLIC：
   必须登录，并通过业务权限校验后，才返回 video/source/subtitle 的 read URL。

3. 如果请求携带 Authorization 但 token 无效：
   必须返回 401，不能降级成匿名访问。

4. Resource visibility = PRIVATE 不等于“公开教程不能看”。
   它表示底层 OSS 对象不直接公开，必须通过业务 API 受控签发短期访问 URL。
```

---

## 7.3 前端播放页加载流程

```text
1. 前端进入 /canvas/{tutorialId}。
2. 调 GET /api/tutorials/{tutorialId}/workspace。
3. 用 response.video.playbackUrl 初始化播放器。
4. 用 response.source.url fetch Markdown / DSL 源文件。
5. 前端 parseDSL(sourceText)。
6. 前端渲染教程步骤、代码块、时间轴联动。
7. 前端调用 comments / like / save / follow / progress API 完成互动与进度保存。
```

---

## 7.4 当前阶段不实现的 Workspace 能力

```text
1. Step 完成 / 跳过 / 卡住
2. Step 级评论
3. Step 级笔记
4. 私有笔记 my-note
5. 播放进度以外的复杂学习记录
6. 创作者 Timeline 编辑
```

当前阶段播放页"我的笔记"组件仅由前端 mock/localStorage 支撑，不纳入后端 API 契约；后续如需服务端同步，再新增 my-note API 与对应记录表。

当前阶段分享为前端本地功能，不纳入后端 API 契约。前端可通过复制链接或浏览器 Web Share API 实现分享入口；后端不记录分享行为，不维护 shareCount，不提供 share API。

---

## 7.5 上报播放进度

```http
PATCH /api/tutorials/{tutorialId}/progress
Authorization: Bearer <accessToken>
```

请求：

```json
{
  "lastPositionMs": 312000,
  "progressPercent": 0.42,
  "currentStepIndex": 6
}
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "lastPositionMs": 312000,
    "progressPercent": 0.42,
    "currentStepIndex": 6,
    "updatedAt": "2026-05-13T18:30:00+08:00"
  }
}
```

说明：

```text
1. 使用 PATCH，因为这是对当前用户学习进度记录的局部更新。
2. 前端不要每一帧上报，建议节流，例如每 10-30 秒、暂停、切换页面、退出播放页时上报。
3. progressPercent 范围为 0 到 1。
4. lastPositionMs 不能小于 0，不能明显超过 durationMs。
5. 没有记录时 upsert，不需要 PROGRESS_NOT_FOUND。
6. 当前阶段只持久化教程级播放进度，不持久化 Step 完成 / 跳过 / 卡住等 Step 级状态。
```

错误：

```text
40070 PROGRESS_PAYLOAD_INVALID
40970 STATE_INVALID
40400 NOT_FOUND
40300 FORBIDDEN
```

---

# 8. 评论 API

## 8.1 评论列表

```http
GET /api/tutorials/{tutorialId}/comments?page=1&size=20
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "id": 5001,
        "content": "这个教程讲得很清楚。",
        "createdAt": "2026-05-13T18:30:00+08:00",
        "parentId": null,
        "replyCount": 2,
        "author": {
          "id": 2,
          "nickname": "Alice",
          "avatar": {
            "resourceId": 802,
            "url": "/file/public/avatars/2/avatar.png"
          }
        },
        "replies": [
          {
            "id": 5002,
            "content": "同感。",
            "createdAt": "2026-05-13T18:35:00+08:00",
            "parentId": 5001,
            "replyCount": 0,
            "author": {
              "id": 3,
              "nickname": "Bob",
              "avatar": {
                "resourceId": 803,
                "url": "/file/public/avatars/3/avatar.png"
              }
            },
            "replies": []
          }
        ]
      }
    ],
    "page": 1,
    "size": 20,
    "total": 342,
    "hasNext": true
  }
}
```

说明：

```text
1. 当前阶段只支持教程级评论。
2. parentId = null 表示一级评论。
3. parentId 有值表示回复某条评论。
4. 列表接口返回顶层评论分页。
5. 每条顶层评论最多内嵌前 2-3 条 replies。
6. replyCount 表示完整回复数。
```

当前阶段评论区只实现顶层评论分页。列表接口可在每条顶层评论中内嵌前 2-3 条 replies 作为预览，并通过 replyCount 表示完整回复数。当前阶段不提供单独的"展开更多回复"接口。

---

## 8.2 发布评论 / 回复评论

```http
POST /api/tutorials/{tutorialId}/comments
Authorization: Bearer <accessToken>
```

一级评论请求：

```json
{
  "content": "评论内容",
  "parentId": null
}
```

回复请求：

```json
{
  "content": "回复内容",
  "parentId": 5001
}
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 5003,
    "content": "回复内容",
    "createdAt": "2026-05-13T18:40:00+08:00",
    "parentId": 5001,
    "replyCount": 0,
    "author": {
      "id": 1,
      "nickname": "Demo",
      "avatar": null
    },
    "replies": []
  }
}
```

错误：

```text
40400 NOT_FOUND
40041 INVALID_PARENT
40040 CONTENT_INVALID
```

---

# 9. User Interaction API

## 9.1 点赞

```http
POST /api/tutorials/{tutorialId}/like
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "liked": true,
    "likeCount": 4201
  }
}
```

取消点赞：

```http
DELETE /api/tutorials/{tutorialId}/like
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "liked": false,
    "likeCount": 4200
  }
}
```

说明：

```text
1. like 接口应幂等。
2. 重复点赞返回 liked = true。
3. 重复取消点赞返回 liked = false。
```

---

## 9.2 收藏

```http
POST /api/tutorials/{tutorialId}/save
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "saved": true,
    "saveCount": 901
  }
}
```

取消收藏：

```http
DELETE /api/tutorials/{tutorialId}/save
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "tutorialId": 101,
    "saved": false,
    "saveCount": 900
  }
}
```

说明：

```text
1. save = 收藏教程。
2. 不再使用 favorite / favorites / favorited。
3. save 接口应幂等。
```

---

## 9.3 关注用户

```http
POST /api/users/{userId}/follow
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "userId": 2,
    "followed": true,
    "followerCount": 1201
  }
}
```

说明：

```text
1. 当前登录用户关注目标用户。
2. 不允许关注自己。
3. 重复关注返回 success，followed = true。
4. followerCount 返回目标用户当前粉丝数。
```

---

## 9.4 取消关注用户

```http
DELETE /api/users/{userId}/follow
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "userId": 2,
    "followed": false,
    "followerCount": 1200
  }
}
```

说明：

```text
重复取消关注返回 success，followed = false。
```

---

# 10. Resource 控制面 API

## 10.1 创建上传会话

```http
POST /api/resources/upload-sessions
Authorization: Bearer <accessToken>
```

### 上传封面请求

```json
{
  "resourceType": "IMAGE",
  "fileName": "cover.png",
  "contentType": "image/png",
  "size": 204800,
  "sha256": "optional-full-file-sha256",
  "visibility": "PUBLIC",
  "ownerType": "TUTORIAL",
  "ownerId": 101,
  "purpose": "upload_cover"
}
```

### 上传视频请求

```json
{
  "resourceType": "VIDEO",
  "fileName": "source.mp4",
  "contentType": "video/mp4",
  "size": 104857600,
  "sha256": "optional-full-file-sha256",
  "visibility": "PRIVATE",
  "ownerType": "TUTORIAL",
  "ownerId": 101,
  "purpose": "upload_source_video"
}
```

### 上传教程源文件请求

```json
{
  "resourceType": "TUTORIAL_SOURCE",
  "fileName": "tutorial.md",
  "contentType": "text/markdown",
  "size": 204800,
  "sha256": "optional-full-file-sha256",
  "visibility": "PRIVATE",
  "ownerType": "TUTORIAL",
  "ownerId": 101,
  "purpose": "upload_tutorial_source"
}
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "uploadSessionId": "us_01HX...",
    "resourceId": 9001,
    "status": "CREATED",
    "uploadMode": "SINGLE",
    "uploadUrl": "/file/meow-media/tutorials/101/source/tutorial.md",
    "writeToken": "<credential-issued-oss-write-token>",
    "writeTokenExpiresAt": "2026-05-13T19:00:00+08:00",
    "expiresAt": "2026-05-13T19:00:00+08:00"
  }
}
```

说明：

```text
1. P0 响应不返回 bucket/key，避免前端依赖 bucket/key。
2. 前端只使用 uploadUrl。
3. bucket/key 是服务端内部元数据，保存在 resource_upload_sessions 和 resources 表中。
4. API 主服务必须校验 user、ownerType、ownerId、resourceType、purpose 的合法组合。
5. API 主服务调用 credential 签发 oss:PutObject writeToken。
```

---

## 10.2 前端上传文件到 OSS

```http
PUT /file/{bucket}/{key}
Authorization: Bearer <writeToken>
Content-Type: <contentType>
Content-Length: <size>
```

请求体：

```text
raw bytes
```

说明：

```text
1. uploadUrl 来自 create upload session。
2. writeToken 来自 create upload session。
3. 前端不得自己构造 bucket/key。
4. OSS 只负责校验 writeToken 并写入对象。
5. OSS data plane 的 PUT 不接受用户 accessToken，只接受 credential-issued writeToken。
```

---

## 10.3 查询上传会话

```http
GET /api/resources/upload-sessions/{uploadSessionId}
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "uploadSessionId": "us_01HX...",
    "resourceId": 9001,
    "resourceType": "TUTORIAL_SOURCE",
    "purpose": "upload_tutorial_source",
    "status": "CREATED",
    "expiresAt": "2026-05-13T19:00:00+08:00",
    "createdAt": "2026-05-13T18:30:00+08:00",
    "completedAt": null
  }
}
```

说明：

```text
P0 查询上传会话也不返回 bucket/key。
```

---

## 10.4 完成上传

```http
POST /api/resources/upload-sessions/{uploadSessionId}/complete
Authorization: Bearer <accessToken>
```

请求：

```json
{
  "size": 204800,
  "sha256": "optional-full-file-sha256"
}
```

后端职责：

```text
1. 校验 uploadSession 存在。
2. 校验 uploadSession 属于当前用户。
3. 校验 uploadSession 未过期。
4. 根据服务端保存的 bucket/key 调 OSS HEAD。
5. 校验对象存在。
6. 校验 size。
7. 如果传入 sha256，则校验 sha256。
8. 更新 uploadSession.status = COMPLETED。
9. 更新 resource.status = READY。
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
    "size": 204800,
    "sha256": "optional-full-file-sha256",
    "accessUrl": null,
    "requiresSignedUrl": true,
    "updatedAt": "2026-05-13T18:32:00+08:00"
  }
}
```

说明：

```text
1. public 图片资源完成后可以直接 READY。
2. 第一阶段 MP4 视频可以上传完成后直接 READY。
3. 后续接 Media 后，视频可进入 PROCESSING；当前阶段不进入 PROCESSING。
4. private 资源默认不直接返回裸 accessUrl。
```

---

## 10.5 取消上传会话

```http
POST /api/resources/upload-sessions/{uploadSessionId}/cancel
Authorization: Bearer <accessToken>
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "uploadSessionId": "us_01HX...",
    "status": "CANCELED"
  }
}
```

---

## 10.6 查询资源元数据

```http
GET /api/resources/{resourceId}
Authorization: Bearer <accessToken> 可选
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 9100,
    "resourceType": "VIDEO",
    "status": "READY",
    "visibility": "PRIVATE",
    "contentType": "video/mp4",
    "size": 104857600,
    "durationMs": 2720000,
    "playbackType": "MP4",
    "accessUrl": null,
    "requiresSignedUrl": true,
    "createdAt": "2026-05-13T18:30:00+08:00",
    "updatedAt": "2026-05-13T18:32:00+08:00"
  }
}
```

认证规则：

```text
1. public resource 可匿名查询元数据。
2. private resource 必须登录并通过业务权限校验。
3. 如果请求携带 Authorization 但 token 无效，返回 401，不降级匿名。
```

---

## 10.7 获取资源访问 URL

```http
POST /api/resources/{resourceId}/access-url
Authorization: Bearer <accessToken> 可选
```

请求：

```json
{
  "usage": "PLAYBACK",
  "expiresInSeconds": 300
}
```

响应：

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "resourceId": 9100,
    "accessUrl": "/file/meow-media/tutorials/101/video/source.mp4?expires=1760000000&sign=...",
    "expiresAt": "2026-05-13T18:35:00+08:00"
  }
}
```

认证规则：

```text
1. public resource:
   可匿名获取 accessUrl。

2. private resource:
   必须登录，并通过业务权限校验。

3. 如果请求携带 Authorization 但 token 无效:
   返回 401，不能降级匿名。

4. 播放页 P0 不要求前端直接调用该接口。
   播放页需要的 URL 由 /api/tutorials/{tutorialId}/workspace 聚合返回。
```

---

## 10.8 删除资源

```http
DELETE /api/resources/{resourceId}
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

说明：

```text
1. 当前阶段可以先只软删除 resource 记录。
2. 是否立即删除 OSS 对象由后端策略决定。
3. 真实对象清理可交给 GC。
```

---

# 11. Resource 状态机

## 11.1 resource.status

当前阶段只使用：

```text
CREATED
READY
FAILED
DELETED
```

当前阶段状态流转：

```text
CREATED -> READY
CREATED -> FAILED
READY   -> DELETED
```

说明：

```text
1. IMAGE 上传完成并校验通过后 READY。
2. TUTORIAL_SOURCE 上传完成并校验通过后 READY。
3. VIDEO 当前阶段上传完成并校验通过后 READY。
4. Media 接入后再增加 UPLOADED / PROCESSING。
```

---

## 11.2 uploadSession.status

当前阶段只使用：

```text
CREATED
COMPLETED
EXPIRED
CANCELED
FAILED
```

状态流转：

```text
CREATED -> COMPLETED
CREATED -> EXPIRED
CREATED -> CANCELED
CREATED -> FAILED
```

说明：

```text
1. 不使用 UPLOADING。
2. 前端 PUT 到 OSS 时，API 主服务不知道上传是否已经开始，因此 UPLOADING 无法准确维护。
3. 如果未来要维护上传中状态，需要新增 mark-uploading 接口；当前阶段不做。
```

---

# 12. Resource 类型与 purpose

## 12.1 resourceType

```text
IMAGE
VIDEO
TUTORIAL_SOURCE
SUBTITLE
ATTACHMENT
AVATAR
```

当前阶段主要使用：

```text
IMAGE
VIDEO
TUTORIAL_SOURCE
AVATAR
SUBTITLE
```

---

## 12.2 purpose allowlist

当前阶段建议支持：

```text
upload_cover
upload_avatar
upload_source_video
upload_tutorial_source
upload_subtitle
```

后续保留：

```text
media_output_write
```

合法组合：

| resourceType    | ownerType | purpose                |
| --------------- | --------- | ---------------------- |
| IMAGE           | TUTORIAL  | upload_cover           |
| AVATAR          | USER      | upload_avatar          |
| VIDEO           | TUTORIAL  | upload_source_video    |
| TUTORIAL_SOURCE | TUTORIAL  | upload_tutorial_source |
| SUBTITLE        | TUTORIAL  | upload_subtitle        |

说明：

```text
1. purpose 必须进入 credential allowlist。
2. Resource API 不允许前端传任意 purpose 后直接签发。
3. API 主服务要校验 resourceType / ownerType / purpose 的合法组合。
```

---

# 13. 数据库要求

当前阶段至少需要：

```text
identity:
  users
  auth
  sessions

content:
  tutorials
  resources
  resource_upload_sessions
  videos
  comments
  tutorial_stats

record:
  likes
  saves
  follows
  user_tutorial_progress

storage:
  object_meta
  multipart_upload
  multipart_upload_part
  object_part
```

当前阶段不做：

```text
watch_history
user_step_progress
user_notes
```

---

## 13.1 identity DB

当前已有：

```text
users
auth
sessions
```

首页和播放页需要 identity DB，因为要展示：

```text
作者昵称
作者头像
评论者昵称
评论者头像
当前登录用户身份
```

---

## 13.2 content DB

### resources

```sql
CREATE TABLE IF NOT EXISTS resources (
    id BIGSERIAL PRIMARY KEY,
    resource_type VARCHAR(32) NOT NULL,
    bucket_name VARCHAR(64) NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    content_type VARCHAR(128),
    size BIGINT,
    sha256 VARCHAR(64),
    visibility VARCHAR(32) NOT NULL DEFAULT 'PRIVATE',
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED',
    owner_type VARCHAR(32),
    owner_id BIGINT,
    created_by BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resources_bucket_key UNIQUE (bucket_name, object_key)
);
```

### resource_upload_sessions

```sql
CREATE TABLE IF NOT EXISTS resource_upload_sessions (
    id BIGSERIAL PRIMARY KEY,
    upload_session_id VARCHAR(80) NOT NULL UNIQUE,
    resource_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    resource_type VARCHAR(32) NOT NULL,
    purpose VARCHAR(64) NOT NULL,
    bucket_name VARCHAR(64) NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    content_type VARCHAR(128),
    expected_size BIGINT,
    expected_sha256 VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED',
    expires_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### tutorials

```sql
CREATE TABLE IF NOT EXISTS tutorials (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    summary TEXT,
    author_user_id BIGINT NOT NULL,
    cover_resource_id BIGINT,
    video_resource_id BIGINT,
    source_resource_id BIGINT,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    visibility VARCHAR(32) NOT NULL DEFAULT 'PUBLIC',
    published_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

说明：

```text
1. source_resource_id 指向存放 Markdown / DSL 源文件的 resource。
2. 不再使用 tutorial_sources.source_markdown 存正文。
3. 如果保留 tutorial_sources 表，也应只保存 source_resource_id，不保存 source_markdown。
```

### videos

```sql
CREATE TABLE IF NOT EXISTS videos (
    id BIGSERIAL PRIMARY KEY,
    tutorial_id BIGINT NOT NULL,
    source_resource_id BIGINT NOT NULL,
    poster_resource_id BIGINT,
    subtitle_resource_id BIGINT,
    duration_ms BIGINT,
    playback_type VARCHAR(32) NOT NULL DEFAULT 'MP4',
    status VARCHAR(32) NOT NULL DEFAULT 'READY',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### comments

```sql
CREATE TABLE IF NOT EXISTS comments (
    id BIGSERIAL PRIMARY KEY,
    tutorial_id BIGINT NOT NULL,
    author_user_id BIGINT NOT NULL,
    parent_comment_id BIGINT,
    content TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'VISIBLE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### tutorial_stats

```sql
CREATE TABLE IF NOT EXISTS tutorial_stats (
    tutorial_id BIGINT PRIMARY KEY,
    view_count BIGINT NOT NULL DEFAULT 0,
    like_count BIGINT NOT NULL DEFAULT 0,
    comment_count BIGINT NOT NULL DEFAULT 0,
    save_count BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

---

## 13.3 record DB

### likes

```sql
CREATE TABLE IF NOT EXISTS likes (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    target_type VARCHAR(32) NOT NULL,
    target_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_likes_user_target UNIQUE (user_id, target_type, target_id)
);
```

### saves

```sql
CREATE TABLE IF NOT EXISTS saves (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    target_type VARCHAR(32) NOT NULL,
    target_id BIGINT NOT NULL,
    saved_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_saves_user_target UNIQUE (user_id, target_type, target_id)
);
```

### follows

当前阶段只做关注用户 / 作者：

```sql
CREATE TABLE IF NOT EXISTS follows (
    id BIGSERIAL PRIMARY KEY,
    follower_user_id BIGINT NOT NULL,
    target_user_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_follows_user_target UNIQUE (follower_user_id, target_user_id),
    CONSTRAINT ck_follows_not_self CHECK (follower_user_id <> target_user_id)
);

CREATE INDEX IF NOT EXISTS idx_follows_target_user
ON follows(target_user_id);

CREATE INDEX IF NOT EXISTS idx_follows_follower_user
ON follows(follower_user_id, created_at DESC);
```

说明：

```text
当前阶段不做社区关注，因此 follows 不使用 target_type / target_id。
后续如需关注社区，可新增 community_follows 表或扩展 follows 表。
```

### user_tutorial_progress

```sql
CREATE TABLE IF NOT EXISTS user_tutorial_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tutorial_id BIGINT NOT NULL,
    last_position_ms BIGINT NOT NULL DEFAULT 0,
    progress_percent NUMERIC(5, 4) NOT NULL DEFAULT 0,
    current_step_index INTEGER,
    status VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_tutorial_progress UNIQUE (user_id, tutorial_id)
);

CREATE INDEX IF NOT EXISTS idx_user_tutorial_progress_user_updated
ON user_tutorial_progress(user_id, updated_at DESC);

CREATE INDEX IF NOT EXISTS idx_user_tutorial_progress_tutorial
ON user_tutorial_progress(tutorial_id);
```

说明：

```text
1. 首页最近一次继续学习使用该表。
2. Workspace 恢复播放进度使用该表。
3. PATCH /api/tutorials/{tutorialId}/progress upsert 该表。
4. 当前阶段不做 watch_history。
5. 当前阶段不持久化 Step 级状态。
```

---

## 13.4 storage DB

沿用当前 OSS 模块已有表：

```text
object_meta
multipart_upload
multipart_upload_part
object_part
```

说明：

```text
content.resources 记录业务资源是什么。
storage.object_meta 记录 OSS 对象是否真实存在。
两者通过 bucket_name + object_key 关联。
```

---

# 14. 后置接口

以下接口不属于当前阶段：

```text
GET/PATCH /api/users/me/profile
GET /api/me/learning-records
GET /api/me/saved-tutorials
GET /api/me/notes
GET /api/communities
GET /api/communities/{communityId}
POST/DELETE /api/communities/{communityId}/follow
GET /api/users/{userId}/public-profile
GET /api/search
POST /api/tutorials
PATCH /api/tutorials/{tutorialId}
POST /api/tutorials/{tutorialId}/publish
Step 级评论
Step 级笔记
Step 级状态
private my-note
watch_history
```

---

# 15. 前端当前阶段接入流程

## 15.1 首页

```text
1. GET /api/tutorials?page=1&size=20
2. 如果已登录，GET /api/me/continue-learning
3. 渲染教程卡片
4. 使用 card.cover.url 显示封面
5. 使用 author.avatar.url 显示头像
6. 点击教程进入 /canvas/{tutorialId}
```

---

## 15.2 播放页

```text
1. GET /api/tutorials/{tutorialId}/workspace
2. 使用 video.playbackUrl 初始化视频播放器
3. 使用 source.url 拉取 Markdown / DSL 文本
4. 前端 parseDSL
5. GET /api/tutorials/{tutorialId}/comments
6. POST/DELETE like/save/follow
7. POST comments
8. PATCH /api/tutorials/{tutorialId}/progress 节流上报播放进度
```

---

## 15.3 上传资源

```text
1. POST /api/resources/upload-sessions
2. 获取 uploadUrl + writeToken
3. PUT uploadUrl 到 OSS，Authorization: Bearer <writeToken>
4. POST /api/resources/upload-sessions/{id}/complete
5. 使用返回的 resourceId 绑定业务实体
```

---

# 16. 最终边界总结

```text
1. API 主服务不传文件流。
2. 文件内容只走 OSS /file/**。
3. 前端不能自己拼 /file/**。
4. API 返回可访问 OSS URL。
5. 上传必须先创建 Resource upload session。
6. OSS 写入必须使用 credential-issued writeToken。
7. OSS PUT 使用 Authorization: Bearer <writeToken>。
8. 上传完成必须由 API 主服务 HEAD 校验 OSS 对象。
9. Markdown / DSL 教程源文件存在 OSS。
10. Workspace 返回 source.url，不返回 Markdown 正文。
11. PUBLIC tutorial 可以为匿名用户签发 private resource 的短期 read URL。
12. 非 PUBLIC tutorial 必须登录并通过权限校验才返回 read URL。
13. 如果 Authorization 存在但 token 无效，必须返回 401，不能降级匿名。
14. 错误码格式为 HTTP 返回码 + 两位业务码。
15. 登录失败不区分账号不存在和密码错误。
16. 局部更新使用 PATCH。
17. Resource 当前阶段状态只使用 CREATED / READY / FAILED / DELETED。
18. uploadSession 当前阶段状态只使用 CREATED / COMPLETED / EXPIRED / CANCELED / FAILED。
19. 当前阶段不实现 watch_history，只实现 user_tutorial_progress。
20. 当前阶段不实现个人中心、社区完整页、创作中心、Step 级状态、私有笔记。
21. 作者关系使用 follow / followed / followerCount。
22. Workspace author 字段扁平返回 followed，不引入 author.viewerState。
```
