## 1. 重构 SpringAiLlmClient

- [x] 1.1 将构造函数参数从 `ChatClient` 改为 `org.springframework.ai.openai.OpenAiChatModel`，移除 `ChatClient` 字段，添加 `OpenAiChatModel` 字段
- [x] 1.2 重写 `chat()` 方法：使用 `chatModel.call(new Prompt(messages, springOptions))` 替代 `ChatClient` Fluent API，提取模型名称，添加 `PerformanceLogger.logSyncCall()` 和 try-catch 错误处理
- [x] 1.3 重写 `chatStream()` 方法：使用 `chatModel.stream(new Prompt(messages, springOptions))` 配合 `Flux.subscribe()` 适配 `Consumer<String>` 回调模式，添加 TTFT 追踪、`PerformanceLogger.logStreamCall()` 和超时控制
- [x] 1.4 新增 `convertOptions(ChatOptions)` 辅助方法，将内部 `ChatOptions` 映射为 `OpenAiChatOptions`（temperature、maxTokens、model）
- [x] 1.5 将日志级别从 `log.debug` 提升到 `log.info`，日志格式与 `LangChain4jLlmClient` 保持一致

## 2. 更新 LlmClientConfig

- [x] 2.1 检查 `ChatClient` Bean 是否有其他消费者（全局搜索引用）
- [x] 2.2 如无其他消费者，移除 `ChatClient chatClient()` Bean 定义及相关 import
- [x] 2.3 修改 `llmClient()` 方法中 `SpringAiLlmClient` 的创建：`new SpringAiLlmClient(openAiChatModel)` 替代 `new SpringAiLlmClient(chatClient)`

## 3. 验证

- [x] 3.1 执行 `mvn compile` 确保编译通过
- [x] 3.2 确认 `SpringAiLlmClient` 与 `LangChain4jLlmClient` 结构对称（注入模型类、日志模式、错误处理模式一致）
- [x] 3.3 手动启动应用，使用 Spring AI 模式发送一条消息，确认功能正常且性能日志输出正确
