## Context

当前两个 LLM 客户端实现在内部架构上不对称：

| 方面 | LangChain4jLlmClient | SpringAiLlmClient (当前) |
|---|---|---|
| 注入依赖 | `OpenAiChatModel` + `OpenAiStreamingChatModel` | `ChatClient`（上层包装） |
| 性能日志 | `PerformanceLogger` 完整追踪 | 仅 debug 日志 |
| 错误处理 | try-catch + 超时 | `.doOnError()` 日志 |
| 流式追踪 | TTFT + 总耗时 | 无 |

`ChatClient` 是 Spring AI 对 `OpenAiChatModel` 的上层封装，提供了 Fluent API 但屏蔽了底层模型信息（如 model name），且不便于注入 `PerformanceLogger`。从 `LlmClientConfig` 可以看到 `ChatClient` 的构建方式是：`ChatClient.builder(chatModel).build()`——本质上只是对 `OpenAiChatModel` 的薄封装。

Spring AI 2.0.0 的 `OpenAiChatModel`（`org.springframework.ai.openai` 包）实现了 `ChatModel` 接口，提供：
- `call(Prompt)` → `ChatResponse` — 同步调用
- `stream(Prompt)` → `Flux<ChatResponse>` — 响应式流式调用
- `getOptions()` → 获取模型名称、temperature 等配置

## Goals / Non-Goals

**Goals:**
- 将 `SpringAiLlmClient` 的依赖从 `ChatClient` 改为 `OpenAiChatModel`，与 `LangChain4jLlmClient` 形成对称架构
- 补齐性能日志（`PerformanceLogger`），记录同步耗时、流式 TTFT 和总耗时
- 补齐错误处理（try-catch 包裹 + 超时控制）
- 日志级别从 debug 提升到 info，与 LangChain4j 版本一致

**Non-Goals:**
- 不修改 `LlmClient` 接口
- 不修改 `ChatMessage`、`ChatOptions` 模型
- 不修改配置项 `PaiCliConfig`
- 不引入新的 Maven 依赖
- 不修改 LangChain4j 或 OkHttp 实现

## Decisions

### Decision 1: 直接注入 `OpenAiChatModel` 而非保留 `ChatClient`

**选择**：`SpringAiLlmClient` 构造函数参数从 `ChatClient` 改为 `org.springframework.ai.openai.OpenAiChatModel`。

**理由**：
- `ChatClient` 本质是对 `OpenAiChatModel` 的包装，移除中间层不损失功能
- `OpenAiChatModel.getOptions()` 可获取模型名称，用于性能日志（当前 `ChatClient` 无法获取）
- Spring AI 的 `OpenAiChatModel` 同时支持 `call()` 和 `stream()`，不需要像 LangChain4j 那样拆分为两个 Bean

**备选方案（拒绝）**：保留 `ChatClient` 注入，通过 `ChatClient` 内部访问 `OpenAiChatModel`。
- 拒绝理由：`ChatClient` 不暴露底层 `OpenAiChatModel` 引用，无法获取模型信息

### Decision 2: `LlmClientConfig` 中移除 `ChatClient` Bean

**选择**：如果 `ChatClient` 没有其他消费者，直接移除该 Bean 定义。

**理由**：
- 减少 Spring 容器中的无用 Bean
- `SpringAiLlmClient` 直接使用已有的 `openAiChatModel` Bean（当前 `chatClient()` 方法的参数源）

**迁移**：`llmClient()` 方法中 `SpringAiLlmClient` 的构造从 `new SpringAiLlmClient(chatClient)` 改为 `new SpringAiLlmClient(openAiChatModel)`。

### Decision 3: 同步调用使用 `call(Prompt)` 替代 Fluent API

**选择**：`chatModel.call(new Prompt(springMessages, options))` 替代 `chatClient.prompt().messages(...).call().content()`。

**理由**：
- 参数化方式更直观，与 LangChain4j 的 `chatModel.chat(lcMessages)` 风格一致
- `ChatResponse` 对象提供更丰富的响应信息（metadata、token usage）

### Decision 4: 消息转换逻辑复用

**选择**：保留 `convertMessages()` 方法，输出类型从 `List<Message>` 改为 `List<org.springframework.ai.chat.messages.Message>`，与 `Prompt` 构造函数兼容。

**理由**：Spring AI 的 `Prompt` 构造函数接受 `List<Message>`，当前转换逻辑无需大改。

## Risks / Trade-offs

- **风险**：`ChatClient` 可能有自动配置的观测（observation）、重试等特性 → **缓解**：这些特性在 `OpenAiChatModel` 层面也支持，Spring AI 自动配置会正确初始化
- **风险**：`OpenAiChatModel.stream()` 返回 `Flux<ChatResponse>`（Reactor 响应式流），与当前 `Consumer<String>` 回调模式不同 → **缓解**：使用 `Flux.subscribe()` 适配回调模式，与 LangChain4j 版本的 `StreamingChatResponseHandler` 对应
- **风险**：构造 `Prompt` 对象需要将 `ChatOptions` 映射为 Spring AI 的 `OpenAiChatOptions` → **缓解**：在 `convertMessages` 之外增加 `convertOptions` 辅助方法

## Migration Plan

1. 修改 `SpringAiLlmClient.java`：替换构造函数、重写 `chat()`/`chatStream()`
2. 修改 `LlmClientConfig.java`：移除 `ChatClient` Bean，更新 `llmClient()` 方法中的构造调用
3. 编译验证 `mvn compile`
4. 手动功能验证（启动应用，确认 Spring AI 模式正常工作）
5. 无需数据迁移，无需回滚方案
