## Purpose

实现 AgentStrategy 接口的多 Agent 协作策略，将复杂任务分解为子任务并委派给多个专业 Agent 并行或串行执行，通过 Orchestrator 统一调度和结果聚合，每个子 Agent 复用 AgentLoopEngine 进行推理。

## ADDED Requirements

### Requirement: MultiAgentStrategy 策略实现
MultiAgentStrategy SHALL 实现 AgentStrategy 接口，在 `buildMessages` 中构建任务分解提示词，在 `processResponse` 中解析子任务分配、调度执行并聚合结果。

#### Scenario: 任务分解
- **WHEN** MultiAgentStrategy 收到跨领域用户任务
- **THEN** 策略 SHALL 通过 LLM 将任务分解为 SubTask 列表，每个 SubTask 包含描述、依赖关系和指派给哪个 SpecialistAgent

#### Scenario: 子任务调度
- **WHEN** 子任务列表生成完毕
- **THEN** 策略 SHALL 根据 ExecutionStrategy（PARALLEL / SEQUENTIAL / DEPENDENCY_GRAPH）调度执行各子任务

#### Scenario: 结果聚合
- **WHEN** 所有子任务完成
- **THEN** 策略 SHALL 通过 LLM 将各子任务结果合并为统一综合响应，返回 FINAL_ANSWER

### Requirement: SpecialistAgent 专业 Agent 定义
系统 SHALL 支持定义 SpecialistAgent，包含 name（名称）、role（角色描述）、systemPrompt（系统提示词）、allowedTools（允许使用的工具名称列表，为空表示全部可用）和 strategy（使用的 AgentStrategy，默认 ReActStrategy）。

#### Scenario: 创建受限工具集 Agent
- **WHEN** 定义 SpecialistAgent 并设置 allowedTools=["read_file", "grep", "glob"]
- **THEN** 该 Agent 执行时 SHALL 仅能使用 read_file、grep、glob 三个工具

#### Scenario: 工具权限隔离
- **WHEN** 受限 Agent 尝试调用不在 allowedTools 列表中的工具
- **THEN** ToolCallParser 或 AgentLoopEngine SHALL 在解析后拒绝执行，返回权限不足的 observation

### Requirement: 执行策略
MultiAgentStrategy SHALL 支持三种 ExecutionStrategy：
- **PARALLEL**: 所有无依赖子任务同时提交到线程池执行
- **SEQUENTIAL**: 按声明顺序逐个执行
- **DEPENDENCY_GRAPH**: 根据 SubTask.dependsOn 构建 DAG，拓扑排序后按层级并行执行

#### Scenario: 依赖图执行
- **WHEN** 子任务 A→B→D 和 A→C→D 构成依赖关系
- **THEN** 系统 SHALL 先执行 A，完成后并行执行 B 和 C，最后等 B 和 C 都完成后执行 D

#### Scenario: 并行执行独立任务
- **WHEN** 3 个子任务均无相互依赖
- **THEN** 系统 SHALL 同时提交 3 个子任务到线程池并行执行

### Requirement: 每个子 Agent 复用 AgentLoopEngine
MultiAgentStrategy 内部的每个 SpecialistAgent SHALL 拥有独立的 AgentLoopEngine 实例（共享 LlmClient 和 ToolsRegister），执行各自的推理循环。

#### Scenario: 子 Agent 推理循环
- **WHEN** SpecialistAgent 被分配子任务
- **THEN** 其 AgentLoopEngine SHALL 驱动完整的推理循环（含工具调用），将最终结果返回给 MultiAgentStrategy

### Requirement: MultiAgent 模式标识
MultiAgentStrategy.getMode() SHALL 返回 "multi-agent"。

#### Scenario: 获取模式标识
- **WHEN** 调用 `strategy.getMode()`
- **THEN** 返回值为 "multi-agent"
