## Purpose

提供本地 Shell 命令执行能力，使 Agent 能够在用户系统中运行命令行操作并获取执行结果。

## ADDED Requirements

### Requirement: 执行 Shell 命令
系统 SHALL 提供执行 Shell/Bash 命令的工具。该工具接受命令字符串作为输入参数，执行命令并返回标准输出（stdout）、标准错误（stderr）和退出码。

#### Scenario: 执行简单命令
- **WHEN** Agent 请求执行一个简单的 Shell 命令（如 `ls` 或 `dir`）
- **THEN** 系统执行该命令并返回 stdout 内容和退出码 0

#### Scenario: 执行失败的命令
- **WHEN** Agent 请求执行一个不存在的命令或命令执行失败
- **THEN** 系统返回非零退出码和 stderr 错误信息

### Requirement: 命令执行超时
系统 SHALL 支持命令执行超时设置。默认超时时间 SHALL 为一个合理值（如 120 秒），且 SHALL 支持自定义超时时间。

#### Scenario: 命令在超时前完成
- **WHEN** 命令在指定的超时时间内完成执行
- **THEN** 系统返回命令的完整输出

#### Scenario: 命令执行超时
- **WHEN** 命令执行时间超过指定的超时时间
- **THEN** 系统终止命令执行并返回超时错误信息

### Requirement: 工作目录支持
系统 SHALL 支持指定命令执行的工作目录。未指定时使用当前进程的工作目录。

#### Scenario: 在指定目录执行命令
- **WHEN** Agent 指定了工作目录参数
- **THEN** 命令在该指定目录下执行

### Requirement: 安全约束
系统 SHALL 包含基本的安全约束机制，对于可配置的危险命令列表中的命令 SHALL 拒绝执行或要求确认。

#### Scenario: 执行危险命令被拒绝
- **WHEN** Agent 尝试执行被标记为危险的命令
- **THEN** 系统返回拒绝执行的提示信息

#### Scenario: 执行安全命令
- **WHEN** Agent 尝试执行未被标记为危险的普通命令
- **THEN** 系统正常执行命令
