## Purpose

提供工具注册中心，作为所有 Agent 本地工具的中央管理枢纽，支持工具的注册、查找、发现和执行调度。

## ADDED Requirements

### Requirement: 工具注册
系统 SHALL 提供一个工具注册中心 `ToolsRegister`，支持注册单个或多个 Tool 实例。注册后工具 SHALL 可通过名称被查找和调用。

#### Scenario: 注册新工具
- **WHEN** 系统启动时或运行时注册一个新的 Tool 实现
- **THEN** 该工具被添加到注册中心，可通过 `getTool(name)` 方法按名称查找

#### Scenario: 注册同名工具
- **WHEN** 尝试注册一个与已注册工具同名的 Tool
- **THEN** 系统 SHALL 抛出异常或返回注册失败提示，防止覆盖

### Requirement: 工具查找
系统 SHALL 支持按工具名称查找已注册的工具实例。

#### Scenario: 查找已注册工具
- **WHEN** 使用已注册工具的名称进行查找
- **THEN** 系统返回对应的 Tool 实例

#### Scenario: 查找未注册工具
- **WHEN** 使用未注册的工具名称进行查找
- **THEN** 系统返回空（null 或 Optional.empty），提示工具未注册

### Requirement: 列出所有工具
系统 SHALL 支持获取所有已注册工具的列表及其描述信息。

#### Scenario: 获取所有工具列表
- **WHEN** Agent 请求获取所有可用工具
- **THEN** 系统返回所有已注册工具的名称、描述和参数 schema 列表

#### Scenario: 注册中心为空
- **WHEN** 没有任何工具被注册时请求获取可用工具列表
- **THEN** 系统返回空列表

### Requirement: 获取工具定义（LLM Function Calling 格式）
系统 SHALL 支持将已注册工具列表转换为 LLM Function Calling 所需的 JSON 格式，包括每个工具的名称、描述和参数 schema。

#### Scenario: 为 LLM 生成工具定义
- **WHEN** Agent 需要向 LLM 发送可用工具定义
- **THEN** 系统返回符合 Function Calling 规范的 JSON 工具定义列表

### Requirement: 工具执行
系统 SHALL 支持通过工具名称执行已注册的工具，传入参数并获取执行结果。

#### Scenario: 执行已注册工具
- **WHEN** Agent 通过注册中心调用已注册工具的执行方法
- **THEN** 系统将参数传递给对应工具并返回执行结果

#### Scenario: 执行未注册工具
- **WHEN** Agent 尝试通过注册中心执行未注册的工具
- **THEN** 系统返回工具未注册的错误信息

### Requirement: Spring Bean 自动注册
在 Spring 容器中，系统 SHALL 支持自动发现并注册所有实现了 Tool 接口的 Spring Bean，无需手动逐个注册。

#### Scenario: Spring 自动装配工具
- **WHEN** Spring 容器启动并扫描到所有 Tool 实现
- **THEN** 所有 Tool Bean 自动注册到 ToolsRegister 中
