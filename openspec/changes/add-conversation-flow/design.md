## Context

项目当前状态：
- Spring Boot 4.1.0 + Java 17，Maven 管理依赖
- `PaiCliConfig` 已完成，支持多 provider 配置（从 config.json / 环境变量 / .env 加载），提供 getApiKey()、getModel()、getBaseUrl()、getTemperature()、getMaxTokens() 等方法
- `AppConfig` 以 `@Configuration` 方式加载 `PaiCliConfig` 为 Spring Bean
- `PaicliMain3Application` 是 `CommandLineRunner`，目前仅校验 API Key 后进入空循环
- pom.xml 已引入 `spring-ai-starter-model-openai`、OkHttp、Logback、Lombok、Jackson 等依赖

设计约束：
- 以 Spring AI 作为首个 LLM 客户端实现
- 必须为 LangChain4j 和 OkHttp 实现预留明确的包位置
- 日志基于已引入的 Logback 1.5.34

## Goals / Non-Goals

**Goals:**
- 在 `PaicliMain3Application` 中实现可用的命令行对话循环
- 建立 `LlmClient` 接口抽象层，解耦对话逻辑与 LLM 调用
- 基于 Spring AI 的 `ChatClient` 实现首个 LLM 客户端
- 配置 Logback 日志系统，支持控制台 + 文件双输出

**Non-Goals:**
- 不实现 LangChain4j 或 OkHttp 的完整 LLM 客户端（仅预留包位置）
- 不实现对话历史的持久化存储（内存维护即可）
- 不实现工具调用 / Function Calling
- 不实现会话管理（多会话切换）

## Decisions

### 1. LlmClient 接口设计

**决策**: 定义 `LlmClient` 接口，包含 `chat(List<ChatMessage>, ChatOptions)` 和 `chatStream(List<ChatMessage>, Consumer<String>, ChatOptions)` 两个方法。

**备选方案**:
- 使用 Spring AI 的 `ChatModel` 直接作为接口 → 拒绝，因为这会绑定到 Spring AI，违背多实现的目标
- 使用 Java `Flow` API 实现流式 → 拒绝，过于复杂，回调模式更适合命令行实时输出

**理由**: 回调式的 `Consumer<String>` 在命令行场景中最为直接——每个 token 到达时立即 `System.out.print`，无需管理背压。

### 2. 消息模型

**决策**: 自定义 `ChatMessage`（role + content）和 `ChatOptions`（temperature, maxTokens, model），而非直接使用 Spring AI 的类型。

**备选方案**:
- 直接使用 Spring AI 的 `Message` / `ChatOptions` → 拒绝，污染上层抽象
- 使用 `Map<String, String>` → 拒绝，类型不安全

**理由**: 自定义模型保持接口层零外部依赖，每个实现类内部负责类型转换。

### 3. Spring AI 集成方式

**决策**: 使用 `spring-ai-starter-model-openai` 的自动配置创建 `OpenAiChatModel` Bean，`SpringAiLlmClient` 注入该 Bean 并包装。

**理由**: Spring AI 2.0 的 OpenAI starter 兼容 OpenAI 兼容 API（如 GLM），自动装配 `OpenAiChatModel`，只需在 `application.properties` 或通过 `@Bean` 注入 baseUrl 和 apiKey 即可。PaiCliConfig 已经提供了这些值。

### 4. 包结构

**决策**:
```
com.yx.paicli
├── config          (已有)
├── llm
│   ├── model       — ChatMessage, ChatOptions, LlmClient 接口
│   ├── springai    — SpringAiLlmClient（当前实现）
│   ├── langchain4j — 预留：LangChain4j 实现（仅 package-info.java）
│   └── okhttp      — 预留：OkHttp 实现（仅 package-info.java）
├── conversation
│   └── ConversationManager — 对话历史管理（内存中的 List<ChatMessage>）
└── PaicliMain3Application.java
```

**理由**: 按 LLM 客户端类型分子包，新增实现只需在对应子包添加代码。预留包用 `package-info.java` 标注意图。

### 5. 对话历史管理

**决策**: `ConversationManager` 类内部维护 `List<ChatMessage>`，支持添加消息、获取历史、清除历史。每次调用 LLM 时将完整历史传递给 `LlmClient`。

**理由**: 内存维护足够满足当前简单对话需求。后续可扩展持久化策略。

### 6. 日志配置

**决策**: 使用 `logback-spring.xml`（而非 application.properties）配置，利用 Spring Profile 支持。

**理由**: XML 配置提供更精细的控制（滚动策略、保留策略、包级别日志级别）。文件名使用 `logback-spring.xml` 而非 `logback.xml`，可以利用 Spring 的 `springProfile` 标签实现环境差异化。

### 7. LlmClient Bean 的创建策略

**决策**: 通过 `@Configuration` 类创建 `LlmClient` Bean，根据 `PaiCliConfig` 动态配置 `OpenAiChatModel` 的 baseUrl 和 apiKey，不依赖 `application.properties`。

**理由**: `PaiCliConfig` 是配置的唯一数据源，避免在 `application.properties` 中重复配置。Spring AI 的 `OpenAiChatModel` 可以通过 Builder 或构造函数传入自定义的 `OpenAiApi`。

## Risks / Trade-offs

- **[风险] Spring AI 2.0 API 稳定性**: Spring AI 2.0 是较新版本，API 可能在未来有小幅调整 → 通过 `SpringAiLlmClient` 隔离变更，上层代码不直接依赖 Spring AI 类型
- **[风险] GLM 兼容性**: 使用 OpenAI starter 对接 GLM 等兼容 API，可能存在细微差异 → `ChatOptions` 中预留 model 字段，通过 PaiCliConfig 控制；Spring AI OpenAI starter 已验证支持 OpenAI 兼容协议
- **[取舍] 回调式流式 vs Reactive**: 选择回调式而非 Reactive Streams → 对命令行场景完全足够，未来如需 Reactive 可新增方法重载
