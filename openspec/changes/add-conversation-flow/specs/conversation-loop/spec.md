## Purpose

提供交互式命令行对话循环，让用户能够与 LLM 进行多轮对话，支持流式输出和基本命令控制。

## ADDED Requirements

### Requirement: 交互式 REPL 循环
系统 SHALL 在启动后进入交互式命令行对话循环（REPL），持续接收用户输入并输出 LLM 响应，直到用户主动退出。

#### Scenario: 正常对话流程
- **WHEN** 用户输入一段文本并回车
- **THEN** 系统将文本发送给 LLM，并在控制台输出 LLM 的响应内容

#### Scenario: 多轮对话上下文
- **WHEN** 用户连续进行多轮对话
- **THEN** 系统 SHALL 将历史对话上下文传递给 LLM，使 LLM 能基于之前的对话内容做出相关回应

#### Scenario: 空输入处理
- **WHEN** 用户直接回车（空输入）
- **THEN** 系统 SHALL 忽略空输入，继续等待下一轮输入

### Requirement: 退出命令
系统 SHALL 支持 `/exit` 命令来终止对话循环。

#### Scenario: 使用 /exit 退出
- **WHEN** 用户输入 `/exit`
- **THEN** 系统 SHALL 输出告别信息，并优雅地退出程序（返回码 0）

### Requirement: 帮助命令
系统 SHALL 支持 `/help` 命令来显示可用命令列表。

#### Scenario: 使用 /help 查看帮助
- **WHEN** 用户输入 `/help`
- **THEN** 系统 SHALL 输出可用命令列表（包括 `/exit`、`/help`），并继续等待下一轮输入

### Requirement: 流式输出
系统 SHALL 支持流式输出 LLM 响应，在接收到每个 token 时实时打印到控制台，而非等待完整响应后一次性输出。

#### Scenario: 流式输出 LLM 响应
- **WHEN** LLM 以流式方式返回响应
- **THEN** 系统 SHALL 逐 token 将内容打印到控制台，不附加额外的换行

### Requirement: 启动信息与提示符
系统 SHALL 在启动时显示欢迎信息（包含当前使用的模型和 provider），并在每轮输入前显示提示符 `>`。

#### Scenario: 显示启动信息
- **WHEN** 程序启动并成功初始化
- **THEN** 系统 SHALL 输出包含当前 provider 和 model 名称的欢迎信息

#### Scenario: 显示输入提示符
- **WHEN** 系统等待用户输入
- **THEN** 系统 SHALL 在行首显示 `> ` 提示符

### Requirement: 错误处理与容错
系统 SHALL 在 LLM 调用失败时显示错误信息并继续运行，而非崩溃退出。

#### Scenario: API 调用失败
- **WHEN** LLM API 调用因网络或认证问题失败
- **THEN** 系统 SHALL 输出错误描述信息，并继续 REPL 循环等待下一轮输入
