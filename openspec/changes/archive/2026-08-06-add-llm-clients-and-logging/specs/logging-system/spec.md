## Purpose

建立详细的分层日志管理系统，按功能类别将日志输出到不同的文件和 appender，支持可配置的日志级别，便于问题排查和性能监控。

## ADDED Requirements

### Requirement: LLM 调用日志独立文件
系统 SHALL 将所有 LLM 调用的请求和响应摘要记录到独立的 `logs/llm-calls.log` 文件中，方便追踪 LLM 交互详情。

#### Scenario: LLM 请求记录
- **WHEN** 任何 `LlmClient` 实现发起 LLM API 调用
- **THEN** 系统在 `logs/llm-calls.log` 中记录请求概要，包括：时间戳、使用的客户端类型、模型名称、消息数量、temperature 和 maxTokens 设置

#### Scenario: LLM 响应记录
- **WHEN** LLM API 调用返回响应（成功或失败）
- **THEN** 系统在 `logs/llm-calls.log` 中记录响应概要，包括：时间戳、耗时（毫秒）、响应 token 数量（或错误信息）

### Requirement: 性能指标日志
系统 SHALL 记录 LLM 调用的性能指标（请求耗时、首 token 延迟、流式完成时间）到 `logs/performance.log` 文件中。

#### Scenario: 记录同步调用性能
- **WHEN** 同步 `chat()` 调用完成
- **THEN** 系统在 `logs/performance.log` 中记录：调用类型（sync）、模型、总耗时（ms）

#### Scenario: 记录流式调用性能
- **WHEN** 流式 `chatStream()` 调用完成
- **THEN** 系统在 `logs/performance.log` 中记录：调用类型（stream）、模型、首 token 到达时间（TTFT）、总耗时（ms）

### Requirement: 应用操作日志
系统 SHALL 将应用级操作日志（启动、退出、配置变更、对话管理）写入 `logs/paicli.log`，级别为 DEBUG 及以上；控制台输出 INFO 级别及以上日志。

#### Scenario: 应用启动日志
- **WHEN** 应用启动
- **THEN** 系统在 `logs/paicli.log` 中记录使用的 LLM 客户端类型、provider 名称、模型名称

#### Scenario: 对话操作日志
- **WHEN** 用户发起对话或清空历史
- **THEN** 系统在 `logs/paicli.log` 中记录操作类型和相关上下文

### Requirement: 可配置日志级别
系统 SHALL 支持通过 logback 配置文件或 `PaiCliConfig` 配置项动态调整各日志分类的级别。

#### Scenario: 通过 logback 配置调整 LLM 调用日志级别
- **WHEN** 管理员将 `com.yx.paicli.llm` logger 级别设为 TRACE
- **THEN** 系统输出完整的 LLM 请求体和响应体到日志文件

#### Scenario: 通过 PaiCliConfig 调整日志级别
- **WHEN** 在 `~/.paicli/config.json` 中设置 `logLevel` 配置项为 `DEBUG`
- **THEN** 系统在启动后调整相关 logger 的级别为 DEBUG

### Requirement: 日志文件滚动和保留
系统 SHALL 为 `llm-calls.log` 和 `performance.log` 配置日志滚动策略，按日期滚动并设置合理的保留策略。

#### Scenario: 日志文件按日滚动
- **WHEN** 日期变更
- **THEN** 系统自动将前一天的日志归档为带日期后缀的文件（如 `llm-calls.2026-08-05.log`）

#### Scenario: 日志文件大小和保留管理
- **WHEN** 所有 LLM 调用日志文件总大小超过 500MB 或文件保留超过 30 天
- **THEN** 系统自动删除最早的日志文件以维持磁盘空间限制
