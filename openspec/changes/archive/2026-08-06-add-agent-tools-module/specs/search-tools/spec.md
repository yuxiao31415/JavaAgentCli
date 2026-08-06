## Purpose

提供文件和内容搜索能力，使 Agent 能够通过正则表达式搜索文件内容以及通过 Glob 模式匹配文件路径。

## ADDED Requirements

### Requirement: Grep 内容搜索
系统 SHALL 提供基于正则表达式的内容搜索工具（Grep）。该工具接受搜索模式和搜索路径作为输入参数，递归搜索指定目录下所有文件的内容，返回匹配的文件路径和匹配行。

#### Scenario: 搜索文本内容
- **WHEN** Agent 使用正则模式搜索指定目录下的文件内容
- **THEN** 系统返回所有包含匹配内容的文件路径及对应行号和行内容

#### Scenario: 无匹配结果
- **WHEN** Agent 搜索的模式在任何文件中都不存在
- **THEN** 系统返回提示未找到匹配结果

#### Scenario: 搜索不存在的路径
- **WHEN** Agent 指定的搜索路径不存在
- **THEN** 系统返回错误信息提示路径不存在

### Requirement: Grep 文件类型过滤
Grep 工具 SHALL 支持按文件类型过滤搜索结果，只搜索匹配指定扩展名的文件。

#### Scenario: 按文件扩展名过滤
- **WHEN** Agent 指定只搜索 `.java` 文件
- **THEN** 系统仅在 `.java` 文件中搜索，忽略其他类型文件

### Requirement: Glob 文件匹配
系统 SHALL 提供基于 Glob 模式的文件名匹配工具。该工具接受 Glob 模式和搜索路径作为输入参数，返回匹配的所有文件路径。

#### Scenario: 使用通配符匹配文件
- **WHEN** Agent 使用 `**/*.java` 模式搜索文件
- **THEN** 系统返回所有匹配该模式的 Java 文件路径列表

#### Scenario: 无匹配文件
- **WHEN** 没有任何文件匹配指定的 Glob 模式
- **THEN** 系统返回空列表并提示无匹配文件
