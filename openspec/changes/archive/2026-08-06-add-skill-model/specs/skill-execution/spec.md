## Purpose

提供技能执行引擎，根据技能名称查找并执行相应 Skill，处理参数替换、上下文注入和结果返回。

## ADDED Requirements

### Requirement: 技能执行
系统 SHALL 提供 `execute(name, args)` 接口，根据技能名称查找 Skill，将参数注入指令模板，并返回填充后的完整指令文本。

#### Scenario: 成功执行 Skill
- **WHEN** 调用 `execute("code-review", {"file": "Main.java"})` 且该 Skill 存在
- **THEN** 系统 SHALL 返回填充了参数值后的完整指令文本

#### Scenario: 执行不存在的 Skill
- **WHEN** 调用 `execute("unknown-skill", {})` 且该 Skill 未注册
- **THEN** 系统 SHALL 返回错误结果，指明 "技能 'unknown-skill' 未找到"

### Requirement: 参数替换
系统 SHALL 在 Skill 指令模板中将所有 `{{param_name}}` 占位符替换为调用者传入的对应参数值。支持多次出现的同一占位符全部替换。

#### Scenario: 单个参数替换
- **WHEN** 模板为 `审查文件 {{file}}` 且传入 `file: "src/Main.java"`
- **THEN** 输出 SHALL 为 `审查文件 src/Main.java`

#### Scenario: 同一参数多次出现
- **WHEN** 模板中 `{{name}}` 出现 3 次，传入 `name: "test"`
- **THEN** 所有 3 处 `{{name}}` SHALL 都被替换为 `test`

#### Scenario: 未传参数使用默认值
- **WHEN** 模板包含 `{{language}}` 且 Skill 定义该参数默认值为 `"java"`，调用者未传此参数
- **THEN** 系统 SHALL 使用默认值 `"java"` 替换 `{{language}}`

### Requirement: 上下文注入
系统 SHALL 支持在执行时注入对话上下文（如当前会话历史、项目信息），以 `{{context.xxx}}` 语法引用上下文变量。

#### Scenario: 注入对话历史
- **WHEN** 模板包含 `{{context.conversation}}` 且当前存在对话历史
- **THEN** 系统 SHALL 将对话历史摘要注入该位置

#### Scenario: 上下文变量不存在
- **WHEN** 模板包含 `{{context.unknown}}` 但该上下文变量不可用
- **THEN** 系统 SHALL 将其替换为空字符串并记录调试日志

### Requirement: 执行结果封装
`SkillExecutor` 的 `execute()` 方法 SHALL 返回 `SkillResult` 对象，包含：是否成功、填充后的指令文本、使用的 Skill 名称、可能发生的错误信息。

#### Scenario: 成功执行的 SkillResult
- **WHEN** Skill 执行成功
- **THEN** 返回的 `SkillResult` SHALL 包含 `success=true`、填充后的 `content` 和使用的 `skillName`

#### Scenario: 失败执行的 SkillResult
- **WHEN** Skill 执行失败（如 Skill 不存在、参数校验失败）
- **THEN** 返回的 `SkillResult` SHALL 包含 `success=false` 和描述性的 `errorMessage`
