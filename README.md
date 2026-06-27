# Meow

Meow 是一个面向结构化学习场景的交互式教程平台，围绕“视频 + 步骤化图文教程”构建学习闭环，支持用户在观看、跟做、复现之间切换。

本仓库包含三部分：

- `backend/`：Kotlin + Spring Boot 后端
- `frontend/`：Vue 3 + Vite 前端
- `media/`：Go 实现的视频处理服务

## 一次跑起整个项目

本项目提交检查时，推荐只使用 Docker 方案。下面这套流程会完成：

- 构建基础镜像
- 编译后端、前端、media 产物
- 生成测试用密钥
- 启动 PostgreSQL、后端 API、前端静态资源和 media 服务

### 前置要求

- 已安装 Docker
- 已安装 Docker Compose

### 1. 环境变量

当前 Docker 方案已经在仓库内自带 [`.env.test`](.env.test)，`docker-compose.test.yml` 会自动加载它，因此**不需要额外提供环境变量文件**也可以直接运行。

如果需要修改配置，可以：

```bash
cp .env.test .env
```

然后修改 `.env` 中的配置，并将 `docker-compose.test.yml` 里的 `env_file` 从 `.env.test` 改为 `.env`。修改后重新执行：

```bash
docker compose -f docker-compose.test.yml up -d
```

即可生效。

### 2. 构建项目产物

先构建基础镜像：

```bash
docker compose -f docker-compose.test.yml --profile build-base build meow-base
```

再编译后端、前端和 media：

```bash
docker compose -f docker-compose.test.yml --profile build run --rm meow-build
```

生成运行所需测试密钥：

```bash
docker compose -f docker-compose.test.yml --profile keys-generate run --rm meow-keys-gen
```

编译产物会输出到仓库内：

- `.deploy/artifacts/server/meow-api.jar`
- `.deploy/artifacts/frontend-dist/`
- `.deploy/artifacts/media/media_service`
- `.deploy/artifacts/keys/`

### 3. 启动整个项目

```bash
docker compose -f docker-compose.test.yml up -d postgres meow-runtime
```

查看运行状态：

```bash
docker compose -f docker-compose.test.yml ps
```

查看后端日志：

```bash
docker compose -f docker-compose.test.yml logs -f meow-runtime
```

停止服务：

```bash
docker compose -f docker-compose.test.yml down
```

### 4. 验收访问地址

服务启动后可访问：

- 项目前端：`http://localhost:8080`
- OpenAPI：`http://localhost:8080/v3/api-docs`
- Swagger UI：`http://localhost:8080/swagger-ui/index.html`

## 默认运行说明

Docker 运行时会启动以下组件：

- `postgres`：PostgreSQL 16
- `meow-runtime`：同一容器内启动 media 服务与 Spring Boot 后端，并挂载前端构建产物

运行过程中使用的本地目录：

- `.deploy/artifacts/`：构建产物
- `.deploy/test-data/postgres/`：数据库数据
- `.deploy/test-data/oss/`：对象存储测试数据
- `.deploy/test-data/media/`：media 运行数据

## 相关文档

- [backend/README.md](backend/README.md)
- [frontend/README.md](frontend/README.md)
- [media/README.md](media/README.md)
- [docs/README.md](docs/README.md)

## 团队成员

孙一鸣，赵怡贤，杜宸宇，何若扬
