## Why

当前 AgentCLI 仅支持纯文本对话，缺乏本地工具（Tool）调用能力。一个完整的 Agent 需要能够执行本地操作（如文件读写、命令执行、代码搜索等），使 AI 助手不仅能"说"还能"做"。新增 `tools` 模块将赋予 Agent 操作本地环境的能力，实现从"对话助手"到"行动代理"的升级。

## What Changes

- 新增 `com.yx.paicli.tools` 模块，定义统一的 Tool 接口和抽象
- 新增 `com.yx.paicli.tools.register.ToolsRegister` 工具注册中心，统一管理所有 Tool 实例
- 实现常见的 Agent 本地 Tool 能力，包括但不限于：
  - **文件操作类**：读取文件、写入文件、编辑文件、删除文件、列出目录
  - **命令行类**：执行 Shell/Bash 命令
  - **搜索类**：基于正则的内容搜索（Grep）、文件名匹配搜索（Glob）
  - **Web 类**：HTTP 请求获取网页内容
  - **代码分析类**：Java 源码解析（基于现有 JavaParser 依赖）
  - **数据库类**：SQLite 查询（基于现有 SQLite 依赖）
- 每个 Tool 以独立组件实现，通过 `ToolsRegister` 统一注册和发现
- **BREAKING**: 无。新增模块不影响现有对话流程

## Capabilities

### New Capabilities

- `tool-interface`: 定义 Tool 接口规范，包括工具描述、参数定义和输入输出 schema 约定
- `file-tools`: 文件系统操作工具集 —— 读取、写入、编辑、删除文件，列出目录内容
- `shell-tool`: Shell 命令执行工具 —— 在本地系统执行 Bash 命令并返回结果
- `search-tools`: 内容搜索工具集 —— 正则 grep 搜索和文件名 glob 匹配
- `web-tools`: Web 请求工具 —— HTTP 请求获取外部内容
- `code-analysis-tools`: 代码分析工具集 —— 基于 JavaParser 的源码解析
- `database-tools`: 数据库操作工具集 —— SQLite 查询执行
- `tools-register`: 工具注册中心 —— 统一管理和发现所有 Tool，提供注册、查找、执行能力

### Modified Capabilities

<!-- 无现有 capability 需要修改 -->

## Impact

- 新增包路径：`com.yx.paicli.tools` 及其子包
- 涉及依赖：复用现有 OkHttp、JavaParser、SQLite JDBC、Jackson 等依赖，无需新增外部依赖
- 上层集成：后续 `ConversationManager` 或新增的 `AgentLoop` 将调用 `ToolsRegister` 获取可用工具列表并执行工具调用
- 不影响现有对话流程（`/exit`、`/help` 命令不受影响）
