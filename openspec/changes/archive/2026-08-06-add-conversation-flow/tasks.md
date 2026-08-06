## 1. LLM 客户端抽象层（模型与接口）

- [x] 1.1 创建 `com.yx.paicli.llm.model` 包，在其中创建 `ChatMessage` 记录类（role: String, content: String）
- [x] 1.2 在 `com.yx.paicli.llm.model` 包中创建 `ChatOptions` 数据类（temperature, maxTokens, model），使用 Lombok `@Data` 并提供合理默认值
- [x] 1.3 在 `com.yx.paicli.llm.model` 包中创建 `LlmClient` 接口，定义 `chat(List<ChatMessage> messages, ChatOptions options)` 和 `chatStream(List<ChatMessage> messages, Consumer<String> onToken, ChatOptions options)` 方法

## 2. 预留 LLM 客户端包

- [x] 2.1 在 `com.yx.paicli.llm.langchain4j` 包中创建 `package-info.java`，标注"预留 LangChain4j LLM 客户端实现"
- [x] 2.2 在 `com.yx.paicli.llm.okhttp` 包中创建 `package-info.java`，标注"预留 OkHttp LLM 客户端实现"

## 3. Spring AI LLM 客户端实现

- [x] 3.1 在 `com.yx.paicli.llm.springai` 包中创建 `SpringAiLlmClient`，实现 `LlmClient` 接口，内部包装 Spring AI 的 `ChatClient`
- [x] 3.2 在 `com.yx.paicli.config` 包中创建 `LlmClientConfig` 配置类，根据 `PaiCliConfig` 动态创建 `OpenAiChatModel` Bean 和 `LlmClient` Bean

## 4. 对话管理

- [x] 4.1 在 `com.yx.paicli.conversation` 包中创建 `ConversationManager`，维护内存中的 `List<ChatMessage>`，支持 addMessage、getHistory、clear 操作

## 5. 日志系统配置

- [x] 5.1 在 `src/main/resources` 中创建 `logback-spring.xml`，配置控制台彩色输出（INFO 级别）、文件输出（DEBUG 级别）、按日期滚动、30 天保留策略、包级别日志级别控制

## 6. 主程序对话循环

- [x] 6.1 重写 `PaicliMain3Application.run()` 方法：注入 `LlmClient` 和 `ConversationManager`，实现完整的 REPL 循环（欢迎信息 → 提示符 `>` → 读取输入 → 调用 LLM 流式输出 → 循环）
- [x] 6.2 实现 `/exit` 命令处理（输出告别信息，System.exit(0)）和 `/help` 命令处理（输出可用命令列表）
- [x] 6.3 添加异常处理：LLM 调用失败时输出错误信息并继续 REPL 循环，不崩溃退出
