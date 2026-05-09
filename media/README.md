# Media Module

Media 模块用于承载 Meow 的媒体处理 runtime、任务流水线骨架和后续媒体执行能力。本阶段只提供独立 Go module、配置读取、开发态 runtime 初始化、核心接口空骨架和最小入口。

## 开发态 Runtime

默认 runtime 根目录：

```text
./.runtime
```

启动或测试时会创建：

```text
./.runtime/inputs
./.runtime/workspaces
./.runtime/objects
./.runtime/state
./.runtime/sockets
```

`.runtime` 不提交到仓库。

## 环境变量

`MEOW_MEDIA_HOME`：runtime 根目录，默认 `./.runtime`。

`MEOW_MEDIA_SOCKET_PATH`：开发态 socket 路径，默认 `./.runtime/sockets/media.sock`。

`MEOW_MEDIA_STATE_PATH`：开发态状态文件路径，默认 `./.runtime/state/media.db`。

生产环境可在部署配置中指定独立持久化目录和 socket 路径。

## 测试

```sh
cd media
go test ./...
```

## 当前阶段不包含

当前阶段不包含 FFmpeg、FFprobe、HLS 转码、字幕处理、抽帧、封面生成、OSS、UDS RPC、Protobuf、API 主服务接入和真实 Pipeline 调度。

## 后续阶段

后续阶段将在当前接口和 runtime 约定之上实现 PipelineRunner、StageScheduler 和 StageExecutor。
