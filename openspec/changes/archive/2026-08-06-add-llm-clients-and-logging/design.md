## Context

项目已有 `SpringAiLlmClient` 实现，并预留了 `llm/okhttp/` 和 `llm/langchain4j/` 包（仅有 `package-info.java` 占位）。`LlmClientConfig` 当前硬编码创建 `SpringAiLlmClient` Bean，没有切换机制。日志系统已有基本的 logback 配置（CONSOLE + FILE），但不区分 LLM 调用日志和性能日志。

`pom.xml` 已有 OkHttp 4.12.0 依赖（用于 Spring AI 的 HTTP 客户端），无需新增。LangChain4j 依赖需要新增。Jackson 已就绪，用于 OkHttp 客户端的 JSON 序列化。

## Goals / Non-Goals

**Goals:**
- 实现 `OkHttpLlmClient` 和 `LangChain4jLlmClient`，均实现 `LlmClient` 接口
- 通过 `PaiCliConfig` 的 `llmClientType` 字段切换客户端，支持系统属性和环境变量覆盖
- 建立分类日志体系：LLM 调用日志 (`llm-calls.log`)、性能日志 (`performance.log`)、应用日志 (`paicli.log`)
- 保持向后兼容：默认 `springai`，现有功能不受影响

**Non-Goals:**
- 不实现运行时动态切换客户端（仅启动时选择，无需重启时不中断服务的能力）
- 不实现 `LlmClient` 接口变更（现有签名保持不变）
- 不引入新的外部日志框架（继续使用 Logback + SLF4J）

## Decisions

### 1. OkHttpLlmClient：直接 HTTP + Jackson 序列化

**选择**：使用 OkHttp 直接构造 HTTP 请求，用 Jackson 手动构建 JSON 请求体和解析响应体。

**替代方案**：
- 使用 Retrofit：增加额外依赖，对于简单的 OpenAI API 调用过于重量级
- 使用 Spring RestClient：与 Spring AI 绑定的 HTTP 层混用，不够独立

**理由**：项目已有 OkHttp 和 Jackson 依赖，零额外成本。直接 HTTP 调用是最轻量级的方式，也是包注释所描述的"不依赖任何 AI 框架"的最佳实现。

### 2. LangChain4jLlmClient：使用 langchain4j-open-ai 模块

**选择**：使用 `langchain4j-open-ai` 模块的 `OpenAiChatModel`（同步）和 `OpenAiStreamingChatModel`（流式）。

**替代方案**：
- 使用 langchain4j 核心 API (`ChatLanguageModel` / `StreamingChatLanguageModel`) + 自定义 HTTP 层：更灵活但是增加不必要的复杂度
- 使用 langchain4j 的 `open-ai` 模块但仅代理核心接口：可以工作但失去了直接使用 `OpenAiChatModel` 的便利性

**理由**：`langchain4j-open-ai` 模块直接支持 OpenAI 兼容 API，只需配置 baseUrl 即可指向任何兼容服务。项目已配置支持多种 provider（glm 等），这种灵活性是必需的。

### 3. 客户端切换：配置驱动 + Spring 条件注解

**选择**：在 `PaiCliConfig` 中添加 `llmClientType` 字段，`LlmClientConfig` 根据此值通过编程方式（`@Bean` 方法内 switch）创建对应的 `LlmClient` 实现。

**替代方案**：
- `@ConditionalOnProperty`：需要三个独立的 `@Bean` 方法和条件注解，当条件不满足时方法仍需返回 null 或 dummy，不够优雅
- Spring profiles：无法与 `PaiCliConfig` 的配置加载方式集成，需要额外配置
- 工厂模式 + `@ConditionalOnMissingBean`：每个实现注册自己的 Bean，但需要三个 Configuration 类

**理由**：编程方式最直接 — 在 `LlmClientConfig.llmClient()` 方法内读取 `config.getLlmClientType()` 并 switch 创建对应实例。代码集中在一个方法内，易于理解和维护。Spring AI 依赖始终存在（`OpenAIClient` 等 Bean），编程方式可以按需跳过。

### 4. 日志架构：多 Appender 分层

**选择**：扩展 `logback-spring.xml`，新增两个 RollingFileAppender（`LLM_CALLS` 和 `PERFORMANCE`），通过 logger name 前缀分类路由。

- `com.yx.paicli.llm` → 输出到 `llm-calls.log`（LLM 调用日志）
- `com.yx.paicli.llm.performance` → 输出到 `performance.log`（性能指标）
- `com.yx.paicli` → 输出到 `paicli.log`（应用日志，现有）
- 控制台 → INFO 级别，彩色格式（现有）

**替代方案**：
- 使用 Logback 的 SiftingAppender：不支持基于 logger name 的路由
- 使用 Markers 区分：需要在每个日志语句中指定 Marker，侵入性强
- 使用 AOP 拦截器自动记录：增加复杂度，不够透明

**理由**：基于 logger name 的分类是 Logback 的原生能力，通过 `<logger>` 元素的 `additivity` 和 `appender-ref` 控制路由。LLM 客户端代码中使用 `LoggerFactory.getLogger(getClass())` 自然获得对应的 logger name，无需额外标记。性能日志通过创建一个专用的 `PerformanceLogger` 类实现。

### 5. PaiCliConfig 新增字段设计

**选择**：在 `PaiCliConfig` 顶级添加 `llmClientType`（String，默认 "springai"）和 `logLevel`（String，默认 null 表示不覆盖）。

**理由**：这两个是跨 provider 的全局配置，放在顶级比放在每个 `ProviderConfig` 中更合理。客户端类型和日志级别与特定的 LLM provider 无关。

## Risks / Trade-offs

- **LangChain4j 版本兼容性**：langchain4j 1.0.x 版本 API 可能在未来有 breaking changes。→ 锁定具体版本号，后续升级时统一处理。
- **OkHttp 流式解析健壮性**：SSE 格式可能因不同 OpenAI 兼容服务有细微差异。→ 对流式解析做宽松容错处理（跳过无法解析的行而非中断流）。
- **Bean 依赖耦合**：Spring AI 的 `OpenAIClient` 和 `OpenAiChatModel` Bean 在所有模式下都会被创建，即使选择 OkHttp 或 LangChain4j。→ 这是可接受的，因为 Spring AI 依赖已经存在，仅创建 Bean 不发起网络请求。后续可优化为条件创建。
- **日志磁盘占用**：LLM 调用日志可能快速增长。→ 设置 30 天保留和 500MB 总大小上限（llm-calls + performance），与现有 paicli.log 的 1GB/30 天策略一致。

## Migration Plan

1. 新增 `LlmClientType` 枚举和 PaiCliConfig 字段，默认 `springai`
2. 实现 `OkHttpLlmClient` 和 `LangChain4jLlmClient`
3. 修改 `LlmClientConfig` 根据 `llmClientType` 选择创建 Bean
4. 更新 `logback-spring.xml` 新增分类日志
5. 更新 `pom.xml` 新增 langchain4j 依赖
6. 测试：分别使用三种客户端类型启动，验证对话功能和日志输出

**回滚**：将 `llmClientType` 设为 `springai`（或不设置）即恢复到原有行为。新增依赖不影响现有功能。
