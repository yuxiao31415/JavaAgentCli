## 1. Skill 数据模型

- [x] 1.1 创建 `com.yx.paicli.skill` 包，在包中创建 `Skill` 数据类（Lombok @Data + @Builder），字段：name、description、version、author、triggers（`List<String>`）、parameters（`List<SkillParameter>`）、instruction、sourcePath、filePath（`Path` 类型，用 `@JsonIgnore` 忽略序列化）
- [x] 1.2 在 `com.yx.paicli.skill` 包中创建 `SkillParameter` 数据类（Lombok @Data + @Builder），字段：name、description、required（默认 false）、defaultValue
- [x] 1.3 在 `com.yx.paicli.skill` 包中创建 `SkillResult` 数据类（Lombok @Data + @Builder），字段：success、skillName、content、errorMessage。提供静态工厂方法 `success(skillName, content)` 和 `error(skillName, errorMessage)`

## 2. Skill 文件加载器

- [x] 2.1 在 `com.yx.paicli.skill` 包中创建 `SkillLoader` Spring `@Component`，实现 YAML frontmatter 解析：检查 `---` 分隔符、提取 YAML 段、使用 SnakeYAML 解析、提取正文内容
- [x] 2.2 在 `SkillLoader` 中实现 `loadFromDirectory(Path skillsDir)` 方法：使用 `Files.walk()` 递归扫描目录、过滤 `.md` 文件和非隐藏文件、逐个调用解析逻辑、返回 `List<Skill>`、记录加载统计日志
- [x] 2.3 在 SkillLoader 中添加错误处理：YAML 解析失败时跳过文件并记录错误日志（含文件名和原因），不中断其他文件加载；skills 目录不存在时自动创建并返回空列表

## 3. 技能注册中心

- [x] 3.1 在 `com.yx.paicli.skill` 包中创建 `SkillRegistry` Spring `@Component`，内部使用 `ConcurrentHashMap<String, Skill>` 存储已注册 Skill
- [x] 3.2 实现注册方法：`register(Skill)`（同名冲突抛 `IllegalArgumentException`）、`getSkill(String name)`（返回 `Optional<Skill>`）、`listSkills()`（返回不可变列表）、`size()`
- [x] 3.3 实现触发词匹配方法 `findByTrigger(String userInput)`：精确匹配（input 与 trigger 完全相等）和前缀匹配（input 以 trigger + 空格开头），返回匹配的 Skill 列表
- [x] 3.4 添加 `@PostConstruct init()` 方法：调用 `SkillLoader.loadFromDirectory()` 加载 `skills/` 目录，自动注册所有加载的 Skill

## 4. 技能执行引擎

- [x] 4.1 在 `com.yx.paicli.skill` 包中创建 `SkillExecutor` Spring `@Component`，注入 `SkillRegistry`
- [x] 4.2 实现 `execute(String skillName, Map<String, Object> args)` 方法：查找 Skill → 校验必填参数 → 合并默认值 → 替换 `{{param}}` 占位符 → 返回 `SkillResult`
- [x] 4.3 实现参数替换逻辑：正则匹配 `\{\{(\w+)\}\}` 模式，使用传入参数值或默认值替换，同一占位符多次出现全部替换；未传入且无默认值时保留原始占位符并记录警告
- [x] 4.4 实现上下文注入：支持 `{{context.xxx}}` 占位符，预留上下文数据源接口（初期仅实现对话历史 `{{context.conversation}}`，注入 `ConversationManager` 获取）

## 5. skills 目录结构与示例文件

- [x] 5.1 在项目根路径下创建 `skills/` 目录及分类子目录：`skills/code/`、`skills/file/`、`skills/conversation/`、`skills/custom/`（含 `.gitkeep`）
- [x] 5.2 创建 `skills/README.md`：说明 Skill 文件格式（YAML frontmatter + Markdown 正文）、字段说明、`{{param}}` 占位符用法、如何创建自定义 Skill
- [x] 5.3 创建 `skills/code/code-review.md` 示例 Skill：名称 `code-review`，描述"代码审查模板"，参数 `file`（必填），指令为代码审查提示词模板
- [x] 5.4 创建 `skills/code/explain-code.md` 示例 Skill：名称 `explain-code`，描述"代码解释模板"，参数 `code`（必填）和 `language`（可选，默认 java），指令为代码解释提示词模板
- [x] 5.5 创建 `skills/conversation/summarize.md` 示例 Skill：名称 `summarize`，描述"对话摘要模板"，无参数，指令为对话摘要提示词模板

## 6. 集成与验证

- [x] 6.1 在 `com.yx.paicli.skill` 包中创建 `package-info.java`，标注包的职责和主要类说明
- [x] 6.2 编写 `SkillLoaderTest`：测试有效 Skill 文件解析、缺少 frontmatter 的文件跳过、YAML 语法错误的文件跳过、空目录加载、递归子目录加载
- [x] 6.3 编写 `SkillRegistryTest`：测试注册/查找/列表、同名冲突异常、触发词精确匹配和前缀匹配、无匹配返回空列表
- [x] 6.4 编写 `SkillExecutorTest`：测试参数替换、默认值回退、必填参数校验、不存在的 Skill、上下文注入
- [x] 6.5 运行 `mvn test` 验证所有测试通过
