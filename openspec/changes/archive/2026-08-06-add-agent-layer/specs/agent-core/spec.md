## Purpose

定义 Agent 层的核心基础设施：统一循环引擎（AgentLoopEngine）、可插拔对话策略（AgentStrategy）、双模式工具调用解析器（ToolCallParser）、推理步骤模型（AgentStep）和可插拔终止策略（TerminationPolicy），使上层 REPL 通过统一的 Agent 接口调度不同的推理模式。

## ADDED Requirements

### Requirement: AgentLoopEngine 统一循环引擎
系统 SHALL 提供 `AgentLoopEngine` 作为所有 Agent 模式的统一推理循环引擎。引擎负责驱动 LLM 调用→解析响应→执行工具→观察结果→判断终止的主循环，策略逻辑通过 `AgentStrategy` 接口注入。

#### Scenario: 标准推理循环
- **WHEN** AgentLoopEngine 收到用户消息和对话历史
- **THEN** 引擎 SHALL 执行以下循环：(1) 调用 AgentStrategy 构建下一轮消息列表，(2) 调用 LlmClient 发送请求，(3) 通过 ToolCallParser 解析响应，(4) 若解析出工具调用则执行工具并将结果记录为 AgentStep，(5) 调用 TerminationPolicy 判断是否终止，(6) 未终止则回到步骤 1

#### Scenario: 循环步数限制
- **WHEN** 推理循环步数超过 AgentConfig.maxSteps
- **THEN** AgentLoopEngine SHALL 强制终止循环，返回已收集的结果和终止原因

#### Scenario: 流式循环
- **WHEN** AgentLoopEngine 以流式模式运行
- **THEN** 引擎 SHALL 通过回调实时输出每步的 thought 内容和最终的 final answer，中间的 tool_call 执行不阻塞最终答案的输出

### Requirement: AgentStrategy 可插拔策略接口
系统 SHALL 定义 `AgentStrategy` 接口，声明 `buildMessages`、`processResponse` 和 `getMode` 三个方法。ReActStrategy、PlanExecuteStrategy、MultiAgentStrategy 分别实现此接口，注入到 AgentLoopEngine 中。

#### Scenario: 策略构建消息列表
- **WHEN** AgentLoopEngine 在每轮循环中调用 `strategy.buildMessages(userMessage, history, steps, tools)`
- **THEN** 策略 SHALL 返回包含系统提示词（含工具定义和推理格式说明）和历史消息的完整消息列表

#### Scenario: 策略处理 LLM 响应
- **WHEN** LLM 返回响应后调用 `strategy.processResponse(response, steps)`
- **THEN** 策略 SHALL 返回处理结果，指示引擎下一步行动：CONTINUE（继续推理）、FINAL_ANSWER（输出最终答案）或 REPLAN（修正计划）

#### Scenario: 策略标识
- **WHEN** 调用 `strategy.getMode()`
- **THEN** 策略 SHALL 返回其模式标识（"react"、"plan-execute"、"multi-agent"）

### Requirement: ToolCallParser 双模式解析器
系统 SHALL 提供 `ToolCallParser`，支持两种解析模式：(1) 原生 Function Calling 模式——从 LLM API 响应中的 `tool_calls` 字段解析；(2) 文本解析模式——通过正则匹配 THOUGHT/ACTION/FINAL_ANSWER 标记解析工具调用。

#### Scenario: 原生 Function Calling 解析
- **WHEN** LLM API 响应中包含 `tool_calls` JSON 数组，且 ChatMessage 中的 toolCalls 字段非空
- **THEN** ToolCallParser SHALL 从 toolCalls 字段解析出工具名称和参数，返回 ParsedToolCall 对象列表

#### Scenario: 文本标记解析
- **WHEN** LLM 响应为纯文本，包含 `ACTION: {"tool": "read_file", "args": {"path": "config.yaml"}}` 格式的标记
- **THEN** ToolCallParser SHALL 通过正则提取 THOUGHT 内容、ACTION 工具名与参数（JSON 反序列化），返回解析结果

#### Scenario: 解析 FINAL_ANSWER
- **WHEN** LLM 响应包含 `FINAL_ANSWER: <答案内容>` 标记
- **THEN** ToolCallParser SHALL 返回 type=FINAL_ANSWER 的解析结果，内容为标记后的全部文本

#### Scenario: 无工具调用的纯文本响应
- **WHEN** LLM 响应既不是原生 FC，也不包含 THOUGHT/ACTION/FINAL_ANSWER 标记
- **THEN** ToolCallParser SHALL 将整个响应作为 FINAL_ANSWER 返回

#### Scenario: 自动模式选择
- **WHEN** ChatMessage.toolCalls 字段非空（说明 LLM provider 支持原生 FC）
- **THEN** ToolCallParser SHALL 自动优先使用原生 FC 解析，失败时回退到文本解析

### Requirement: AgentStep 推理步骤模型
系统 SHALL 定义 `AgentStep` 数据类，记录 Agent 推理循环中的每一步，包含 stepIndex、thought、action（工具调用或最终答案）、observation（工具执行结果或错误信息）和 timestamp。

