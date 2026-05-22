# DataGateway 接口与边界设计

## 1. 文档目的

本文档定义 API 主服务内部 `DataGateway` 的职责边界、对外入口、命名规范、扩展规则与代码依赖约束。

本文档是后续实现 DataGateway 的约束依据。代码实现必须服从本文档；如果实现与本文档冲突，以本文档为准修改实现。

本文档不定义数据库 schema，不定义 REST API，不定义 OSS、Media、Resource、Upload Session 的业务规则。

---

## 2. 模块定位

`DataGateway` 是 API 主服务内部统一的数据库访问边界。

它只访问数据库，负责约束上层服务对数据库的访问方式，统一承接：

```text
1. 只读查询；
2. 事务写入；
3. 跨库数据聚合；
4. 必要的数据一致性检查。
```

`DataGateway` 不操作 OSS、Media、JWT、HTTP 或其他外部系统。

整体调用关系固定为：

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

上层 Service 只能通过 `DataGateway` 访问数据库，不得直接依赖 Mapper、Repository、JdbcTemplate 或 DataSource。

---

## 3. 设计范式

`DataGateway` 采用以下范式：

```text
框架稳定，接口渐进；
命名统一，边界不变。
```

含义如下：

```text
框架稳定：
  对上层固定暴露 query / transaction 双入口。

接口渐进：
  不一次性穷举全部方法，具体 query / transaction 方法随上层 Service 能力垂直添加。

命名统一：
  方法、入参、返回值、文件命名遵守统一规范。

边界不变：
  DataGateway 始终是数据库访问边界，不上移为业务服务层。
```

---

## 4. 职责范围

### 4.1 DataGateway 负责

```text
1. 统一数据库访问入口。
2. 约束 Service 层不得直接访问 Mapper / Repository。
3. 承接跨库只读查询与数据聚合。
4. 承接受控事务写入。
5. 执行必要的数据状态与一致性检查。
6. 为后续服务能力提供渐进式数据访问扩展方式。
```

### 4.2 DataGateway 不负责

```text
1. 不处理 HTTP 请求或响应。
2. 不承担 Controller 职责。
3. 不承担上层 Service 编排职责。
4. 不做用户认证。
5. 不做权限最终裁决。
6. 不签发或校验 JWT。
7. 不操作 OSS。
8. 不操作 Media。
9. 不调用外部系统。
10. 不执行跨库强事务。
11. 不把 Mapper 方法原样暴露给上层。
12. 不替代任何业务模块。
```

认证相关的数据读写可以进入 `DataGateway`，但不得形成 `
