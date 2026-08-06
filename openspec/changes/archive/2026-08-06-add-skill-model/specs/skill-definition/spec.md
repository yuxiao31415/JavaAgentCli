## Purpose

定义 Skill 文件的 Markdown 格式规范：使用 YAML frontmatter 声明元数据，正文为可执行的指令模板，使 Skills 能被统一解析、验证和共享。

## ADDED Requirements

### Requirement: Skill 文件基本结构
系统 SHALL 接受以 `.md` 为后缀的 Markdown 文件作为 Skill 定义文件。每个 Skill 文件 SHALL 由 YAML frontmatter（元数据区）和 Markdown 正文（指令内容）两部分组成，以 `---` 分隔。

#### Scenario: 有效的 Skill 文件解析
- **WHEN** Skill 加载器读取一个包含合法 YAML frontmatter 和 Markdown 正文的 `.md` 文件
- **THEN** 系统 SHALL 成功解析出 Skill 对象，包含 frontmatter 中声明的所有字段和正文内容

#### Scenario: 缺少 frontmatter 的文件
- **WHEN** Skill 加载器读取一个不以 `---` 开头的 `.md` 文件
- **THEN** 系统 SHALL 将其视为无效 Skill 文件，跳过并记录警告日志

### Requirement: YAML Frontmatter 元数据字段
Skill 的 YAML frontmatter SHALL 支持以下字段：`name`（必填，技能唯一标识，kebab-case）、`description`（必填，一句话描述）、`version`（可选，语义化版本号）、`author`（可选，作者名）、`triggers`（可选，触发词列表）、`parameters`（可选，参数定义列表）。

#### Scenario: 必填字段缺失
- **WHEN** Skill 文件的 frontmatter 缺少 `name` 或 `description` 字段
- **THEN** 系统 SHALL 报告解析错误并跳过该 Skill

#### Scenario: name 格式校验
- **WHEN** Skill 的 `name` 字段包含空格、大写字母或特殊字符（非 kebab-case）
- **THEN** 系统 SHALL 报告校验警告但继续加载

#### Scenario: 完整元数据解析
- **WHEN** Skill 文件包含 version、author、triggers 和 parameters 等所有可选字段
- **THEN** 系统 SHALL 正确解析所有字段并填充到 Skill 对象中

### Requirement: 参数定义格式
`parameters` 字段 SHALL 是一个数组，每个参数包含 `name`（参数名）、`description`（参数描述）、`required`（是否必填，默认 false）、`default`（默认值，可选）。

#### Scenario: 解析带默认值的可选参数
- **WHEN** Skill 声明了一个 `required: false` 且带有 `default` 值的参数
- **THEN** 系统 SHALL 在执行时使用默认值填充未传入的参数

#### Scenario: 必填参数缺失
- **WHEN** 执行一个声明了必填参数但调用者未传入该参数的 Skill
- **THEN** 系统 SHALL 返回错误信息，指明缺少的参数名

### Requirement: 指令模板中的参数占位符
Skill 的正文内容 SHALL 支持 `{{param_name}}` 占位符语法，在执行时替换为实际参数值。

#### Scenario: 参数占位符替换
- **WHEN** Skill 正文包含 `请帮我处理 {{filename}} 文件` 且调用者传入 `filename: "test.txt"`
- **THEN** 系统 SHALL 将正文中的 `{{filename}}` 替换为 `test.txt`

#### Scenario: 未传入参数占位符处理
- **WHEN** Skill 正文包含 `{{param}}` 但该参数既未在调用时传入也未声明默认值
- **THEN** 系统 SHALL 保留原始占位符文本 `{{param}}` 并记录警告

### Requirement: 技能触发词
`triggers` 字段 SHALL 是一个字符串数组，用于将用户输入中的关键词匹配到对应 Skill。支持精确匹配和前缀匹配两种模式。

#### Scenario: 触发词精确匹配
- **WHEN** 用户输入以触发词完全匹配某 Skill 的 triggers 列表中的某个词
- **THEN** 系统 SHALL 将该输入路由到对应的 Skill

#### Scenario: 无匹配触发词
- **WHEN** 用户输入不匹配任何已注册 Skill 的 triggers
- **THEN** 系统 SHALL 不作 Skill 路由，继续正常对话流程
