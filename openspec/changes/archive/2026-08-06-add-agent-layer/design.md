## Context

当前系统架构：`REPL (PaicliMain3Application)` → `ConversationManager` → `LlmClient`。LLM 调用是一次性的，无工具调用循环。系统中已有完善的 `Tool` 接口体系（11 个工具实现）和 `ToolsRegister` 注册中心，但尚未被 LLM 在推理中动态调用。

核心设计问题：如果三种 Agent 模式各自实现独立循环，会导致循环逻辑（LLM 调用→解析→执行工具→观察→继续/终止）在 ReActAgent、PlanExecuteAgent、MultiAgentOrchestrator 中重复。本设计通过**统一循环引擎 + 可插拔策略**解决了这个问题。

## Goals / Non-Goals

**Goals:**
- 构建统一的 `AgentLoopEngine`，所有 Agent 模式共用同一循环基础设施
- 定义 `AgentStrategy` 接口，ReAct/PlanExecute/MultiAgent 作为可插拔策略
- `ToolCallParser` 同时支持原生 Function Calling API 和文本标记解析
- `TerminationPolicy` 可插拔，支持组合多个终止条件
- `AgentStep` 完整记录每步推理轨迹
- REPL 层支持 `/agent` 命令在模式间切换

**Non-Goals:**
- 不实现 Agent 记忆的持久化（ConversationManager 已覆盖）
- 不实现远程 Agent 或分布式 Agent 通信
- 不在 Agent 层引入新的外部依赖

## Decisions

### 决策 1: 统一循环引擎架构（核心架构决策）

**选择**: 所有 Agent 模式共享同一个 `AgentLoopEngine`，模式差异通过 `AgentStrategy` 接口注入。

```
┌──────────────────────────────────────────────────┐
│                   AgentLoopEngine                │
│                                                  │
│  while (!terminationPolicy.shouldTerminate()) {  │
│    messages = strategy.buildMessages(...)        │
│    response = llmClient.chat(messages, options)  │
│    parsedCall = toolCallParser.parse(response)   │
│    if (parsedCall.isToolCall()) {                │
│      result = toolsRegister.execute(...)         │
│      step = new AgentStep(thought, action, obs)  │
│    } else {                                      │
│      step = new AgentStep(thought, finalAnswer)  │
│    }                                             │
│    strategy.processResponse(response, steps)     │
│  }                                               │
└──────────────────────────────────────────────────┘
         │              │              │
    ┌────▼────┐   ┌────▼────┐   ┌────▼────────┐
    │ Strategy│   │ Parser  │   │ Termination │
    │ (接口)  │   │         │   │ Policy      │
    └─────────┘   └─────────┘   └─────────────┘
```

**替代方案**: 每种 Agent 模式独立实现循环（原设计）
- ❌ 循环逻辑在 3 个地方重复
- ❌ 修改循环行为需要改动所有实现
- ✅ 统一引擎中修改一处即可

### 决策 2: AgentStrategy 接口设计

**选择**: 策略负责"构建 Prompt"和"响应后处理"，循环逻辑留给引擎。

```java
public interface AgentStrategy {
    /** 构建发送给 LLM 的完整消息列表（含系统提示词） */
    List<ChatMessage> buildMessages(
        String userMessage,
        List<ChatMessage> history,
        List<AgentStep> steps,
        List<Tool> tools
    );

    /** 处理 LLM 响应，返回下一步指令 */
    StrategyResult processResponse(
        String llmResponse,
        ParsedToolCall parsedCall,
        List<AgentStep> steps
    );

    /** 策略模式标识 */
    String getMode();
}

enum StrategyAction { CONTINUE, FINAL_ANSWER, REPLAN }
record StrategyResult(StrategyAction action, String metadata) {}
```

- `buildMessages`: 不同策略注入不同的 System Prompt（ReAct 格式说明、计划生成指令、任务分解指令）
- `processResponse`: 不同策略对同一 LLM 响应做出不同判断（ReAct 检查 FINAL_ANSWER 标记、PlanExecute 判断是否需要 Replan、MultiAgent 判断子任务是否全部完成）

### 决策 3: ToolCallParser 双模式设计

**选择**: 单一解析器类，内部有两种解析路径。

```java
public class ToolCallParser {
    private static final Pattern REACT_PATTERN = Pattern.compile(
        "THOUGHT:\\s*(.+?)\\s*(?:ACTION:\\s*(\\{.+?\\})|FINAL_ANSWER:\\s*(.+))",
        Pattern.DOTALL
    );

    public ParsedToolCall parse(ChatMessage llmResponse) {
        // 模式 1: 原生 Function Calling
        if (llmResponse.toolCalls() != null && !llmResponse.toolCalls().isBlank()) {
            return parseNativeToolCall(llmResponse.toolCalls());
        }
        // 模式 2: 文本标记解析
        return parseTextMarkers(llmResponse.content());
    }
}

record ParsedToolCall(
    CallType type,         // TOOL_CALL 或 FINAL_ANSWER
    String thought,        // THOUGHT 内容
    String toolName,       // 工具名称（TOOL_CALL 时）
    Map<String, Object> toolArgs,  // 工具参数（TOOL_CALL 时）
    String finalAnswer     // 最终答案（FINAL_ANSWER 时）
) {}
```

