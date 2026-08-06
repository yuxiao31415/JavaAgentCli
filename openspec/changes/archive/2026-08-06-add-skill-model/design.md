## Context

项目当前架构（参见 proposal.md 的背景说明）：
- Spring Boot 4.1.0 + Java 17，Maven 管理依赖
- 已有 `ToolsRegister` 作为工具注册中心（Spring `@Component`，通过 `@Autowired List<Tool>` 自动收集 Tool Bean）
- 已有 `ConversationManager` 管理对话历史
- `AppConfig` 以 `@Configuration` 方式加载配置
- 项目使用 Lombok、Jackson、SLF4J/Logback
- 现有项目结构：`com.yx.paicli.config`、`com.yx.paicli.llm`、`com.yx.paicli.conversation`、`com.yx.paicli.tools`

设计约束：
- 遵循现有代码风格：中文 Javadoc、Lombok `@Data`/`@Builder`、Spring 自动装配
- Skill 文件存储在项目根路径 `skills/` 目录下
- YAML frontmatter 解析使用 SnakeYAML（Spring Boot 已传递引入）
- 与现有 `ToolsRegister` 集成——Skill 中可以声明需要调用的工具

## Goals / Non-Goals

**Goals:**
- 建立完整的 Skill 数据模型，支持 YAML frontmatter 定义和参数模板
- 实现从 `skills/` 目录递归扫描加载 `.md` 技能文件
- 提供 `SkillRegistry` 注册中心，支持名称查找和触发词匹配
- 提供 `SkillExecutor` 执行引擎，支持参数替换和上下文注入
- 与 `ToolsRegister` 集成，Skill 执行结果可被对话流使用
- 设计 `skills/` 文件夹结构，支持分类子目录、README 索引文件
- 预置示例 Skill 文件

**Non-Goals:**
- 不实现 Skill 的热加载/热更新（启动时一次性加载）
- 不实现 Skill 间的依赖编排/工作流引擎
- 不实现 Skill 的远程下载/市场功能
- 不修改现有 Tool 接口或 ToolsRegister 的核心逻辑
- 不实现 Skill 执行的权限控制或沙箱
- 不实现 Skill 的版本管理/升级机制

## Decisions

### 1. Skill 文件存储结构

**决策**: 在项目根路径下创建 `skills/` 目录，支持分类子目录。结构如下：

```
skills/
├── README.md              — Skill 索引说明文件
├── code/
│   ├── code-review.md     — 代码审查技能
│   └── refactor.md        — 重构技能
├── file/
│   ├── read-file.md       — 读取文件技能
│   └── write-file.md      — 写入文件技能
├── conversation/
│   └── summarize.md       — 对话摘要技能
└── custom/                — 用户自定义技能目录
    └── .gitkeep
```

**备选方案**:
- 将 Skill 文件放在 `src/main/resources/skills/` → 拒绝，不利于用户直接编辑和添加自定义 Skill
- 使用 JSON/YAML 而非 Markdown → 拒绝，Markdown 作为指令模板更自然、可读性更好

**理由**: 项目根路径下的 `skills/` 目录便于用户直接拖入/复制 Skill 包使用，无需重新编译。分类子目录让组织更清晰。

### 2. Skill 数据模型设计

**决策**: 使用 Lombok `@Data` + `@Builder` 创建 `Skill` 数据类，字段如下：

```java
@Data
@Builder
public class Skill {
    private String name;            // 技能唯一名称 (kebab-case)
    private String description;     // 一句话描述
    private String version;         // 语义化版本（可选）
    private String author;          // 作者（可选）
    private List<String> triggers;  // 触发词列表
    private List<SkillParameter> parameters; // 参数定义
    private String instruction;     // 指令模板（Markdown 正文）
    private String sourcePath;      // 来源文件路径（加载时自动填充）
    private Path filePath;          // 文件路径引用（用于日志/调试）
}
```

`SkillParameter` 独立数据类：

```java
@Data
@Builder
public class SkillParameter {
    private String name;
    private String description;
    private boolean required;
    private String defaultValue;
}
```

**备选方案**:
- 使用 Java Record → 部分拒绝，Record 不支持 Builder 模式，可选字段较多时不方便
- 将 instruction 拆分为系统提示词和用户提示词 → 拒绝，保持简洁，一个模板覆盖全场景

**理由**: Lombok Builder 模式便于构建对象（特别是加载时逐步填充字段），与项目现有 ToolParameter 风格一致。

### 3. YAML Frontmatter 解析

**决策**: 手动实现轻量级 Frontmatter 解析器，而非引入完整的 Markdown 解析库。

解析逻辑：
1. 检查文件是否以 `---` 开头
2. 提取两个 `---` 之间的内容作为 YAML 字符串
3. 使用 SnakeYAML（`org.yaml.snakeyaml.Yaml`，Spring Boot 已传递引入）解析 YAML
4. `---` 之后的所有内容作为 instruction

**备选方案**:
- 使用 `commonmark` 或 `flexmark` Markdown 解析库 → 拒绝，引入额外依赖，仅需解析 frontmatter
- 纯字符串解析 → 部分拒绝，SnakeYAML 已可用，比自己解析健壮

**理由**: SnakeYAML 是 Spring Boot 的传递依赖，无需额外引入。手动定位 `---` 边界 + SnakeYAML 解析 YAML 段是轻量且可靠的方案。

