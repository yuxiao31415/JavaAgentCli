## Purpose

提供 Java 源码分析能力，使 Agent 能够解析和分析 Java 源代码文件，提取类结构、方法签名和依赖关系等静态信息。

## ADDED Requirements

### Requirement: 解析 Java 源文件
系统 SHALL 提供解析 Java 源代码文件的工具。该工具接受文件路径作为输入参数，返回该文件的结构化分析结果，包括类名、包名、方法列表和字段列表。

#### Scenario: 解析有效的 Java 文件
- **WHEN** Agent 请求解析一个语法正确的 Java 源文件
- **THEN** 系统返回该文件的类名、包名、方法签名和字段信息

#### Scenario: 解析语法错误的 Java 文件
- **WHEN** Agent 请求解析一个包含语法错误的 Java 源文件
- **THEN** 系统返回解析错误信息，指出错误位置和原因

#### Scenario: 解析不存在的文件
- **WHEN** Agent 请求解析一个不存在的文件
- **THEN** 系统返回文件不存在的错误信息

### Requirement: 提取方法信息
系统 SHALL 支持提取 Java 类中所有方法的详细信息，包括方法名、返回类型、参数列表和访问修饰符。

#### Scenario: 分析方法签名
- **WHEN** Agent 请求分析一个包含多个方法的 Java 文件
- **THEN** 系统返回每个方法的名称、返回类型、参数和修饰符

### Requirement: 提取导入依赖
系统 SHALL 支持提取 Java 文件中的 import 语句，列出该文件的所有外部依赖。

#### Scenario: 分析导入语句
- **WHEN** Agent 请求分析包含 import 语句的 Java 文件
- **THEN** 系统返回该文件导入的所有类和包的列表