**解析优先级**: 原生 FC > 文本标记 > 纯文本（视为 FINAL_ANSWER）。这是关键——让不支持 FC 的 LLM 也能通过 Prompt 方式参与 Agent 推理。

### 决策 4: AgentStep 模型

```java
public class AgentStep {
    private final int stepIndex;
    private final Instant timestamp;
    private String thought;           // LLM 的推理分析
    private ParsedToolCall action;    // 要执行的动作
    private String observation;       // 工具执行结果（或 null 表示 FINAL_ANSWER）
    private boolean success;          // 工具执行是否成功

    public static AgentStep thought(String thought) { ... }
    public static AgentStep toolCall(int index, String thought, ParsedToolCall call) { ... }
    public static AgentStep finalAnswer(int index, String thought, String answer) { ... }
    public AgentStep withObservation(String observation, boolean success) { ... }
}
```

`AgentStep` 是不可变的（字段 set 后不可修改），`withObservation` 返回新实例。所有步骤构成 AgentLoopEngine 的 `List<AgentStep>` 推理轨迹，供策略的 `buildMessages` 和 `processResponse` 使用。

### 决策 5: TerminationPolicy 组合模式

```java
@FunctionalInterface
public interface TerminationPolicy {
    TerminationResult shouldTerminate(List<AgentStep> steps, AgentConfig config);
}

record TerminationResult(boolean shouldTerminate, String reason) {
    static TerminationResult CONTINUE = new TerminationResult(false, "");
    static TerminationResult terminate(String reason) { return new TerminationResult(true, reason); }
}

// 内置实现:
class MaxStepsTermination implements TerminationPolicy { ... }          // steps.size() >= maxSteps
class ConsecutiveFailureTermination implements TerminationPolicy { ... } // 连续 N 次 tool failure
class FinalAnswerTermination implements TerminationPolicy { ... }        // 最新 step 为 FINAL_ANSWER

// 组合实现:
class CompositeTerminationPolicy implements TerminationPolicy {
    private final List<TerminationPolicy> policies;
    // 任意子策略返回 true 即终止（OR 逻辑）
}
```

默认组合: `CompositeTerminationPolicy(MaxStepsTermination, ConsecutiveFailureTermination(3), FinalAnswerTermination)`

### 决策 6: ChatMessage 与 ChatOptions 扩展（沿用原设计）

同原设计决策 1 和决策 2，不再重复。核心：ChatMessage 增加 `toolCalls`/`toolCallId` 可空字段，ChatOptions 增加 `tools` 字段。

### 决策 7: Agent 外观与 AgentFactory

```java
public interface Agent extends Closeable {
    String chat(String userMessage, List<ChatMessage> history, List<Tool> tools);
    void chatStream(String userMessage, List<ChatMessage> history, List<Tool> tools,
                    Consumer<String> callback);
}

public class AgentLoopEngine implements Agent {
    // 内部持有 LlmClient、ToolsRegister、AgentStrategy、ToolCallParser、
    // TerminationPolicy、List<AgentStep>
    // 实现 Agent 接口，驱动主循环
}
```

`AgentLoopEngine` 直接实现 `Agent` 接口——不需要额外的包装类。`AgentFactory` 根据 mode 创建不同策略注入的 AgentLoopEngine：

```java
public class AgentFactory {
    public static Agent create(AgentConfig config, LlmClient llmClient, ToolsRegister register) {
        AgentStrategy strategy = switch (config.getMode()) {
            case "react" -> new ReActStrategy();
            case "plan-execute" -> new PlanExecuteStrategy(config.isAutoConfirm());
            case "multi-agent" -> new MultiAgentStrategy(llmClient, register, config);
            default -> throw new IllegalArgumentException("Unknown mode: " + config.getMode());
        };
        return new AgentLoopEngine(llmClient, register, strategy, config,
            createDefaultPolicies(config), new ToolCallParser());
    }
}
```

### 决策 8: 包结构

