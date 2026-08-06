## Purpose

基于 OkHttp 原生 HTTP 客户端实现 `LlmClient` 接口，直接调用 OpenAI 兼容 API，提供不依赖任何 AI 框架的轻量级 LLM 调用方式。

## ADDED Requirements

### Requirement: 实现 LlmClient 接口
OkHttp 客户端 SHALL 实现 `com.yx.paicli.llm.model.LlmClient` 接口，提供 `chat`（同步）和 `chatStream`（流式）两个核心方法。

#### Scenario: 同步对话返回完整响应
- **WHEN** 调用 `chat(messages, options)` 并传入有效的消息列表和选项
- **THEN** 系统通过 OkHttp 发送 POST 请求到配置的 API endpoint，并返回 LLM 的完整响应文本

#### Scenario: 流式对话逐 token 回调
- **WHEN** 调用 `chatStream(messages, onToken, options)` 并传入有效的消息列表、回调函数和选项
- **THEN** 系统通过 OkHttp 发送 POST 请求并设置 `stream: true`，逐行解析 SSE 响应，每个 token 到达时调用 `onToken` 回调

### Requirement: 消息模型转换
OkHttp 客户端 SHALL 将内部 `ChatMessage` 列表转换为 OpenAI 兼容的 JSON 请求体格式。

#### Scenario: 正确构建 JSON 请求体
- **WHEN** 传入包含 system、user、assistant 角色的消息列表
- **THEN** 系统生成符合 OpenAI Chat Completions API 格式的 JSON 请求体，包含 `model`、`messages`、`temperature`、`max_tokens` 和 `stream` 字段

### Requirement: 错误处理
OkHttp 客户端 SHALL 处理网络错误和 API 错误响应，并抛出明确的异常信息。

#### Scenario: API 返回错误状态码
- **WHEN** LLM API 返回非 2xx 状态码（如 401、429、500）
- **THEN** 系统解析错误响应体并抛出包含状态码和错误详情的运行时异常

#### Scenario: 网络连接失败
- **WHEN** OkHttp 请求因网络问题（超时、无法连接）而失败
- **THEN** 系统抛出包含原始异常信息的运行时异常，便于上层捕获和日志记录

### Requirement: 流式 SSE 解析
OkHttp 客户端 SHALL 正确解析 SSE（Server-Sent Events）格式的流式响应，仅提取 `delta.content` 内容。

#### Scenario: 解析流式 SSE 数据行
- **WHEN** 流式响应返回 `data: {"choices":[{"delta":{"content":"你好"}}]}` 格式的 SSE 行
- **THEN** 系统提取 `"你好"` 并通过 `onToken` 回调输出，忽略 `[DONE]` 标记行
