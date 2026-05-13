## 1. API 主服务建议包结构

```text
backend/src/main/kotlin/com/meow/api/
  controller/
    AuthApiController.kt              # 可复用现有 auth controller
    UserApiController.kt
    TutorialApiController.kt
    SearchApiController.kt
    CommunityApiController.kt
    CreatorApiController.kt
    ResourceApiController.kt
    VideoApiController.kt
    CommentApiController.kt
    UserRecordApiController.kt
  dto/
    request/
    response/
  service/
    TutorialApplicationService.kt
    ResourceApplicationService.kt
    CreatorApplicationService.kt
    UserRecordApplicationService.kt
    CommentApplicationService.kt

backend/src/main/kotlin/com/meow/gateway/
  TutorialReadGateway.kt
  TutorialWriteGateway.kt
  WatchingPageGateway.kt
  UserRecordGateway.kt
  CommentGateway.kt
  CommunityGateway.kt
  CreatorAnalyticsGateway.kt
  dto/

backend/src/main/kotlin/com/meow/resource/
  ResourceApplicationService.kt
  ResourceRepository.kt
  OssClient.kt
  dto/
```

资源模块建议边界：

```text
ResourceApiController
  -> ResourceApplicationService
      -> ResourceRepository / ResourceMapper     # API 主服务 resource 业务记录
      -> OssClient 或 StorageService             # OSS 对象能力
```

---

## 2. 推荐实现顺序

### 2.1 第一阶段：MVP-A 最小真实闭环

1. 稳定 Auth/User API。  
   包括注册、登录、刷新、登出、当前用户信息。

2. 实现 Tutorial 最小读写。  
   包括教程列表、教程详情、创建教程草稿、更新教程基础信息。

3. 实现 Resource 最小包装。  
   包括上传会话、完整文件 raw bytes 上传、资源元数据、公开小文件内容读取（头像、封面等）。此阶段前端只依赖 `resourceId`，不直接感知 bucket/key。

4. 实现 UserRecord 最小互动。  
   包括学习进度更新、收藏、取消收藏。

5. 实现 Comment 最小互动。  
   包括评论列表和发布评论，可先支持教程级评论，Step 评论放到 MVP-B。

6. 实现 Community 最小入口。  
   包括社区列表和社区下教程列表。

### 2.2 第二阶段：MVP-B 增强联调

1. Tutorial Workspace 聚合数据。  
   可以先返回简化聚合结构，重点支撑前端工作台页面联调。

2. Creator Studio 增强。  
   包括保存简化步骤、最小发布状态切换、我的投稿列表。

3. Resource 增强内容读取与删除。  
   包括 Range 支持、大文件流式代理、私有资源访问控制，以及资源删除（可先做软删除）。公开小文件读取已在 MVP-A 完成。

4. Continue-learning 聚合。  
   先聚合最近学习的少量教程，不要求复杂排序和推荐。

5. User Profile 与 Preferences。  
   包括修改资料、默认光谱模式、消息免打扰等基础字段。

6. Comment 删除与 Step 评论。  
   支持评论删除权限校验，并逐步扩展 `targetType=STEP` 或时间戳评论。

7. Community Detail 与 Simple Search。  
   社区详情和简化关键词搜索可作为页面增强；复杂 Step/Code/Text 搜索留到 P3 设计保留。

### 2.3 第三阶段：P3 设计保留与 Future

1. 分片上传、断点续传、HLS 子资源代理。
2. Media Stub 与真实转码任务。
3. 笔记、历史、创作者看板和教程统计分析。
4. 第三方账号、账号注销、他人主页关注系统、评分系统、AI 锚点识别和复杂推荐流。

---
