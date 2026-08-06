## Purpose

实现 AgentStrategy 接口的 Plan-Execute 策略，在接到用户任务后先进入计划（Plan）阶段生成结构化执行计划，然后进入执行（Execute）阶段逐步完成每个步骤，执行失败时触发修正（Replan），全程由 AgentLoopEngine 驱动。

## ADDED Requirements

### Requirement: PlanExecuteStrategy 策略实现
PlanExecuteStrategy SHALL 实现 AgentStrategy 接口，在 `buildMessages` 中根据当前阶段（planning / executing）构建不同的提示词上下文，在 `processResponse` 中解析计划或执行结果并返回 CONTINUE / FINAL_ANSWER / REPLAN 指令。

#### Scenario: 计划阶段构建提示词
- **WHEN** 策略处于 planning 阶段且 AgentLoopEngine 调用 `buildMessages`
- **THEN** 策略 SHALL 构建包含"将用户任务分解为结构化执行计划"指令和计划 JSON 格式说明的系统提示词

#### Scenario: 执行阶段构建提示词
- **WHEN** 策略处于 executing 阶段
- **THEN** 策略 SHALL 构建包含当前步骤描述、已完成步骤摘要和可用工具的提示词，指示 LLM 以 ReAct 模式执行当前步骤

#### Scenario: 解析计划 JSON
- **WHEN** LLM 在 planning 阶段返回包含计划 JSON 的响应
- **THEN** `processResponse` SHALL 解析出 Plan 对象（含 title 和 steps 列表），返回 CONTINUE 并切换到 executing 阶段

#### Scenario: 步骤完成时的推进
- **WHEN** 当前步骤成功完成
- **THEN** `processResponse` SHALL 返回 CONTINUE 并指向下一步骤；若所有步骤完成则返回 FINAL_ANSWER

#### Scenario: 触发计划修正
- **WHEN** 当前步骤失败且满足 Replan 条件（连续 2 步失败或步骤无法执行）
- **THEN** `processResponse` SHALL 返回 REPLAN，策略 SHALL 切换到 planning 阶段并在下次 `buildMessages` 时包含失败上下文以生成修正计划

### Requirement: 计划模型
PlanExecuteStrategy SHALL 使用 Plan 和 PlanStep 模型表示执行计划。Plan 包含 title 和 steps 列表。PlanStep 包含 id、description、expectedTool、dependsOn（依赖的步骤 ID 列表）和 status（pending / in_progress / completed / failed / skipped）。

#### Scenario: 计划的 JSON 表示
- **WHEN** LLM 生成计划
- **THEN** 输出格式 SHALL 为 `{"title": "...", "steps": [{"id": 1, "description": "...", "expectedTool": "grep", "dependsOn": []}, ...]}`

#### Scenario: 步骤状态追踪
- **WHEN** 计划在执行中
- **THEN** 每个 PlanStep 的 status SHALL 实时反映其执行状态

### Requirement: 计划确认交互
PlanExecuteStrategy SHALL 在计划生成后将计划展示给用户确认。若 AgentConfig.autoConfirm 为 true 则跳过确认直接执行。

#### Scenario: 用户确认计划
- **WHEN** 计划生成完毕且 autoConfirm=false
- **THEN** AgentLoopEngine SHALL 通过回调展示计划并等待用户确认，用户可输入确认、修改意见或拒绝

#### Scenario: 自动确认模式
- **WHEN** autoConfirm=true
- **THEN** 策略 SHALL 在计划生成后直接进入 executing 阶段

### Requirement: PlanExecute 模式标识
PlanExecuteStrategy.getMode() SHALL 返回 "plan-execute"。

#### Scenario: 获取模式标识
- **WHEN** 调用 `strategy.getMode()`
- **THEN** 返回值为 "plan-execute"
