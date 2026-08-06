## Purpose

定义 LLM 客户端的统一抽象接口，使上层对话逻辑与具体 LLM 调用实现解耦，支持多种底层实现（Spring AI、LangChain4j、OkHttp）的切换和扩展。

## ADDED Requirements

### Requirement: LlmClient 统一接口
系统 SHALL 定义 `LlmClient` 接口，声明同步对话方法 `chat` 和流式对话方法 `chatStream`，所有 LLM 客户端实现必须实现此接口。

#### Scenario: 同步对话调用
- **WHEN** 上层代码调用 `chat(messages, options)` 方法
- **THEN** 系统 SHALL 返回 LLM 的完整响应文本

#### Scenario: 流式对话调用
- **WHEN** 上层代码调用 `chatStream(messages, options)` 方法
- **THEN** 系统 SHALL 以流式回调方式逐 token 返回 LLM 响应

### Requirement: ChatMessage 消息模型
系统 SHALL 定义 `ChatMessage` 数据类，包含角色（system / user / assistant）和内容字段，用于在 LLM 客户端与上层之间传递对话消息。

#### Scenario: 构建用户消息
- **WHEN** 创建一条 role 为 "user" 的 ChatMessage
- **THEN** 该消息的 role 字段 SHALL 为 "user"，content 字段为用户输入的文本

#### Scenario: 构建系统消息
- **WHEN** 创建一条 role 为 "system" 的 ChatMessage
- **THEN** 该消息的 role 字段 SHALL 为 "system"，content 字段为系统提示词

### Requirement: ChatOptions 配置模型
系统 SHALL 定义 `ChatOptions` 数据类，包含 temperature、maxTokens、model 等可配置参数，用于控制每次 LLM 调用的行为。

#### Scenario: 使用默认参数
- **WHEN** 使用无参构造创建 ChatOptions
- **THEN** temperature 默认值为 0.7，maxTokens 默认值为 8192

#### Scenario: 覆盖特定参数
- **WHEN** 设置 ChatOptions 的 temperature 为 0.3
- **THEN** LLM 调用 SHALL 使用 temperature=0.3

### Requirement: Spring AI 实现
系统 SHALL 提供 `SpringAiLlmClient`，基于 Spring AI 的 `ChatClient` 实现 `LlmClient` 接口，对接 PaiCliConfig 中的 provider 配置。

#### Scenario: Spring AI 同步调用
- **WHEN** 使用 SpringAiLlmClient 调用 `chat` 方法
- **THEN** 系统 SHALL 使用 Spring AI ChatClient 发送请求，并返回 LLM 响应文本

#### Scenario: Spring AI 流式调用
- **WHEN** 使用 SpringAiLlmClient 调用 `chatStream` 方法
- **THEN** 系统 SHALL 使用 Spring AI 的流式 API 逐 token 回调内容

### Requirement: 实现可扩展性
`LlmClient` 接口的包结构 SHALL 为 LangChain4j 和 OkHttp 实现预留清晰的位置，新增实现只需添加新模块并实现接口，无需修改现有代码。

#### Scenario: 新增 LLM 客户端实现
- **WHEN** 开发者新增一个实现 `LlmClient` 接口的类
- **THEN** 上层对话逻辑 SHALL 无需任何修改即可使用新实现
