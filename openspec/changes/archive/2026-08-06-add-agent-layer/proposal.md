## Why

当前对话系统直接在 REPL 中调用 `LlmClient`，缺少结构化 Agent 推理层。每次对话都是"一问一答"，无法执行多步骤推理、工具调用链和 Agent 间协作。引入 Agent 层可在不改变 LLM 客户端的前提下，赋予系统自主推理、规划和协作能力，使 CLI 助手从"被动回答"升级为"主动解决问题"。

## What Changes

- 新增 `com.yx.paicli.agent` 包，采用**统一循环引擎 + 可插拔策略**架构
- 新增 **AgentLoopEngine**（核心）：统一的 Agent 推理循环引擎，驱动 LLM 调用→解析响应→执行工具→观察结果→继续推理的循环，所有 Agent 模式共用此引擎
- 新增 **AgentStrategy 接口**：对话策略抽象，ReActStrategy / PlanExecuteStrategy / MultiAgentStrategy 分别实现不同的推理模式
- 新增 **ToolCallParser**：双模式工具调用解析器，同时支持原生 Function Calling API 解析和文本格式（THOUGHT/ACTION 标记）正则解析
- 新增 **AgentStep 模型**：记录每步推理的 thought / action / observation，构成完整的推理轨迹
- 新增 **TerminationPolicy**：可插拔的终止判断策略（最大步数终止 / 连续失败终止 / 最终答案终止），支持组合
- 修改 `ConversationManager` **BREAKING**：拆解职责，Agent 层接管对话推理和工具调度，ConversationManager 仅保留会话/记忆管理
- 新增 Agent 配置项，支持在 `PaiCliConfig` 和 `application.yml` 中选择 Agent 模式和配置参数

## Capabilities

### New Capabilities

- `agent-core`: Agent 层核心基础设施，包括 AgentLoopEngine（统一循环引擎）、AgentStrategy 接口（可插拔策略）、ToolCallParser（双模式工具调用解析）、AgentStep 模型（推理步骤记录）、TerminationPolicy（可插拔终止策略）、AgentConfig 和 AgentFactory
- `react-strategy`: ReAct（Reasoning + Acting）策略实现，THOUGHT→ACTION→OBSERVATION 循环，通过 AgentLoopEngine 驱动
- `plan-execute-strategy`: Plan-Execute 策略实现，先生成执行计划（Plan），再逐步执行（Execute），支持计划修正（Replan）
- `multi-agent-strategy`: 多 Agent 协作策略实现，任务分解→Agent 委派→结果聚合，复用 AgentLoopEngine 管理每个子 Agent

### Modified Capabilities

- `conversation-loop`: REPL 循环需要适配 Agent 层接口，在保留原有直接对话模式的同时支持切换到 Agent 模式

## Impact

- **新增包**: `com.yx.paicli.agent` — 所有 Agent 相关代码
- **修改文件**: `PaicliMain3Application.java` — REPL 循环增加 Agent 模式切换
- **修改文件**: `ConversationManager.java` — 职责分离，Agent 相关逻辑迁移到 Agent 层
- **修改文件**: `PaiCliConfig.java` — 新增 Agent 模式配置项
- **依赖**: 无新增外部依赖，完全基于现有 `LlmClient`、`Tool`、`ToolsRegister` 接口构建
