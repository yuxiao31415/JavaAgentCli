## Why

当前项目仅实现了基于 Spring AI 的 LLM 客户端，而项目中已预留了 OkHttp 和 LangChain4j 两种实现的包结构（`llm/okhttp/` 和 `llm/langchain4j/`），但尚未实现。同时，项目缺乏灵活切换 LLM 客户端实现的能力，也没有完善的日志管理机制来追踪 LLM 调用细节和系统运行状态。此次变更为用户提供轻量级（OkHttp）和全功能（LangChain4j）两种额外的客户端选择，并允许通过配置文件灵活切换，同时建立一套完整的日志管理体系。

## What Changes

- 实现 `OkHttpLlmClient`：基于 OkHttp 原生 HTTP 客户端，直接调用 OpenAI 兼容 API，不依赖任何 AI 框架，提供最轻量级的 LLM 调用方式，支持同步和流式对话
- 实现 `LangChain4jLlmClient`：基于 LangChain4j 框架（langchain4j + langchain4j-open-ai 模块），封装 OpenAI 兼容调用，支持同步和流式对话
- 在 `PaiCliConfig` 中新增 `llmClientType` 配置项（可选值：`springai`、`okhttp`、`langchain4j`），使 `LlmClientConfig` 能根据配置动态创建对应的 `LlmClient` Bean
- 增强日志系统：建立多层级日志分类（LLM 调用日志、性能指标日志、系统操作日志），支持独立日志文件、可配置日志级别、请求/响应概要记录
- 新增 Maven 依赖：`langchain4j` 和 `langchain4j-open-ai`

## Capabilities

### New Capabilities

- `llm-client-okhttp`: 基于 OkHttp 的原生 HTTP LLM 客户端实现，直接调用 OpenAI 兼容 API，支持同步与流式对话，不引入额外 AI 框架依赖
- `llm-client-langchain4j`: 基于 LangChain4j 框架的 LLM 客户端实现，封装 OpenAI 兼容调用，支持同步与流式对话
- `llm-client-switching`: 通过配置文件 (`~/.paicli/config.json`) 中的 `llmClientType` 字段，在运行时选择使用哪个 LLM 客户端实现（springai / okhttp / langchain4j）
- `logging-system`: 详细的日志管理系统，按类别（LLM 调用、性能、系统操作）分层记录，支持独立日志文件和可配置级别

### Modified Capabilities

<!-- 无现有 capability 需要修改 -->

## Impact

- **新增文件**: `src/main/java/com/yx/paicli/llm/okhttp/OkHttpLlmClient.java`、`src/main/java/com/yx/paicli/llm/langchain4j/LangChain4jLlmClient.java`
- **修改文件**: `PaiCliConfig.java`（新增 `llmClientType` 字段）、`LlmClientConfig.java`（新增条件 Bean 创建逻辑）、`logback-spring.xml`（新增日志分类配置）、`pom.xml`（新增 langchain4j 依赖）
- **依赖变更**: 新增 `dev.langchain4j:langchain4j` 和 `dev.langchain4j:langchain4j-open-ai` 依赖
- **向后兼容**: 默认为 `springai`，现有行为不受影响
