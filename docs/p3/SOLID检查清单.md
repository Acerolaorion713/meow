# SOLID检查表



## 1.AI生成类图

```mermaid
classDiagram
    %% 核心实体类
    class User {
        +Long id
        +String username
        +Enum role
        +JSONB interestWeights
        +login()
        +updateWeights()
    }

    class Tutorial {
        +Long id
        +String title
        +String videoUrl
        +String rawMarkdown
        +Long creatorId
        +List~Step~ steps
        +parseMarkdown()
    }

    class Step {
        +String stepId
        +String title
        +String content
        +Double startTime
        +Double endTime
        +List~String~ prerequisites
        +JSONB codeBlocks
        +JSONB resources
        +Boolean isLocked
    }

    class StepStatus {
        +Long id
        +Long userId
        +String stepId
        +Enum status
        +DateTime lastUpdated
        +updateStatus()
    }

    class Note {
        +Long id
        +Long userId
        +String stepId
        +Double timestamp
        +String content
        +export()
    }

    class Collection {
        +Long id
        +String name
        +List~Long~ tutorialIds
        +reorderTutorials()
    }

    %% 执行引擎与协议逻辑
    class ExecutionEngine {
        +Enum currentMode
        +VideoPlayer player
        +syncStep()
        +switchMode(Mode)
        +checkDependencyUnlock()
    }

    class MarkdownParser {
        +ProtocolSchema schema
        +parse(String md) StepList
        +extractChecklist(StepList)
    }

    %% 枚举定义
    class Mode {
        <<enumeration>>
        IMMERSIVE
        FOLLOW
        DOING
        RECOVERY
    }

    class Status {
        <<enumeration>>
        NOT_STARTED
        IN_PROGRESS
        COMPLETED
        STUCK
        SKIPPED
    }

    %% 关系定义
    User "1" --o "*" Tutorial : Creates
    User "1" --o "*" Note : Writes
    User "1" --o "*" StepStatus : Owns
    
    Tutorial "1" *-- "*" Step : Contains (Composition)
    Step "*" -- "*" Step : Prerequisites (Self-Reference)
    
    Collection "1" --o "*" Tutorial : Aggregates
    
    ExecutionEngine ..> Tutorial : Operates on
    ExecutionEngine ..> Mode : Uses
    StepStatus ..> Status : Uses
    
    MarkdownParser ..> Step : Generates
    Tutorial ..> MarkdownParser : Processed by
```

## 2.SOLID逐条检查

| SOLID 原则       | 检查问题                              | AI设计是否违反       | 违反说明                                                     | 修正方案                                                     |
| ---------------- | ------------------------------------- | -------------------- | ------------------------------------------------------------ | ------------------------------------------------------------ |
| **S - 单一职责** | 有没有类承担了过多职责？              | **是，严重违反**     | 1. `Tutorial` 同时做数据承载 + Markdown 解析2. `ExecutionEngine` 同时做同步、模式切换、依赖解锁、播放器控制3. `User` 同时管理身份 + 兴趣权重 + 业务方法 | 严格拆分职责：・Tutorial 只存数据・MarkdownParser 独立做解析・同步 / 状态 / 控制拆为专用 Service・User 只负责身份 |
| **O - 开闭原则** | 新增模式 / 步骤类型是否要改原有代码？ | **是，严重违反**     | 新增模式、步骤、解析规则必须修改 `ExecutionEngine`、`MarkdownParser`、`Tutorial`，不满足 “对扩展开放” | 使用策略模式 / 接口扩展：・Mode 可扩展・Parser 可插件化・Service 不修改只新增 |
| **L - 里氏替换** | 子类能否安全替换父类？                | **无继承 ， 不违反** | 无继承体系，无父类子类关系                                   | 保持无强制继承，避免破坏契约                                 |
| **I - 接口隔离** | 接口是否太 “胖”，包含无用方法？       | **是，违反**         | `ExecutionEngine`、`MarkdownParser` 功能过多，所有调用方被迫依赖不需要的方法 | 拆分为细粒度接口：• SyncService• ModeService• ParserService调用方按需依赖 |
| **D - 依赖倒转** | 高层是否依赖低层具体实现？            | **是，严重违反**     | `Tutorial` 直接依赖 `MarkdownParser``ExecutionEngine` 直接依赖具体类与实体**全是硬编码依赖，没有依赖抽象** | 全部依赖抽象 / 接口：・Parser 面向接口・Engine 依赖接口・Service 依赖网关 / 抽象 |

AI给出的实现存在许多问题，约有4个较大的部分违背了SOLID原则，我们人工对这些点进行了相应的修正。
