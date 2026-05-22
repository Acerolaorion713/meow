# DataGateway 接口与边界设计

## 1. 文档目的

本文档定义 API 主服务内部 `DataGateway` 的职责边界、对外入口、命名规范和代码约束。

本文档只约束 DataGateway 本身，不定义数据库 schema、REST API、OSS、Media、Resource 或 Upload Session 的具体规则。

## 2. 模块定位

`DataGateway` 是 API 主服务内部统一的数据库访问边界。

它只访问数据库，负责约束上层服务对数据库的访问方式，并统一承接：

```text
1. 只读查询
2. 事务写入
3. 跨库数据聚合
4. 必要的数据一致性检查
```

整体调用关系：

```text
Controller
  ↓
Application Service
  ↓
DataGateway
  ↓
Repository / Mapper
  ↓
Database
```

上层 Service 不得直接访问 Mapper、Repository、JdbcTemplate 或 DataSource。

## 3. 设计原则

DataGateway 采用：

```text
框架稳定，接口渐进；
命名统一，边界不变。
```

含义：

```text
框架稳定：
  对上层只暴露 query / transaction 双入口。

接口渐进：
  不预先穷举全部方法，具体接口随上层 Service 垂直添加。

命名统一：
  方法、参数、返回值、文件名遵守统一规范。

边界不变：
  DataGateway 始终是数据库访问层，不上移为业务服务层。
```

## 4. 对外入口

DataGateway 对上层只暴露：

```text
dataGateway.query
dataGateway.transaction
```

推荐结构：

```kotlin
class DataGateway(
    val query: DataQuery,
    val transaction: DataTransaction,
)
```

禁止暴露独立 Gateway：

```text
AuthGateway
MediaGateway
ResourceGateway
HomeQueryGateway
WorkspaceQueryGateway
CommentQueryGateway
IdentityQueryGateway
```

身份、Media、Resource 等相关数据库访问可以进入 `query` / `transaction`，但不得形成独立 Gateway。

## 5. DataQuery / DataTransaction 形态

`DataQuery` 和 `DataTransaction` 是固定能力入口，不是多态扩展点。

不推荐：

```kotlin
interface DataQuery
class DefaultDataQuery : DataQuery
class CachedDataQuery : DataQuery
```

推荐：

```kotlin
class DataQuery internal constructor(...)
class DataTransaction internal constructor(...)
```

新增能力通过新增方法垂直添加，不通过继承、多实现、多态替换扩展。

参数应使用 `XxxQuery` / `XxxCommand` 对象承载，避免函数重载族。

## 6. Kotlin 扩展函数拆分

允许使用 Kotlin extension function 做物理文件拆分，避免 `DataQuery` / `DataTransaction` 文件过大。

调用形式保持：

```kotlin
dataGateway.query.findWorkspace(...)
dataGateway.transaction.approveTutorialReview(...)
```

文件命名示例：

```text
WorkspaceQueryExtensions.kt
TutorialQueryExtensions.kt
ReviewTransactionExtensions.kt
IdentityTransactionExtensions.kt
```

扩展函数只用于代码组织，不改变架构边界。

如果 transaction 使用扩展函数，真实事务边界必须由内部 executor 承接，不能依赖扩展函数本身承载 Spring AOP 事务。

## 7. 命名规范

Query 方法使用：

```text
findXxx
listXxx
existsXxx
countXxx
```

Transaction 方法使用：

```text
createXxx
updateXxx
replaceXxx
submitXxx
approveXxx
rejectXxx
completeXxx
cancelXxx
expireXxx
markXxx
upsertXxx
addXxx
removeXxx
```

避免使用：

```text
saveXxx
processXxx
handleXxx
syncXxx
manageXxx
updateStatus
```

DTO 后缀：

```text
查询入参：XxxQuery
写入入参：XxxCommand

查询返回：XxxView / XxxSummary / XxxDetail / XxxSnapshot
写入返回：XxxResult
```

Result 必须是 typed result，使用 enum 或 sealed interface，不使用字符串或 Map 表达结果分支。

## 8. 文件命名规范

Kotlin 文件统一使用 UpperCamelCase。

允许：

```text
DataGateway.kt
DataQuery.kt
DataTransaction.kt
WorkspaceQueryExtensions.kt
ReviewTransactionExtensions.kt
ContentTransactionExecutor.kt
WorkspaceReader.kt
WorkspaceAssembler.kt
```

禁止：

```text
data_gateway.kt
workspace_query.kt
tutorial_transaction.kt
review_tx.kt
gateway_utils.kt
```

包名保持小写，文件名使用 UpperCamelCase。

## 9. 实现结构建议

推荐结构：

```text
gateway/
├── DataGateway.kt
├── query/
│   ├── DataQuery.kt
│   └── XxxQueryExtensions.kt
├── transaction/
│   ├── DataTransaction.kt
│   └── XxxTransactionExtensions.kt
├── internal/
│   ├── reader/
│   ├── tx/
│   └── assembler/
└── repository/
```

`internal` 和 `repository` 只属于 DataGateway 内部实现，不得被上层 Service 引用。

## 10. 依赖约束

必须遵守：

```text
1. Controller 不得 import Mapper / Repository。
2. Service 不得 import Mapper / Repository。
3. Service 不得直接依赖 JdbcTemplate / DataSource。
4. Mapper 只能在 DataGateway 内部使用。
5. Repository 只能在 DataGateway 内部使用。
6. query 不得执行写入 SQL。
7. transaction 不得调用外部系统。
8. DataGateway 不得处理 HTTP。
9. DataGateway 不得签发或校验 Token。
10. DataGateway 不得做权限最终裁决。
11. DataQuery / DataTransaction 不得设计成多实现多态接口。
12. 不得新增独立 AuthGateway / MediaGateway / ResourceGateway。
```

## 11. 最终结论

DataGateway 通过 `query` / `transaction` 双入口约束 API 主服务对数据库的访问。

它统一处理跨库查询聚合、受控事务写入和数据一致性检查；具体方法随上层 Service 垂直添加，但始终保持：

```text
框架稳定，接口渐进；
命名统一，边界不变。
```