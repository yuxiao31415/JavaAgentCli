## MODIFIED Requirements

### Requirement: 交互式 REPL 循环
系统 SHALL 在启动后进入交互式命令行对话循环（REPL），持续接收用户输入并输出响应，支持在直接对话模式和 Agent 模式之间切换，直到用户主动退出。

#### Scenario: 正常对话流程
- **WHEN** 用户输入一段文本并回车
- **THEN** 系统将文本发送给当前激活的对话处理器（直接 LLM 或 Agent），并在控制台输出响应内容

#### Scenario: 多轮对话上下文
- **WHEN** 用户连续进行多轮对话
- **THEN** 系统 SHALL 将历史对话上下文传递给当前对话处理器，使 LLM 能基于之前的对话内容做出相关回应

#### Scenario: 空输入处理
- **WHEN** 用户直接回车（空输入）
- **THEN** 系统 SHALL 忽略空输入，继续等待下一轮输入

#### Scenario: 切换到 Agent 模式
- **WHEN** 用户输入 `/agent react` 命令
- **THEN** 系统 SHALL 将当前对话处理器切换为 ReActAgent，后续对话使用 ReAct 推理模式

#### Scenario: 切换回直接对话模式
- **WHEN** 用户输入 `/agent off` 命令
- **THEN** 系统 SHALL 恢复为直接 LLM 对话模式（无 Agent 推理循环）

## ADDED Requirements

### Requirement: Agent 模式切换命令
系统 SHALL 支持 `/agent` 命令来管理 Agent 模式，包括启用/切换/关闭 Agent 模式以及查看当前 Agent 状态。

#### Scenario: 列出可用 Agent 模式
- **WHEN** 用户输入 `/agent list`
- **THEN** 系统 SHALL 输出所有可用的 Agent 模式：react、plan-execute、multi-agent，并标注当前激活的模式

#### Scenario: 查看当前 Agent 状态
- **WHEN** 用户输入 `/agent status`
- **THEN** 系统 SHALL 输出当前 Agent 模式、配置参数（maxSteps、autoConfirm 等）和运行状态

### Requirement: 帮助命令扩展
`/help` 命令 SHALL 包含 `/agent` 命令的使用说明和各 Agent 模式的简要描述。

#### Scenario: 显示 Agent 帮助
- **WHEN** 用户输入 `/help`
- **THEN** 系统 SHALL 在命令列表中显示 `/agent [react|plan-execute|multi-agent|off|list|status]` 及其说明