### 4. SkillLoader 实现策略

**决策**: `SkillLoader` 作为 Spring `@Component`，提供 `loadFromDirectory(Path skillsDir)` 方法，返回 `List<Skill>`。

流程：
1. 使用 `Files.walk()` 遍历 skills 目录
2. 过滤 `.md` 文件和非隐藏文件
3. 逐个调用 Frontmatter 解析
4. 构建 `Skill` 对象
5. 统计并记录加载结果

**备选方案**:
- 使用 Spring `ResourcePatternResolver` 扫描 classpath → 拒绝，skills/ 在项目根路径，不在 classpath
- 使用 WatchService 监听文件变化 → 拒绝，当前不实现热加载

**理由**: Java NIO 的 `Files.walk()` 是扫描文件系统目录的标准方式，无需额外依赖。

### 5. SkillRegistry 设计

**决策**: `SkillRegistry` 类比 `ToolsRegister` 的设计模式：

```java
@Component
public class SkillRegistry {
    private final Map<String, Skill> skills = new ConcurrentHashMap<>();
    private final SkillLoader skillLoader;

    // 构造器注入 SkillLoader
    // @PostConstruct init() 自动加载
    // register(Skill) / getSkill(String) / findByTrigger(String) / listSkills() / size()
}
```

触发词匹配逻辑：
- 精确匹配：用户输入字符串与 trigger 完全相等
- 前缀匹配：用户输入以 `trigger + 空格` 开头
- 返回所有匹配的 Skill（可能有多个）

**备选方案**:
- 将 SkillRegistry 和 SkillLoader 合并为一个类 → 拒绝，职责分离更清晰
- 使用前缀树 (Trie) 优化触发词匹配 → 拒绝，当前规模下 Map 遍历足够，过早优化

**理由**: 与 `ToolsRegister` 设计风格一致（ConcurrentHashMap + @PostConstruct），降低学习成本。

### 6. SkillExecutor 设计

**决策**: `SkillExecutor` 作为 Spring `@Component`，提供 `execute(String skillName, Map<String, Object> args)` 方法，返回 `SkillResult`。

执行流程：
1. 从 `SkillRegistry` 查找 Skill
2. 校验必填参数
3. 合并默认值
4. 替换 `{{param}}` 占位符
5. 注入上下文（如对话历史）
6. 返回 `SkillResult`

`SkillResult` 数据类：
```java
@Data
@Builder
public class SkillResult {
    private boolean success;
    private String skillName;
    private String content;       // 填充后的指令文本
    private String errorMessage;  // 失败时的错误信息
}
```

**备选方案**:
- 使用模板引擎（如 Mustache、Thymeleaf）→ 拒绝，`{{param}}` 替换足够简单，`String.replace` 或正则即可
- 返回填充后的指令文本，让调用方决定如何执行 → 采纳，保持 SkillExecutor 职责单一

**理由**: `SkillExecutor` 只负责"生成最终指令文本"，不负责"执行指令"——执行指令（调用 LLM）是上层对话循环的职责。这保持了模块的单一职责。

### 7. 与现有系统的集成

**决策**: Skill 执行结果作为特殊的对话消息注入 `ConversationManager`，让 LLM 按照填充后的指令行动。

集成流程：
1. 用户输入触发 Skill（通过触发词匹配或显式 `/skill <name>` 命令）
2. `SkillExecutor` 执行生成填充后的指令文本
3. 将指令文本作为 system/user 消息注入对话上下文
4. LLM 按照 Skill 指令生成回复

**备选方案**:
- Skill 作为特殊的 Tool 实现 `Tool` 接口 → 拒绝，Skill 是"指令模板"而非"可执行函数"，语义不同
- 创建独立的 Skill 执行管道 → 拒绝，过度设计

**理由**: Skill 本质是"预定义的提示词模板"，在对话上下文中展开后由 LLM 执行。这与 Tool（可执行函数）有本质区别。

### 8. 预置示例 Skill 文件

**决策**: 预置以下示例 Skill 文件，验证模块可用性：

| Skill 文件 | 路径 | 用途 |
|-----------|------|------|
| code-review | `skills/code/code-review.md` | 代码审查模板 |
| summarize | `skills/conversation/summarize.md` | 对话摘要模板 |
| explain-code | `skills/code/explain-code.md` | 代码解释模板 |

每个示例 Skill 包含完整的 YAML frontmatter 和 Markdown 指令正文。

**理由**: 示例 Skill 让用户能立即理解 Skill 格式并能快速上手创建自定义 Skill。

## Risks / Trade-offs

- **[风险] SnakeYAML 版本兼容性**: Spring Boot 传递引入的 SnakeYAML 版本可能与自定义解析有兼容问题 → 使用标准 `Yaml.load()` 方法，避免使用特定版本特性
- **[风险] 大文件加载性能**: 如果 `skills/` 目录包含大量大文件 → 当前设计一次性加载，可后续扩展异步/懒加载
- **[取舍] 一次性加载 vs 热加载**: 选择一次性加载 → 简化实现，适合初始版本。后续可按需添加 `FileWatcher` 支持热更新
- **[取舍] `{{}}` 占位符语法**: 选择简单的字符串替换而非模板引擎 → 满足需求；若未来需要条件/循环等复杂逻辑，可升级为模板引擎
