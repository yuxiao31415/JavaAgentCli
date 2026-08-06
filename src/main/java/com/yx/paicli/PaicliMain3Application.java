package com.yx.paicli;

import com.yx.paicli.config.PaiCliConfig;
import com.yx.paicli.conversation.ConversationManager;
import com.yx.paicli.llm.model.ChatMessage;
import com.yx.paicli.llm.model.ChatOptions;
import com.yx.paicli.llm.model.LlmClient;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

@SpringBootApplication
public class PaicliMain3Application implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(PaicliMain3Application.class);

    private static final String SYSTEM_PROMPT = "你是一个智能命令行助手，请用简洁清晰的中文回答用户的问题。";

    private final PaiCliConfig paiCliConfig;
    private final LlmClient llmClient;

    public PaicliMain3Application(PaiCliConfig paiCliConfig, LlmClient llmClient) {
        this.paiCliConfig = paiCliConfig;
        this.llmClient = llmClient;
    }

    public static void main(String[] args) {
        SpringApplication.run(PaicliMain3Application.class, args);
    }

    @Override
    public void run(String... args) {
        log.info("AgentCLI 启动中...");

        // 动态调整日志级别
        applyLogLevelOverride(paiCliConfig);

        String apiKey = paiCliConfig.getApiKey();

        ConversationManager conversation = ConversationManager.builder()
                .dbUrl("jdbc:sqlite:conversation.db")
                .maxContextTokens(8000)
                .llmClient(llmClient)
                .build();
        ChatOptions defaultOptions = createDefaultOptions();

        String provider = paiCliConfig.getActiveProvider();
        String model = paiCliConfig.getModel();

        System.out.println();
        System.out.println("╔══════════════════════════════════════╗");
        System.out.println("║        🤖 AgentCLI - 命令行 AI 助手   ║");
        System.out.println("╠══════════════════════════════════════╣");
        System.out.printf("║  Provider : %-24s ║%n", provider);
        System.out.printf("║  Model    : %-24s ║%n", model != null ? model : "(默认)");
        System.out.println("╠══════════════════════════════════════╣");
        System.out.println("║  输入 /help 查看命令  /exit 退出      ║");
        System.out.println("╚══════════════════════════════════════╝");
        System.out.println();

        log.info("REPL 已就绪，provider={}, model={}", provider, model);

        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.print("> ");
                System.out.flush();

                String input = scanner.nextLine();

                // 处理空输入
                if (input.isBlank()) {
                    continue;
                }

                // 处理命令
                String trimmed = input.trim();
                if ("/exit".equals(trimmed)) {
                    System.out.println("👋 再见！");
                    log.info("用户退出");
                    break;
                }
                if ("/help".equals(trimmed)) {
                    printHelp();
                    continue;
                }

                // 构建消息列表
                conversation.addMessage(ChatMessage.user(trimmed));
                List<ChatMessage> messages = buildMessages(conversation.getHistory());

                try {
                    log.debug("发送消息到 LLM: {}", trimmed);

                    System.out.println();
                    System.out.print("🤖 ");

                    // 流式输出
                    StringBuilder fullResponse = new StringBuilder();
                    llmClient.chatStream(messages, token -> {
                        System.out.print(token);
                        System.out.flush();
                        fullResponse.append(token);
                    }, defaultOptions);

                    System.out.println();
                    System.out.println();

                    // 保存 assistant 响应
                    conversation.addMessage(ChatMessage.assistant(fullResponse.toString()));
                    log.debug("LLM 响应完成，长度: {}", fullResponse.length());

                } catch (Exception e) {
                    System.err.println();
                    System.err.println("❌ LLM 调用失败: " + e.getMessage());
                    log.error("LLM 调用异常", e);
                    // 回滚用户消息（未成功获取回复）
                    // 简单处理：不保存这条对话
                }
            }
        }

        log.info("AgentCLI 退出");
        System.exit(0);
    }

    /**
     * 构建发送给 LLM 的消息列表，包含系统提示词和对话历史。
     */
    private List<ChatMessage> buildMessages(List<ChatMessage> history) {
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(ChatMessage.system(SYSTEM_PROMPT));
        messages.addAll(history);
        return messages;
    }

    /**
     * 根据配置创建默认调用选项。
     */
    private ChatOptions createDefaultOptions() {
        ChatOptions options = new ChatOptions();
        options.setTemperature(paiCliConfig.getTemperature());
        options.setMaxTokens(paiCliConfig.getMaxTokens());
        return options;
    }

    /**
     * 根据 PaiCliConfig 中的 logLevel 配置动态调整 Logback Logger 级别。
     */
    private void applyLogLevelOverride(PaiCliConfig config) {
        String logLevel = config.getLogLevel();
        if (logLevel == null) {
            return;
        }
        try {
            Level level = Level.valueOf(logLevel.toUpperCase());
            LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
            ch.qos.logback.classic.Logger rootLogger = context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
            ch.qos.logback.classic.Logger appLogger = context.getLogger("com.yx.paicli");
            ch.qos.logback.classic.Logger llmLogger = context.getLogger("com.yx.paicli.llm");

            rootLogger.setLevel(level);
            appLogger.setLevel(level);
            llmLogger.setLevel(level);

            log.info("日志级别已动态调整为: {}", level);
        } catch (IllegalArgumentException e) {
            log.warn("无效的日志级别配置: '{}'，将使用 logback 默认配置", logLevel);
        }
    }

    /**
     * 打印帮助信息。
     */
    private void printHelp() {
        System.out.println();
        System.out.println("可用命令:");
        System.out.println("  /exit    退出程序");
        System.out.println("  /help    显示此帮助信息");
        System.out.println();
        System.out.println("直接输入文本即可与 AI 对话。");
        System.out.println();
    }
}
