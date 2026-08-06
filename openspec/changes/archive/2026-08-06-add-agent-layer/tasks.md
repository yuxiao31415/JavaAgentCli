## 1. 基础扩展 — ChatMessage 与 ChatOptions

- [x] 1.1 扩展 ChatMessage record，增加 toolCalls 和 toolCallId 可空字段，保留两参数构造器，新增 tool() 和 assistantWithToolCalls() 工厂方法
- [x] 1.2 扩展 ChatOptions，增加 tools 字段（String 类型，存储 OpenAI Function Calling JSON 字符串）
- [x] 1.3 修改 SpringAiLlmClient：构建请求时将 ChatOptions.tools 写入 API 请求体的 tools 字段，解析响应中的 tool_calls 写入 ChatMessage.toolCalls
- [x] 1.4 修改 OkHttpLlmClient：同上，在 JSON 请求体和 SSE 响应解析中增加 tools/tool_calls 支持
- [x] 1.5 修改 LangChain4jLlmClient：同上，在 LangChain4j API 调用中传递工具定义
- [x] 1.6 编写 ChatMessage/ChatOptions 扩展及 LlmClient 工具传递的单元测试

## 2. Agent 核心模型与基础设施

- [x] 2.1 创建包结构 com.yx.paicli.agent 及子包 parser/termination/strategy/react/strategy/planexecute/strategy/multi
- [x] 2.2 创建 AgentConfig 配置类（maxSteps=10, toolTimeout=30, mode="react", temperature=0.7, maxConsecutiveFailures=3, autoConfirm=false），Builder 模式
- [x] 2.3 创建 ParsedToolCall 模型（CallType 枚举：TOOL_CALL / FINAL_ANSWER，thought，toolName，toolArgs Map，finalAnswer）
- [x] 2.4 创建 AgentStep 模型（stepIndex, timestamp, thought, action: ParsedToolCall, observation, success），静态工厂方法 thought()/toolCall()/finalAnswer()，withObservation() 返回新实例
- [x] 2.5 创建 AgentEvent 枚举（LOOP_START, STEP_START, THOUGHT, TOOL_CALL, TOOL_RESULT, FINAL_ANSWER, LOOP_END, ERROR）和 AgentEventCallback 接口
- [x] 2.6 创建 AgentStrategy 接口（buildMessages, processResponse 返回 StrategyResult(StrategyAction), getMode）和 StrategyAction 枚举（CONTINUE, FINAL_ANSWER, REPLAN）
- [x] 2.7 创建 Agent 接口（chat, chatStream, close）

## 3. AgentLoopEngine 统一循环引擎

- [x] 3.1 实现 AgentLoopEngine 主循环逻辑：while(!terminationPolicy.shouldTerminate()) { buildMessages → llmClient.chat → toolCallParser.parse → 执行工具/记录 step → strategy.processResponse }
- [x] 3.2 实现 chat() 同步方法：运行完整循环，返回 finalAnswer
- [x] 3.3 实现 chatStream() 流式方法：使用 llmClient.chatStream() 获取流式内容，每累积到标记边界时触发解析，通过 callback 实时输出 thought 和 final answer
- [x] 3.4 实现事件回调触发：在循环各关键节点调用 AgentEventCallback（若已注册）
- [x] 3.5 实现 close()：关闭线程池资源

## 4. ToolCallParser 双模式解析器

- [x] 4.1 实现原生 Function Calling 解析路径：从 ChatMessage.toolCalls JSON 中解析工具名称和参数列表
- [x] 4.2 实现文本标记解析路径：正则匹配 THOUGHT:/ACTION:/FINAL_ANSWER: 标记，ACTION 后的 JSON 宽容解析（截取首尾花括号）
- [x] 4.3 实现自动模式选择：toolCalls 非空 → 原生 FC；否则 → 文本解析；两者都失败 → 整个响应视为 FINAL_ANSWER
- [x] 4.4 编写 ToolCallParser 单元测试：覆盖原生 FC、文本标记正常、格式偏差、JSON 不完整、纯文本降级等场景

## 5. TerminationPolicy 终止策略体系

- [x] 5.1 创建 TerminationPolicy 接口和 TerminationResult 模型
- [x] 5.2 实现 MaxStepsTermination：steps.size() >= config.maxSteps → 终止
- [x] 5.3 实现 ConsecutiveFailureTermination：连续 N 个 step 的 success=false → 终止（N = config.maxConsecutiveFailures）
- [x] 5.4 实现 FinalAnswerTermination：最新 step 的 action.type == FINAL_ANSWER → 终止
- [x] 5.5 实现 CompositeTerminationPolicy：组合多个策略，OR 逻辑
- [x] 5.6 编写终止策略单元测试

## 6. ReActStrategy — 第一个策略实现

