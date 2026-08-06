## Purpose

从文件系统的 `skills/` 目录递归扫描并加载 Skill 定义文件，构建可供注册中心使用的 Skill 内存对象集合。

## ADDED Requirements

### Requirement: 目录扫描
系统 SHALL 在启动时扫描项目根路径下的 `skills/` 目录，递归查找所有 `.md` 后缀的文件，将其作为候选 Skill 文件进行解析。

#### Scenario: 递归扫描子目录
- **WHEN** `skills/` 目录包含多层子目录（如 `skills/code/`、`skills/file/`），每层都有 `.md` 文件
- **THEN** 系统 SHALL 递归发现并加载所有子目录中的 `.md` 文件

#### Scenario: 空 skills 目录
- **WHEN** `skills/` 目录存在但不包含任何 `.md` 文件
- **THEN** 系统 SHALL 记录信息日志并返回空 Skill 列表，不抛出异常

#### Scenario: skills 目录不存在
- **WHEN** `skills/` 目录不存在
- **THEN** 系统 SHALL 记录警告日志，自动创建空目录，并返回空 Skill 列表

### Requirement: 文件过滤
系统 SHALL 仅加载 `.md` 后缀的文件，忽略其他格式的文件（如 `.txt`、`.yaml`、`.json`）和隐藏文件（以 `.` 开头的文件）。

#### Scenario: 过滤非 Markdown 文件
- **WHEN** `skills/` 目录中包含 `.md`、`.txt` 和 `.yaml` 文件
- **THEN** 系统 SHALL 仅尝试加载 `.md` 文件，跳过其他格式

#### Scenario: 过滤隐藏文件
- **WHEN** `skills/` 目录中包含以 `.` 开头的文件（如 `.DS_Store`、`.gitkeep`）
- **THEN** 系统 SHALL 跳过这些文件

### Requirement: YAML Frontmatter 解析
系统 SHALL 解析每个 `.md` 文件的 YAML frontmatter（`---` 包裹的头部区域），提取元数据字段。

#### Scenario: 解析合法 YAML frontmatter
- **WHEN** `.md` 文件以 `---` 开头，紧跟合法的 YAML 键值对内容，并以 `---` 结束 frontmatter 区域
- **THEN** 系统 SHALL 成功解析 YAML 并提取所有字段到 Skill 对象

#### Scenario: 解析格式错误的 YAML
- **WHEN** `.md` 文件的 frontmatter 区域包含不合法的 YAML 语法（如缩进错误、键名包含非法字符）
- **THEN** 系统 SHALL 记录错误日志并跳过该文件，不中断其他文件的加载

### Requirement: 正文内容提取
系统 SHALL 将 YAML frontmatter 之后的所有 Markdown 内容提取为 Skill 的指令模板（`instruction` 字段），保留原始 Markdown 格式。

#### Scenario: 提取 Markdown 正文
- **WHEN** Skill 文件包含 YAML frontmatter 和后续的多段 Markdown 内容（标题、列表、代码块等）
- **THEN** 系统 SHALL 将 frontmatter 之后的所有内容完整提取为指令模板字符串

### Requirement: 加载结果报告
系统 SHALL 在加载完成后通过日志报告加载统计信息：扫描文件总数、成功加载数、跳过数、失败数。

#### Scenario: 部分加载失败
- **WHEN** 10 个 `.md` 文件中 8 个解析成功、2 个因格式错误跳过
- **THEN** 系统 SHALL 输出日志："成功加载 8 个技能, 跳过 2 个"，并列出跳过的文件名及原因
