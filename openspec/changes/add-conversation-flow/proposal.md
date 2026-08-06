## Why

当前 `PaicliMain3Application` 只是一个空壳——它能加载配置、校验 API Key，但没有任何实际的对话能力。用户需要一个可交互的命令行对话界面，能够与 LLM 进行多轮对话。这是 AgentCLI 从"配置管理"迈向"可用工具"的第一步。

## What Changes

- 在 `PaicliMain3Application` 中实现交互式命令行对话循环（REPL）
- 引入 `LlmClient` 抽象接口，定义统一的 LLM 调用契约（chat、chatStream）
- 基于 Spring AI 实现首个 `LlmClient`：`SpringAiLlmClient`，对接已配置的 `spring-ai-starter-model-openai`
- 为后续 LangChain4j、OkHttp 实现预留接口位置（在包结构中明确分离）
- 引入 Logback 日志管理系统，配置控制台 + 文件双输出，按日期滚动
- 对话历史在内存中维护，支持上下文传递

## Capabilities

### New Capabilities

- `conversation-loop`: 交互式命令行对话循环，支持多轮对话、流式输出、`/exit` 和 `/help` 命令
- `llm-client-abstraction`: LLM 客户端抽象层，定义 `LlmClient` 接口，Spring AI 为首个实现，LangChain4j 和 OkHttp 为后续实现预留
- `logging-system`: 基于 Logback 的日志管理系统，支持分级输出、文件按日期滚动、控制台彩色日志

### Modified Capabilities

<!-- 无现有 spec 需要修改 -->

## Impact

- **核心文件**: `PaicliMain3Application.java` — 从空壳变为完整 REPL 对话入口
- **新增包**: `com.yx.paicli.llm` — LLM 客户端抽象及实现
- **新增包**: `com.yx.paicli.conversation` — 对话管理与历史记录
- **新增配置**: `src/main/resources/logback-spring.xml` — 日志配置
- **依赖变更**: 新增 `spring-boot-starter-logging`（已通过 spring-boot-starter 传递引入），无需额外添加 Maven 依赖
