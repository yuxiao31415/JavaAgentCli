## 1. Maven 依赖与配置准备

- [x] 1.1 在 `pom.xml` 中添加 `dev.langchain4j:langchain4j` 和 `dev.langchain4j:langchain4j-open-ai` 依赖（版本 1.0.0-beta2）

## 2. PaiCliConfig 扩展：llmClientType 和 logLevel

- [x] 2.1 在 `PaiCliConfig.java` 中添加 `llmClientType` 字段（默认 `"springai"`）及其 getter/setter
- [x] 2.2 添加 `logLevel` 字段（默认为 null，表示不覆盖 logback 级别）及其 getter/setter
- [x] 2.3 实现 `getLlmClientType()` 方法：优先读取系统属性 `paicli.llmClientType`，其次配置文件字段，再次环境变量 `PAICLI_LLM_CLIENT_TYPE`，最后回退默认值
- [x] 2.4 实现 `getLogLevel()` 方法：优先读取系统属性 `paicli.logLevel`，其次配置文件字段，再次环境变量 `PAICLI_LOG_LEVEL`
- [x] 2.5 添加无效 `llmClientType` 值的校验和警告日志逻辑

## 3. OkHttpLlmClient 实现

- [x] 3.1 创建 `OkHttpLlmClient.java`，实现 `LlmClient` 接口，构造函数注入 `OkHttpClient`、`PaiCliConfig`、`ObjectMapper`
- [x] 3.2 实现 `chat()` 同步方法：构建 JSON 请求体 → POST 到 baseUrl → 解析 `choices[0].message.content`
- [x] 3.3 实现 `chatStream()` 流式方法：构建 JSON 请求体（设置 `stream: true`）→ POST 到 baseUrl → 逐行解析 SSE 响应 → 每次 `onToken` 回调
- [x] 3.4 实现 `convertMessages()` 私有方法：将 `List<ChatMessage>` 转为 OpenAI 兼容 messages JSON 数组
- [x] 3.5 实现 `parseSseLine()` 私有方法：解析 SSE `data:` 行，提取 `delta.content`，处理 `[DONE]` 标记和空行
- [x] 3.6 添加错误处理：HTTP 非 2xx 响应 → 解析 error 消息并抛异常；网络异常 → 包装为 RuntimeException
- [x] 3.7 在 `LlmClientConfig` 中添加 `okHttpClient()` Bean（复用 OkHttpClient 单例，配置超时和连接池）

## 4. LangChain4jLlmClient 实现

- [x] 4.1 创建 `LangChain4jLlmClient.java`，实现 `LlmClient` 接口，注入 `OpenAiChatModel` 和 `OpenAiStreamingChatModel`
- [x] 4.2 实现 `chat()` 同步方法：将 `ChatMessage` 列表转为 LangChain4j `ChatMessage` 类型 → 调用 `OpenAiChatModel.generate()` → 返回内容
- [x] 4.3 实现 `chatStream()` 流式方法：将消息转为 LangChain4j 类型 → 调用 `OpenAiStreamingChatModel.generate()` → `StreamingResponseHandler` 的 `onNext()` 中回调 `onToken`
- [x] 4.4 实现 `convertMessages()` 私有方法：将 `ChatMessage` 转为 LangChain4j 的 `SystemMessage`/`UserMessage`/`AiMessage`
- [x] 4.5 在 `LlmClientConfig` 中添加条件逻辑：仅在 `llmClientType == langchain4j` 时创建 `OpenAiChatModel` 和 `OpenAiStreamingChatModel` Bean

## 5. LlmClientConfig 客户端切换逻辑

- [x] 5.1 修改 `LlmClientConfig.llmClient()` Bean 方法，根据 `config.getLlmClientType()` 的返回值创建对应的 `LlmClient` 实现
- [x] 5.2 使用 switch 语句匹配 `springai`、`okhttp`、`langchain4j`，default 分支回退 `springai` 并记录警告
- [x] 5.3 添加启动日志：记录当前使用的客户端类型

## 6. 日志系统增强

- [x] 6.1 创建 `PerformanceLogger.java` 工具类，提供 `logSyncCall()` 和 `logStreamCall()` 静态方法记录性能指标
- [x] 6.2 更新 `logback-spring.xml`：新增 `LLM_CALLS` RollingFileAppender（输出到 `logs/llm-calls.log`，按日滚动，保留 30 天，总大小 500MB）
- [x] 6.3 新增 `PERFORMANCE` RollingFileAppender（输出到 `logs/performance.log`，按日滚动，保留 30 天，总大小 200MB）
- [x] 6.4 配置 logger 路由：`com.yx.paicli.llm` → `LLM_CALLS`（INFO 级别），`com.yx.paicli.llm.performance` → `PERFORMANCE`（INFO 级别）
- [x] 6.5 在 `OkHttpLlmClient` 和 `LangChain4jLlmClient` 的 `chat()`/`chatStream()` 方法中添加 LLM 调用日志和性能日志记录
- [x] 6.6 在 `PaicliMain3Application` 启动时根据 `PaiCliConfig.getLogLevel()` 动态调整相关 Logger 级别

## 7. 集成与验证

- [x] 7.1 编写单元测试：`OkHttpLlmClient` 使用 `MockWebServer` 模拟 API 响应，测试同步/流式/错误场景
- [x] 7.2 编写单元测试：`LangChain4jLlmClient` 的同步和流式调用（Mock 或 Stub）
- [x] 7.3 端到端验证：分别以三种客户端类型启动应用，验证对话功能和日志输出
