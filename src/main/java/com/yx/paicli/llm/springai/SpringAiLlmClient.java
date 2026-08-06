package com.yx.paicli.llm.springai;

import com.yx.paicli.llm.model.ChatMessage;
import com.yx.paicli.llm.model.ChatOptions;
import com.yx.paicli.llm.model.LlmClient;
import com.yx.paicli.llm.performance.PerformanceLogger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 基于 Spring AI 的 {@link LlmClient} 实现。
 * <p>
 * 内部直接使用 Spring AI 的 {@link OpenAiChatModel}，与
 * {@code LangChain4jLlmClient} 保持对称的架构结构。
 * 支持同步和流式对话。
 * </p>
 */
public class SpringAiLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(SpringAiLlmClient.class);

    private final OpenAiChatModel chatModel;

    public SpringAiLlmClient(OpenAiChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public String chat(List<ChatMessage> messages, ChatOptions options) {
        long startTime = System.currentTimeMillis();
        String model = chatModel.getOptions().getModel();
        List<Message> springMessages = convertMessages(messages);
        OpenAiChatOptions springOptions = convertOptions(options, model);

        log.info("LLM 请求: client=springai, model={}, 消息数={}, temperature={}, maxTokens={}",
                model, messages.size(),
                options != null ? options.getTemperature() : 0.7,
                options != null ? options.getMaxTokens() : 8192);

        try {
            Prompt prompt = new Prompt(springMessages, springOptions);
            ChatResponse response = chatModel.call(prompt);
            long elapsed = System.currentTimeMillis() - startTime;
            String content = response.getResult().getOutput().getText();
            log.info("LLM 响应: client=springai, model={}, 耗时={}ms", model, elapsed);
            PerformanceLogger.logSyncCall("springai", model, elapsed);
            return content;
        } catch (Exception e) {
            log.error("Spring AI 同步调用失败: {}", e.getMessage(), e);
            throw new RuntimeException("Spring AI 同步调用失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void chatStream(List<ChatMessage> messages, Consumer<String> onToken, ChatOptions options) {
        long startTime = System.currentTimeMillis();
        String model = chatModel.getOptions().getModel();
        List<Message> springMessages = convertMessages(messages);
        OpenAiChatOptions springOptions = convertOptions(options, model);
        long[] firstTokenTime = {-1};

        log.info("LLM 流式请求: client=springai, model={}, 消息数={}, temperature={}, maxTokens={}",
                model, messages.size(),
                options != null ? options.getTemperature() : 0.7,
                options != null ? options.getMaxTokens() : 8192);

        try {
            CompletableFuture<Void> futureResponse = new CompletableFuture<>();
            Prompt prompt = new Prompt(springMessages, springOptions);
            chatModel.stream(prompt)
                    .doOnNext(response -> {
                        if (firstTokenTime[0] < 0) {
                            firstTokenTime[0] = System.currentTimeMillis();
                        }
                        String content = response.getResult().getOutput().getText();
                        if (content != null && !content.isEmpty()) {
                            onToken.accept(content);
                        }
                    })
                    .doOnComplete(() -> {
                        long elapsed = System.currentTimeMillis() - startTime;
                        long ttft = firstTokenTime[0] > 0 ? firstTokenTime[0] - startTime : -1;
                        log.info("LLM 流式响应: client=springai, model={}, TTFT={}ms, 总耗时={}ms",
                                model, ttft, elapsed);
                        PerformanceLogger.logStreamCall("springai", model, ttft, elapsed);
                        futureResponse.complete(null);
                    })
                    .doOnError(error -> {
                        log.error("Spring AI 流式调用出错: {}", error.getMessage(), error);
                        futureResponse.completeExceptionally(error);
                    })
                    .subscribe();

            // 等待流式完成，最长 5 分钟
            futureResponse.get(5, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.error("Spring AI 流式调用失败: {}", e.getMessage(), e);
            throw new RuntimeException("Spring AI 流式调用失败: " + e.getMessage(), e);
        }
    }

    /**
     * 将内部 ChatMessage 列表转换为 Spring AI Message 列表。
     */
    private List<Message> convertMessages(List<ChatMessage> messages) {
        List<Message> result = new ArrayList<>(messages.size());
        for (ChatMessage msg : messages) {
            result.add(switch (msg.role()) {
                case ChatMessage.ROLE_SYSTEM -> new SystemMessage(msg.content());
                case ChatMessage.ROLE_ASSISTANT -> new AssistantMessage(msg.content());
                default -> new UserMessage(msg.content());
            });
        }
        return result;
    }

    /**
     * 将内部 ChatOptions 转换为 Spring AI OpenAiChatOptions。
     */
    private OpenAiChatOptions convertOptions(ChatOptions options, String model) {
        OpenAiChatOptions.Builder builder = OpenAiChatOptions.builder()
                .model(model);

        if (options != null) {
            builder.temperature(options.getTemperature());
            builder.maxTokens(options.getMaxTokens());
        }

        return builder.build();
    }
}
