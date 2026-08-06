## Purpose

提供技能注册中心，管理已加载 Skill 对象的生命周期，支持按名称查找、按触发词匹配、获取全部 Skill 列表等操作。

## ADDED Requirements

### Requirement: Skill 注册
系统 SHALL 提供注册接口，允许将 Skill 对象注册到注册中心。同名 Skill 重复注册时 SHALL 抛出异常。

#### Scenario: 注册新 Skill
- **WHEN** 调用注册中心注册一个唯一的 Skill
- **THEN** 注册中心 SHALL 将其存储并可通过名称查找

#### Scenario: 重复注册同名 Skill
- **WHEN** 尝试注册与已存在 Skill 同名的 Skill
- **THEN** 系统 SHALL 抛出 `IllegalArgumentException` 并保留原有 Skill

### Requirement: 按名称查找
系统 SHALL 提供按 Skill 名称（`name` 字段）精确查找的接口，返回 `Optional<Skill>`。

#### Scenario: 查找已注册 Skill
- **WHEN** 以已注册的 Skill 名称查询
- **THEN** 系统 SHALL 返回包含该 Skill 的 Optional

#### Scenario: 查找未注册 Skill
- **WHEN** 以未注册的名称查询
- **THEN** 系统 SHALL 返回 `Optional.empty()`

### Requirement: 按触发词匹配
系统 SHALL 提供按触发词查找 Skill 的接口。当用户输入文本与某个 Skill 的 `triggers` 列表中任一触发词精确匹配或前缀匹配时，返回匹配的 Skill 列表。

#### Scenario: 触发词精确匹配
- **WHEN** 用户输入 `/review`，且存在一个 Skill 的 triggers 包含 `"/review"`
- **THEN** 系统 SHALL 返回该 Skill

#### Scenario: 多个匹配
- **WHEN** 用户输入匹配多个 Skill 的触发词
- **THEN** 系统 SHALL 返回所有匹配的 Skill 列表

#### Scenario: 无匹配触发词
- **WHEN** 用户输入不匹配任何 Skill 的触发词
- **THEN** 系统 SHALL 返回空列表

### Requirement: 列出全部 Skill
系统 SHALL 提供接口返回所有已注册 Skill 的不可变列表。

#### Scenario: 获取 Skill 列表
- **WHEN** 注册中心包含已注册的 Skill
- **THEN** 调用 `listSkills()` SHALL 返回所有 Skill 的列表

#### Scenario: 空注册中心
- **WHEN** 注册中心不含任何 Skill
- **THEN** 调用 `listSkills()` SHALL 返回空列表，不抛出异常

### Requirement: Spring 自动装配
`SkillRegistry` SHALL 作为 Spring `@Component` 单例 Bean，在容器启动后通过 `@PostConstruct` 自动调用 `SkillLoader` 加载 `skills/` 目录下的所有 Skill 文件并完成注册。

#### Scenario: 启动时自动加载
- **WHEN** Spring 容器启动
- **THEN** `SkillRegistry` SHALL 自动从 `skills/` 目录加载所有 Skill 文件并注册