- [x] 6.1 创建 ReActPromptBuilder：构建包含 ReAct 格式说明（THOUGHT/ACTION/FINAL_ANSWER 规范）、可用工具列表和参数 schema 的系统提示词
- [x] 6.2 实现 ReActStrategy.buildMessages()：调用 ReActPromptBuilder 构建系统消息，拼接 userMessage、history、已有 AgentStep 轨迹
- [x] 6.3 实现 ReActStrategy.processResponse()：通过 ToolCallParser 解析 → TOOL_CALL 返回 CONTINUE → FINAL_ANSWER 返回 FINAL_ANSWER
- [x] 6.4 编写 ReActStrategy + AgentLoopEngine 集成测试：单步工具调用、多步链式调用、无工具直接回答、工具失败重试、maxSteps 终止

## 7. PlanExecuteStrategy — 计划执行策略

- [x] 7.1 创建 Plan 模型（title, steps: List<PlanStep>）和 PlanStep 模型（id, description, expectedTool, dependsOn, status 枚举），支持 Jackson JSON 序列化/反序列化
- [x] 7.2 实现 PlanExecuteStrategy 阶段状态机（PLANNING → AWAITING_CONFIRM → EXECUTING → FINAL_ANSWER，含 REPLAN 回边）
- [x] 7.3 实现 buildMessages()：根据当前阶段构建不同 Prompt —— PLANNING 阶段注入计划生成指令和 JSON 格式规范，EXECUTING 阶段注入当前步骤描述和已完成步骤上下文
- [x] 7.4 实现 processResponse()：PLANNING 阶段解析 Plan JSON → AWAITING_CONFIRM 阶段处理确认 → EXECUTING 阶段检查步骤完成 → 连续失败触发 REPLAN
- [x] 7.5 实现 autoConfirm 模式：跳过 AWAITING_CONFIRM 阶段直接进入 EXECUTING
- [x] 7.6 实现最终报告生成：所有步骤完成后 LLM 聚合生成包含每步状态和结果摘要的汇总报告
- [ ] 7.7 编写 PlanExecuteStrategy 单元测试：正常执行、计划修正、autoConfirm、用户拒绝后重规划

## 8. MultiAgentStrategy — 多 Agent 协作策略

- [x] 8.1 创建 SubTask 模型（id, description, dependsOn: List<Integer>, assignedAgent: String, status, result）和 ExecutionStrategy 枚举（PARALLEL, SEQUENTIAL, DEPENDENCY_GRAPH）
- [x] 8.2 创建 SpecialistAgent 定义类（name, role, systemPrompt, allowedTools, strategy: AgentStrategy）
- [x] 8.3 实现 MultiAgentStrategy.buildMessages()：构建任务分解 Prompt，LLM 分析用户任务并输出子任务列表 JSON（含依赖关系）
- [x] 8.4 实现 MultiAgentStrategy.processResponse()：解析子任务列表 → 按 ExecutionStrategy 调度执行 → 收集结果 → LLM 聚合 → 返回 FINAL_ANSWER
- [x] 8.5 实现依赖图拓扑排序：根据 SubTask.dependsOn 构建 DAG，层级划分，每层并行执行
- [x] 8.6 实现并行执行引擎：ThreadPoolExecutor + CompletableFuture，每个子任务为其 SpecialistAgent 创建独立 AgentLoopEngine 运行
- [x] 8.7 实现 FilteredToolsRegister：包装 ToolsRegister，按 SpecialistAgent.allowedTools 过滤工具，拒绝非白名单工具调用
- [ ] 8.8 编写 MultiAgentStrategy 单元测试：任务分解、PARALLEL/SEQUENTIAL/DEPENDENCY_GRAPH 三种模式、工具权限隔离、结果聚合

## 9. AgentFactory + REPL 集成

- [x] 9.1 实现 AgentFactory.create(config, llmClient, toolsRegister)：根据 config.mode 创建 AgentLoopEngine + 对应 AgentStrategy + 默认 TerminationPolicy 组合
- [x] 9.2 修改 PaicliMain3Application：启动时初始化 AgentFactory，默认使用直接对话模式（无 Agent 推理循环）
- [x] 9.3 实现 `/agent react|plan-execute|multi-agent` 切换模式，`/agent off` 回到直接 LLM 模式，`/agent list` 列出可用模式，`/agent status` 查看当前 Agent 状态和配置
- [x] 9.4 修改主对话循环：Agent 模式激活时，将用户输入路由到 Agent.chatStream()；Agent 模式下显示 Agent 名称和步数前缀
- [x] 9.5 修改 `/help` 命令，增加 `/agent` 命令和各模式的说明
- [ ] 9.6 端到端集成测试：ReAct 模式完整对话、PlanExecute 模式计划确认执行、MultiAgent 模式任务分解委派、模式切换
