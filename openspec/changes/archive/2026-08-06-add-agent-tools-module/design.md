## Context

当前项目是 Spring Boot 4.1 CLI 应用（AgentCLI），已有 LLM 对话能力和基础配置。项目使用 Java 17、Maven 构建，已引入 OkHttp 4.12、JavaParser 3.28、SQLite JDBC 3.49 和 Jackson 2.16 等依赖。现有模块包括 `config`、`conversation`、`llm`。新增 `tools` 模块复用现有依赖，不与现有模块耦合。

## Goals / Non-Goals

**Goals:**
- 定义清晰的 Tool 接口和数据模型（ToolResult、ToolParameter）
- 实现 7 类常用 Agent 本地工具：文件操作、Shell 执行、搜索、Web 请求、代码分析、数据库查询
- 提供 ToolsRegister 统一注册和发现机制，支持 Spring Bean 自动装配
- ToolsRegister 支持导出 LLM Function Calling 兼容格式的工具定义列表

**Non-Goals:**
- 不实现工具调用的 LLM 集成（Agent Loop / Tool Use 循环）—— 那是后续变更的范畴
- 不实现工具的权限管理和用户确认机制（后续增强）
- 不实现工具的异步/并行执行调度（初期同步执行即可）
- 不支持远程工具或 MCP 协议（聚焦本地工具）

## Decisions

### 1. 包结构设计

```
com.yx.paicli.tools/
├── Tool.java              — 工具接口
├── ToolParameter.java     — 参数定义（name, type, required, description）
├── ToolResult.java        — 执行结果（success, content, error）
├── register/
│   └── ToolsRegister.java — 工具注册中心（Spring Component）
├── file/                  — 文件系统工具集
├── shell/                 — Shell 命令工具
├── search/                — 搜索工具集（Grep + Glob）
├── web/                   — Web 请求工具
├── code/                  — 代码分析工具（JavaParser）
└── database/              — SQLite 查询工具
```

**选择理由**: 按功能领域分子包，每个子包内聚一组相关工具。相比于将所有实现类放在同一平级包下，分层结构更清晰，后续扩展新工具类别时不会污染顶层 `tools` 包。

**替代方案**: 所有工具放 `tools.impl` 下 → 结构扁平但工具数量增多后难以管理。

### 2. Tool 接口设计

```java
public interface Tool {
    String getName();                          // 唯一名称，如 "read_file"
    String getDescription();                  // 给 LLM 看的功能描述
    List<ToolParameter> getParameters();      // 参数定义列表
    ToolResult execute(Map<String, Object> args); // 执行，接受参数 Map
}
```

**选择理由**: 
- 使用 `Map<String, Object>` 传递参数，与 LLM Function Calling 的 JSON 参数格式自然对应
- `ToolParameter` 包含 name/type/required/description，可以直接序列化为 JSON Schema
- `ToolResult` 包含 success/content/error，简单清晰

**替代方案**: 使用强类型参数对象 → 增加实现复杂度，LLM 工具调用的参数本质是 key-value，Map 更灵活。

### 3. ToolsRegister 设计

Spring `@Component` 单例，通过 `@Autowired List<Tool>` 自动收集所有 Tool Bean。提供：
- `register(Tool)` / `registerAll(List<Tool>)` — 手动注册
- `getTool(String name)` — 按名称查找
- `listTools()` — 列出所有工具
- `getToolDefinitions()` — 导出 LLM Function Calling 格式的 JSON
- `execute(String name, Map<String, Object> args)` — 按名称执行

**选择理由**: 利用 Spring IoC 自动发现，开发者只需将 Tool 实现标注为 `@Component`，无需手动调用 register。也保留手动注册入口用于非 Spring 场景或运行时动态注册。

### 4. 文件编辑策略

EditFileTool 使用精确字符串替换模式：接受 `filePath`、`oldString`、`newString`，找到 oldString 的唯一出现并替换。oldString 必须唯一匹配，否则报错。

**选择理由**: 这是 Claude Code 等主流 Agent 使用的编辑模式，比行号定位更鲁棒（行号会因编辑而偏移），比整文件重写更高效（大文件场景）。

### 5. Shell 安全策略

默认配置危险命令黑名单（如 `rm -rf /`、`format`、`shutdown`），执行前检查命令是否匹配黑名单模式。这是一个基础安全层，不做深度沙箱。

**选择理由**: 在功能性和安全性之间取得平衡。真正的沙箱化（Docker、chroot）是后续增强的方向。

### 6. 技术选型

| 能力 | 复用依赖 | 说明 |
|------|---------|------|
| Web 请求 | OkHttp 4.12 | HTTP 客户端，已在 pom.xml |
| 代码分析 | JavaParser 3.28 | Java AST 解析，已在 pom.xml |
| 数据库查询 | SQLite JDBC 3.49 | SQLite 驱动，已在 pom.xml |
| JSON 处理 | Jackson 2.16 | 序列化/反序列化，已在 pom.xml |
| 文件操作 | java.nio.file | JDK 内置，无需额外依赖 |
| Shell | java.lang.ProcessBuilder | JDK 内置 |
| Grep/Glob | java.nio.file + java.util.regex | JDK 内置 |

**选择理由**: 最大程度复用现有依赖，不引入新的外部库。JDK 内置的 NIO 和正则能力足以覆盖文件和搜索需求。

## Risks / Trade-offs

- **[风险] Shell 工具安全风险** → 通过命令黑名单和使用者意识降低风险；后续可增加 `--allow-dangerous` 模式白名单确认
- **[风险] 大文件读取内存溢出** → ReadFileTool 默认读取限制（如最多 2000 行），超出返回截断提示
- **[风险] 工具注册中心单点** → ToolsRegister 是内存中的轻量注册表，容量和性能不会成为瓶颈
- **[权衡] 工具执行同步阻塞** → 初期采用同步执行，简单可靠；后续场景需要时可引入 CompletableFuture 异步包装
