## Why

`SpringAiLlmClient` 当前直接依赖 `ChatClient`（Spring AI 的上层包装类），而 `LangChain4jLlmClient` 直接依赖底层的 `OpenAiChatModel` + `OpenAiStreamingChatModel`。这种不对称导致两个问题：(1) `SpringAiLlmClient` 无法直接控制模型级 API，缺乏性能日志、超时控制等能力；(2) 两个实现的架构不一致，增加维护成本。将 `SpringAiLlmClient` 重构为直接使用 Spring AI 的 `OpenAiChatModel`，与 `LangChain4jLlmClient` 形成对称架构，同时补齐日志和错误处理。

## What Changes

- **重构 `SpringAiLlmClient` 构造函数**：将依赖从 `ChatClient` 改为 `org.springframework.ai.openai.OpenAiChatModel`，对称于 `LangChain4jLlmClient` 使用 `OpenAiChatModel` 的模式
- **重写 `chat()` 方法**：使用 `OpenAiChatModel.call(Prompt)` 替代 `ChatClient.prompt().messages().call().content()`，增加 try-catch 错误处理
- **重写 `chatStream()` 方法**：使用 `OpenAiChatModel.stream(Prompt)` 替代 `ChatClient` 流式 API，增加 TTFT 追踪和超时控制
- **添加性能日志**：集成 `PerformanceLogger` 记录同步/流式调用的耗时指标，与 LangChain4j 版本一致
- **更新 `LlmClientConfig`**：移除 `ChatClient` Bean 创建（如不再需要），`SpringAiLlmClient` 直接注入 `OpenAiChatModel`
- **消息转换逻辑保持**：`convertMessages()` 方法保持内部逻辑不变，但适配 `OpenAiChatModel` 所需的 `Prompt` / `Message` 类型

## Capabilities

### New Capabilities

（无新增能力 — 此变更为纯内部重构，不引入新的外部行为）

### Modified Capabilities

（无需求变更 — 现有 spec 中 `SpringAiLlmClient` 实现 `LlmClient` 接口的行为不变，spec 中提及的 `ChatClient` 为实现细节，不影响行为规格）

## Impact

- **修改文件**：`SpringAiLlmClient.java`（核心重构）、`LlmClientConfig.java`（调整 Bean 注入）
- **删除 Bean**：`ChatClient` Bean 可能不再需要（确认无其他依赖后移除）
- **测试影响**：`SpringAiLlmClient` 的单元测试需适配新的构造函数签名
- **不涉及**：上层对话逻辑、`LlmClient` 接口、配置项、pom.xml 依赖均不受影响