#### Scenario: 记录工具调用步骤
- **WHEN** Agent 执行了一步工具调用
- **THEN** AgentStep SHALL 包含 thought（LLM 的分析）、action（ParsedToolCall 对象）、observation（ToolResult 内容）

#### Scenario: 记录最终答案步骤
- **WHEN** Agent 输出了最终答案
- **THEN** AgentStep SHALL 包含 thought 和 action（type=FINAL_ANSWER），observation 为空

#### Scenario: 推理轨迹追溯
- **WHEN** AgentLoopEngine 完成所有推理步骤后
- **THEN** 所有 AgentStep SHALL 构成完整的时间序列，可供日志记录和调试追溯

### Requirement: TerminationPolicy 可插拔终止策略
系统 SHALL 定义 `TerminationPolicy` 接口，声明 `shouldTerminate(steps, config)` 方法。系统 SHALL 提供三个内置实现：MaxStepsTermination（达到最大步数）、ConsecutiveFailureTermination（连续失败 N 次）、FinalAnswerTermination（检测到最终答案）。多个策略 SHALL 支持通过 `CompositeTerminationPolicy` 组合使用。

#### Scenario: 最大步数终止
- **WHEN** AgentStep 数量 >= AgentConfig.maxSteps 且未检测到 FINAL_ANSWER
- **THEN** MaxStepsTermination SHALL 返回 true，终止原因为"达到最大步数限制"

#### Scenario: 连续失败终止
- **WHEN** 连续 3 个 AgentStep 的 observation 均为工具执行错误
- **THEN** ConsecutiveFailureTermination SHALL 返回 true，终止原因为"连续工具调用失败"

#### Scenario: 最终答案终止
- **WHEN** 最新的 AgentStep 的 action 类型为 FINAL_ANSWER
- **THEN** FinalAnswerTermination SHALL 返回 true，循环正常终止

#### Scenario: 组合终止策略
- **WHEN** 使用 CompositeTerminationPolicy 组合了三种策略
- **THEN** 任意一个子策略返回 true 时 SHALL 终止循环（OR 逻辑）

### Requirement: Agent 统一外观接口
系统 SHALL 定义 `Agent` 接口作为对外统一入口，内部组合 AgentLoopEngine 和 AgentStrategy，对外暴露 `chat`、`chatStream` 和 `close` 方法。

#### Scenario: 同步对话
- **WHEN** 上层代码调用 `agent.chat(userMessage, history, tools)`
- **THEN** Agent SHALL 委托给 AgentLoopEngine 执行推理循环，返回最终答案文本

#### Scenario: 流式对话
- **WHEN** 上层代码调用 `agent.chatStream(userMessage, history, tools, callback)`
- **THEN** Agent SHALL 委托给 AgentLoopEngine 以流式模式执行，逐步回调 thought 和 final answer

#### Scenario: 资源释放
- **WHEN** 上层代码调用 `agent.close()`
- **THEN** Agent SHALL 关闭 AgentLoopEngine 中的线程池等资源

### Requirement: Agent 配置模型
系统 SHALL 定义 `AgentConfig` 配置类，包含 maxSteps（最大推理步数，默认 10）、toolTimeout（工具调用超时秒数，默认 30）、mode（策略模式，默认 "react"）、temperature（LLM 温度，默认 0.7）、maxConsecutiveFailures（连续失败上限，默认 3）和 autoConfirm（PlanExecute 自动确认，默认 false）。

#### Scenario: 默认配置
- **WHEN** 使用默认构造创建 AgentConfig
- **THEN** maxSteps=10，toolTimeout=30，mode="react"，temperature=0.7，maxConsecutiveFailures=3，autoConfirm=false

### Requirement: AgentFactory 工厂
系统 SHALL 提供 `AgentFactory`，根据 AgentConfig.mode 创建对应的 Agent 实例（组合 AgentLoopEngine 和对应的 AgentStrategy），并注入所需的依赖（LlmClient、ToolsRegister）。

#### Scenario: 创建 ReAct Agent
- **WHEN** `AgentFactory.create(config)` 且 config.mode="react"
- **THEN** 工厂 SHALL 创建 AgentLoopEngine + ReActStrategy 组合的 Agent 实例

#### Scenario: 创建 PlanExecute Agent
- **WHEN** `AgentFactory.create(config)` 且 config.mode="plan-execute"
- **THEN** 工厂 SHALL 创建 AgentLoopEngine + PlanExecuteStrategy 组合的 Agent 实例

### Requirement: Agent 事件回调机制
系统 SHALL 定义 `AgentEventCallback` 接口，允许外部监听 AgentLoopEngine 推理过程中的关键事件，包括 LOOP_START、STEP_START、THOUGHT、TOOL_CALL、TOOL_RESULT、FINAL_ANSWER、LOOP_END、ERROR。

#### Scenario: 监听推理过程
- **WHEN** AgentLoopEngine 执行推理循环
- **THEN** 注册的回调 SHALL 按顺序收到 LOOP_START → (STEP_START → THOUGHT → TOOL_CALL → TOOL_RESULT)* → FINAL_ANSWER → LOOP_END 事件序列

#### Scenario: 无回调静默运行
- **WHEN** 未注册任何回调
- **THEN** AgentLoopEngine SHALL 正常执行所有推理逻辑并返回结果
