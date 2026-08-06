## Purpose

提供 SQLite 数据库操作能力，使 Agent 能够执行 SQL 查询并与本地 SQLite 数据库交互。

## ADDED Requirements

### Requirement: 执行 SQL 查询
系统 SHALL 提供执行 SQLite SQL 查询的工具。该工具接受数据库文件路径和 SQL 语句作为输入参数，执行查询并返回结果集。

#### Scenario: 执行 SELECT 查询
- **WHEN** Agent 请求对指定 SQLite 数据库执行 SELECT 查询
- **THEN** 系统返回查询结果集，包含列名和数据行

#### Scenario: 执行返回空结果的查询
- **WHEN** SELECT 查询未匹配任何行
- **THEN** 系统返回空结果集并提示无匹配数据

#### Scenario: 执行无效的 SQL
- **WHEN** Agent 提供的 SQL 语句有语法错误
- **THEN** 系统返回 SQL 错误信息

#### Scenario: 数据库文件不存在
- **WHEN** Agent 指定的 SQLite 数据库文件不存在
- **THEN** 系统返回数据库文件不存在的错误信息

### Requirement: 只读模式
数据库查询工具 SHALL 默认以只读模式打开数据库连接，防止意外的数据修改。

#### Scenario: 尝试执行写操作
- **WHEN** Agent 尝试执行 INSERT、UPDATE 或 DELETE 等写操作
- **THEN** 系统返回提示该工具仅支持只读查询

### Requirement: 结果集大小限制
系统 SHALL 限制查询返回的行数，默认最大返回行数为合理值（如 1000 行）。

#### Scenario: 查询结果超过行数限制
- **WHEN** 查询结果行数超过默认限制
- **THEN** 系统返回截断后的结果并附带行数限制提示
