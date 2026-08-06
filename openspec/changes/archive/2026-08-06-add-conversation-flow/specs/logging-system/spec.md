## Purpose

建立基于 Logback 的日志管理系统，为 AgentCLI 提供分级日志输出能力，支持控制台实时查看和文件持久化存储。

## ADDED Requirements

### Requirement: 控制台日志输出
系统 SHALL 将 INFO 级别及以上的日志输出到控制台，使用彩色格式以提高可读性。

#### Scenario: INFO 日志输出到控制台
- **WHEN** 代码中调用 `log.info("message")`
- **THEN** 日志 SHALL 以彩色格式出现在控制台输出中

#### Scenario: DEBUG 日志不输出到控制台
- **WHEN** 代码中调用 `log.debug("message")`
- **THEN** 日志 SHALL NOT 出现在控制台输出中（默认级别为 INFO）

### Requirement: 文件日志输出
系统 SHALL 将所有级别（TRACE 及以上）的日志写入文件，存储于 `logs/` 目录下。

#### Scenario: 日志写入文件
- **WHEN** 程序运行并产生日志
- **THEN** 日志 SHALL 被追加写入 `logs/paicli.log` 文件中

### Requirement: 按日期滚动
系统 SHALL 按日期滚动日志文件，每天生成一个新的日志文件，旧文件以日期后缀命名。

#### Scenario: 日期滚动
- **WHEN** 日期发生变化（跨天）
- **THEN** 前一天的日志文件 SHALL 被重命名为 `paicli.yyyy-MM-dd.log`，新日志写入新的 `paicli.log`

### Requirement: 日志保留策略
系统 SHALL 保留最近 30 天的日志文件，超过 30 天的日志文件自动删除。

#### Scenario: 清理过期日志
- **WHEN** 存在超过 30 天的日志文件
- **THEN** 系统 SHALL 在启动时自动删除这些过期文件

### Requirement: 日志格式
系统 SHALL 使用统一的日志格式：`时间戳 [线程] 级别 Logger名 - 消息`。

#### Scenario: 日志格式示例
- **WHEN** 产生一条 INFO 日志
- **THEN** 输出格式 SHALL 为 `2026-08-05 10:30:00.123 [main] INFO com.yx.paicli.Xxx - 日志消息内容`

### Requirement: 包级别日志级别控制
系统 SHALL 支持按包路径配置不同的日志级别，`com.yx.paicli` 包默认 DEBUG 级别，Spring 框架包默认 WARN 级别。

#### Scenario: 应用日志详细输出
- **WHEN** `com.yx.paicli` 包中产生 DEBUG 日志
- **THEN** 该日志 SHALL 出现在文件日志中

#### Scenario: Spring 框架日志精简
- **WHEN** Spring 框架产生 DEBUG 日志
- **THEN** 该日志 SHALL NOT 出现在任何输出中
