## Purpose

允许用户在配置文件中指定使用哪种 LLM 客户端实现（Spring AI、OkHttp、LangChain4j），系统在启动时根据配置动态选择和创建对应的客户端。

## ADDED Requirements

### Requirement: 配置项支持
`PaiCliConfig` SHALL 新增 `llmClientType` 配置字段，接受 `springai`、`okhttp`、`langchain4j` 三个值，默认为 `springai`。

#### Scenario: 默认使用 Spring AI 客户端
- **WHEN** 配置文件中未指定 `llmClientType` 或其值为空
- **THEN** 系统默认创建 `SpringAiLlmClient` Bean

#### Scenario: 通过配置文件选择 OkHttp 客户端
- **WHEN** `~/.paicli/config.json` 中设置 `"llmClientType": "okhttp"`
- **THEN** 系统启动时创建 `OkHttpLlmClient` Bean 并注入到应用中

#### Scenario: 通过配置文件选择 LangChain4j 客户端
- **WHEN** `~/.paicli/config.json` 中设置 `"llmClientType": "langchain4j"`
- **THEN** 系统启动时创建 `LangChain4jLlmClient` Bean 并注入到应用中

### Requirement: 运行时环境变量/系统属性覆盖
用户 SHALL 能通过系统属性 `-Dpaicli.llmClientType` 或环境变量 `PAICLI_LLM_CLIENT_TYPE` 覆盖配置文件中的设置。

#### Scenario: 系统属性优先于配置文件
- **WHEN** 系统属性 `-Dpaicli.llmClientType=okhttp` 被设置，但配置文件指定为 `springai`
- **THEN** 系统使用 `okhttp` 创建客户端

#### Scenario: 环境变量覆盖配置文件
- **WHEN** 环境变量 `PAICLI_LLM_CLIENT_TYPE=langchain4j` 被设置，且未设置系统属性
- **THEN** 系统使用 `langchain4j` 创建客户端

### Requirement: 无效值处理
当配置了无效的 `llmClientType` 值时，系统 SHALL 输出警告日志并使用默认值 `springai`。

#### Scenario: 配置无效客户端类型
- **WHEN** `llmClientType` 被设置为 `unknown` 等无效值
- **THEN** 系统在日志中输出警告信息，回退使用 `springai` 客户端

### Requirement: LlmClientConfig 条件 Bean 创建
`LlmClientConfig` SHALL 根据 `llmClientType` 的取值，通过 Spring 条件注解或编程式配置，创建对应的 `LlmClient` Bean。

#### Scenario: 仅创建一个 LlmClient Bean
- **WHEN** 系统启动并确定客户端类型
- **THEN** Spring 容器中有且仅有一个 `LlmClient` Bean，供 `PaicliMain3Application` 注入使用

### Requirement: 客户端特定依赖隔离
当选择 OkHttp 客户端时，系统 SHALL NOT 需要 LangChain4j 相关的 Bean；反之亦然，确保不同客户端之间的依赖隔离。

#### Scenario: OkHttp 模式下不创建 LangChain4j Bean
- **WHEN** `llmClientType` 为 `okhttp`
- **THEN** Spring 容器中不存在 `LangChain4jLlmClient` Bean，也不加载 LangChain4j 相关配置