```
com.yx.paicli.agent
├── Agent.java                    # Agent 外观接口
├── AgentConfig.java              # Agent 配置
├── AgentFactory.java             # Agent 工厂
├── AgentLoopEngine.java          # 统一循环引擎（实现 Agent）
├── AgentStrategy.java            # 策略接口 + StrategyResult/StrategyAction
├── AgentStep.java                # 推理步骤模型
├── AgentEvent.java               # 事件类型枚举
├── AgentEventCallback.java       # 事件回调接口
├── parser
│   ├── ToolCallParser.java       # 双模式解析器
│   └── ParsedToolCall.java       # 解析结果模型
├── termination
│   ├── TerminationPolicy.java        # 终止策略接口
│   ├── TerminationResult.java        # 终止结果
│   ├── MaxStepsTermination.java      # 最大步数终止
│   ├── ConsecutiveFailureTermination.java # 连续失败终止
│   ├── FinalAnswerTermination.java   # 最终答案终止
│   └── CompositeTerminationPolicy.java   # 组合终止策略
├── strategy
│   ├── react
│   │   ├── ReActStrategy.java        # ReAct 策略实现
│   │   └── ReActPromptBuilder.java   # ReAct 提示词构建
│   ├── planexecute
│   │   ├── PlanExecuteStrategy.java  # Plan-Execute 策略实现
│   │   ├── Plan.java                 # 计划模型
│   │   └── PlanStep.java             # 计划步骤模型
│   └── multi
│       ├── MultiAgentStrategy.java   # 多 Agent 策略实现
│       ├── SpecialistAgent.java      # 专业 Agent 定义
│       ├── SubTask.java              # 子任务模型
│       └── ExecutionStrategy.java    # 执行策略枚举
```

### 决策 9: PlanExecuteStrategy 阶段机

PlanExecuteStrategy 内部维护一个阶段状态机：

```
PLANNING → (解析到 Plan JSON) → AWAITING_CONFIRM → (确认) → EXECUTING
                ↑                                                │
                └──────── REPLAN ←────── (连续失败) ─────────────┘
                                                       │
                                                  FINAL_ANSWER (所有步骤完成)
```

`buildMessages` 和 `processResponse` 的行为由当前阶段决定：
- **PLANNING**: buildMessages 返回计划生成 Prompt，processResponse 解析 Plan JSON
- **AWAITING_CONFIRM**: 等待外部输入（autoConfirm 时自动跳过）
- **EXECUTING**: buildMessages 返回当前步骤执行 Prompt（含已完成步骤上下文），processResponse 判断当前步骤是否完成
- **REPLAN**: 同 PLANNING，但在 Prompt 中附带失败上下文

### 决策 10: MultiAgentStrategy 子 Agent 管理

每个 SpecialistAgent 内部持有独立的 AgentLoopEngine 实例（共享 LlmClient 和 ToolsRegister，但拥有独立的 AgentStrategy 和 AgentStep 列表），通过线程池并发执行：

```java
// 依赖图模式：按层级调度
for (List<SubTask> level : topologicalLevels) {
    CompletableFuture.allOf(
        level.stream()
            .map(t -> CompletableFuture.runAsync(
                () -> executeSubTask(t), executor))
            .toArray(CompletableFuture[]::new)
    ).join();
}
```

子 Agent 的工具权限通过 `FilteredToolsRegister` 包装实现——传入 allowedTools 列表，`getToolDefinitions()` 和 `execute()` 仅操作白名单工具。

## Risks / Trade-offs

- **[风险] 统一循环引擎的灵活性**: 某些高级策略可能需要循环行为本身不同 → **缓解**: AgentStrategy.processResponse 可返回 REPLAN/CONTINUE 等指令影响循环行为；如需彻底不同的循环，可在策略中自行实现循环逻辑作为逃生口
- **[风险] ToolCallParser 文本解析的健壮性**: LLM 可能输出格式偏差 → **缓解**: JSON 解析失败时宽容处理，截取第一个 `{` 到最后一个 `}` 再解析；连续 2 次解析失败降级为 FINAL_ANSWER
- **[风险] 多 Agent 线程安全**: 多个子 Agent 共享 LlmClient → **缓解**: LlmClient 实现（OkHttp/Spring AI）本身线程安全；ToolsRegister 使用 ConcurrentHashMap；每个子 Agent 独立的 AgentStep 列表
- **[权衡] AgentLoopEngine 直接实现 Agent 接口**: 减少了 AbstractAgent 抽象层的间接性，但如果未来需要非循环的 Agent 实现就需要回退 → 可接受，因为目前所有模式都是循环驱动的

## Migration Plan

1. **Phase 1: 基础扩展** — 扩展 ChatMessage、ChatOptions；修改 3 个 LlmClient 实现传递 tools
2. **Phase 2: Agent 核心模型** — AgentStep、ParsedToolCall、AgentConfig、AgentEvent/AgentEventCallback、Agent 接口
3. **Phase 3: AgentLoopEngine + ToolCallParser + TerminationPolicy** — 核心循环引擎、双模式解析器、三种内置终止策略
4. **Phase 4: ReActStrategy** — 第一个策略实现，验证整个引擎链路
5. **Phase 5: PlanExecuteStrategy** — 计划—执行策略，含阶段状态机
6. **Phase 6: MultiAgentStrategy** — 多 Agent 编排策略，含线程池调度
7. **Phase 7: AgentFactory + REPL 集成** — 工厂创建、`/agent` 命令、端到端验证

每个 Phase 可独立测试验证。
