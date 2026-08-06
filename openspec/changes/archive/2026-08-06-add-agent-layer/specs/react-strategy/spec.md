## Purpose

实现 AgentStrategy 接口的 ReAct（Reasoning + Acting）策略，通过系统提示词引导 LLM 以 THOUGHT→ACTION→OBSERVATION 格式输出，由 AgentLoopEngine 统一驱动循环。

## ADDED Requirements

### Requirement: ReActStrategy 策略实现
ReActStrategy SHALL 实现 AgentStrategy 接口，在 `buildMessages` 中构建包含 ReAct 格式说明和可用工具列表的系统提示词，在 `processResponse` 中通过 ToolCallParser 解析 LLM 响应并返回 CONTINUE 或 FINAL_ANSWER 指令。

#### Scenario: 构建 ReAct 系统提示词
- **WHEN** AgentLoopEngine 调用 `ReActStrategy.buildMessages(userMessage, history, steps, tools)`
- **THEN** 策略 SHALL 返回包含以下内容的完整消息列表：(1) ReAct 格式说明系统消息（THOUGHT/ACTION/FINAL_ANSWER 标记规范），(2) 可用工具列表及参数说明，(3) 对话历史，(4) 当前用户消息

#### Scenario: 解析工具调用响应
- **WHEN** LLM 响应包含 `THOUGHT: ... \n ACTION: {"tool": "read_file", "args": {...}}` 格式内容
- **THEN** `processResponse` SHALL 通过 ToolCallParser 解析出 toolName="read_file" 和参数，返回 CONTINUE 指令

#### Scenario: 解析最终答案响应
- **WHEN** LLM 响应包含 `THOUGHT: ... \n FINAL_ANSWER: 答案是...` 格式内容
- **THEN** `processResponse` SHALL 通过 ToolCallParser 解析出 type=FINAL_ANSWER，返回 FINAL_ANSWER 指令

### Requirement: ReAct 工具调用格式
ReActStrategy 的 System Prompt SHALL 定义严格的 ACTION JSON 格式规范，要求 LLM 在 ACTION 标记后输出单行 JSON：`{"tool": "工具名", "args": {"参数名": "参数值", ...}}`。

#### Scenario: 正确的工具调用格式
- **WHEN** LLM 需要调用 read_file 工具读取 /path/to/file
- **THEN** 输出 SHALL 包含 `ACTION: {"tool": "read_file", "args": {"path": "/path/to/file"}}`

#### Scenario: 格式错误处理
- **WHEN** LLM 输出的 ACTION 后不是合法的 JSON
- **THEN** ToolCallParser SHALL 返回解析错误，AgentLoopEngine 将错误信息作为 observation 反馈给 LLM 重试

### Requirement: ReAct 模式标识
ReActStrategy.getMode() SHALL 返回 "react"。

#### Scenario: 获取模式标识
- **WHEN** 调用 `strategy.getMode()`
- **THEN** 返回值为 "react"
