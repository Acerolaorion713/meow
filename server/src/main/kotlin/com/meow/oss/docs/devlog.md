2026-4-17

## 我改动了哪些现有文件？

1. 我在`ErrorCode.kt`中增加了

```kotlin
    STORAGE_OBJECT_NOT_FOUND(2001, "文件不存在"),

    STORAGE_UPLOAD_INIT_FAILED(2002, "初始化分片上传失败"),

    STORAGE_UPLOAD_NOT_FOUND(2003, "上传任务不存在"),

    STORAGE_PART_INVALID(2004, "分片编号无效"),

    STORAGE_MULTIPART_INCOMPLETE(2005, "分片上传不完整"),

    STORAGE_IO_ERROR(2500, "存储读写异常"),
```

在`globalexceptionhandler`中加入了

```kotlin
    ErrorCode.STORAGE_OBJECT_NOT_FOUND.code,
    ErrorCode.STORAGE_UPLOAD_NOT_FOUND.code -> HttpStatus.NOT_FOUND // 这两个本质都是资源找不到，映射为 404

    ErrorCode.STORAGE_PART_INVALID.code,
    ErrorCode.STORAGE_MULTIPART_INCOMPLETE.code -> HttpStatus.BAD_REQUEST // 客户端参数错误，映射为 400

    ErrorCode.STORAGE_IO_ERROR.code,
    ErrorCode.STORAGE_UPLOAD_INIT_FAILED.code -> HttpStatus.INTERNAL_SERVER_ERROR // 服务器本地硬盘罢工，映射为 500
```

作用是存储模块状态码映射补充

2. 我在config中的`securityconfig.kt`中增加了

```kotlin
import org.springframework.http.HttpMethod
...
it.requestMatchers(HttpMethod.GET, "/api/storage/objects/**").permitAll()
```

作用：打通了从后端磁盘到前端浏览器页面的最后一道屏障。以后前端同学在 Vue 里写下 <video src="http://localhost:8080/api/storage/objects/xxxx.mp4" /> 时，视频就能直接行云流水地播放出来，再也不会被拦截器无情地踢回 401 或 403 了。

3. 我在`resource/`中的`schema.sql`中增加了：

```sql
CREATE TABLE IF NOT EXISTS object_meta (
    id BIGSERIAL PRIMARY KEY,
    object_key VARCHAR(128) UNIQUE NOT NULL,
    physical_path VARCHAR(512) NOT NULL,
    file_hash VARCHAR(64) NOT NULL,
    mime_type VARCHAR(64),
    size BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_object_meta_created_at ON object_meta(created_at);

CREATE TABLE IF NOT EXISTS multipart_upload (
    id BIGSERIAL PRIMARY KEY,
    original_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(100),
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP NULL
);

CREATE INDEX IF NOT EXISTS idx_multipart_upload_status ON multipart_upload(status);
```

在`aplication.yaml`中增加了：

```yaml
  servlet:
    multipart:
      max-file-size: 100MB
      max-request-size: 100MB
```

以及：

```yaml
meow:
  storage:
    local:
      base-path: ${MEOW_STORAGE_BASE_PATH:./data/storage}
      temp-path: ${MEOW_STORAGE_TEMP_PATH:./data/temp}
```

作用是1，建立数据库，2，修改multipart的大小限制，因为springboot规定每次通过 HTTP 传进来的包裹不能超过 1MB。3，划定了临时车间 (temp-path)： 前端发来的 5MB 小碎片，和成品库 (base-path)： 碎片收集齐了粘成一个完整的 50MB 视频后，搬运到成品库，供前端观看。（分片上传）4.我在`Meowapplciation.kt`中将

```kotlin
@MapperScan("com.meow.auth.mapper")
```

改成了

```kotlin
@MapperScan(basePackages = ["com.meow.auth.mapper", "com.meow.oss.mapper"])
```

作用：把新模块的数据层接入了 Spring 的 IoC 容器

5.test目录下的sql测试和appplication-test.yaml
作用:增加了一些测试的基础架构,为测试环境增加独立存储目录配置

## 我新增了什么？

1.oss/目录下的所有文件。具体见`readme.md`
2.test/../oss下的所有文件,包括:
OSS 集成测试文件
`StorageIntegrationTest.kt`
包含 3 个核心用例：

简单上传 + 元数据查询 + 全量下载 + Range 下载（206）
分片上传完整流程（initiate -> upload part -> complete -> 下载验证）
分片校验文件被篡改后，complete 返回业务错误（STORAGE_MULTIPART_INCOMPLETE）

新增控制器契约测试
`StorageControllerTest.kt`
覆盖 5 个用例：

1. 初始化分片缺少必填字段返回 400
2. 简单上传返回 key/url
3. 元数据查询返回结构正确
4. Range 下载返回 206 + Content-Range
5. 删除接口返回成功包体
