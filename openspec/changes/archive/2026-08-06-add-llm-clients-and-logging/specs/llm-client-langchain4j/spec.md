## Purpose

基于 LangChain4j 框架的 OpenAI 兼容模块实现 `LlmClient` 接口，提供功能丰富的 LLM 调用方式，支持同步与流式对话。

## ADDED Requirements

### Requirement: 实现 LlmClient 接口
LangChain4j 客户端 SHALL 实现 `com.yx.paicli.llm.model.LlmClient` 接口，提供 `chat`（同步）和 `chatStream`（流式）两个核心方法。

#### Scenario: 同步对话返回完整响应
- **WHEN** 调用 `chat(messages, options)` 并传入有效的消息列表和选项
- **THEN** 系统通过 LangChain4j 的 `OpenAiChatModel`（或 `ChatLanguageModel`）发送请求，并返回 LLM 的完整响应文本

#### Scenario: 流式对话逐 token 回调
- **WHEN** 调用 `chatStream(messages, onToken, options)` 并传入有效的消息列表、回调函数和选项
- **THEN** 系统通过 LangChain4j 的 `StreamingChatLanguageModel` 发送流式请求，每个 token 到达时调用 `onToken` 回调

### Requirement: 消息模型转换
LangChain4j 客户端 SHALL 将内部 `ChatMessage` 转换为 LangChain4j 的自有消息类型。

#### Scenario: 内部消息转为 LangChain4j 消息
- **WHEN** 传入包含 system、user、assistant 角色的消息列表
- **THEN** 系统将 `ChatMessage` 分别转换为 LangChain4j 对应的 `SystemMessage`、`UserMessage`、`AiMessage` 类型

### Requirement: 与 PaiCliConfig 集成
LangChain4j 客户端 SHALL 从 `PaiCliConfig` 中读取 baseUrl、apiKey、model、temperature、maxTokens 等配置来初始化。

#### Scenario: 使用配置初始化客户端
- **WHEN** 系统加载 `PaiCliConfig` 中的 provider 配置
- **THEN** LangChain4j 客户端使用对应的 baseUrl、apiKey 和 model 参数构建 `OpenAiChatModel` 或等效实例

### Requirement: 错误处理
LangChain4j 客户端 SHALL 妥善处理 API 调用异常，将框架异常转换为应用层运行时异常。

#### Scenario: LangChain4j 框架异常处理
- **WHEN** LangChain4j 在调用 API 时抛出异常（如超时、认证失败）
- **THEN** 系统捕获异常并包装为包含描述性消息的运行时异常，供上层统一处理
