package com.yx.paicli.llm.langchain4j;

import com.yx.paicli.llm.model.ChatMessage;
import com.yx.paicli.llm.model.ChatOptions;
import com.yx.paicli.llm.model.LlmClient;
import com.yx.paicli.llm.performance.PerformanceLogger;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 基于 LangChain4j 框架的 {@link LlmClient} 实现。
 * <p>
 * 使用 langchain4j-open-ai 模块封装 OpenAI 兼容 API 调用，
 * 支持同步和流式对话。
 * </p>
 */
public class LangChain4jLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LangChain4jLlmClient.class);

    private final OpenAiChatModel chatModel;
    private final OpenAiStreamingChatModel streamingChatModel;

    public LangChain4jLlmClient(OpenAiChatModel chatModel, OpenAiStreamingChatModel streamingChatModel) {
        this.chatModel = chatModel;
        this.streamingChatModel = streamingChatModel;
    }

    @Override
    public String chat(List<ChatMessage> messages, ChatOptions options) {
        long startTime = System.currentTimeMillis();
        String model = chatModel.toString();
        List<dev.langchain4j.data.message.ChatMessage> lcMessages = convertMessages(messages);

        log.info("LLM 请求: client=langchain4j, model={}, 消息数={}, temperature={}, maxTokens={}",
                model, messages.size(),
                options != null ? options.getTemperature() : 0.7,
                options != null ? options.getMaxTokens() : 8192);

        try {
            ChatResponse response = chatModel.chat(lcMessages);
            long elapsed = System.currentTimeMillis() - startTime;
            String content = response.aiMessage().text();
            log.info("LLM 响应: client=langchain4j, model={}, 耗时={}ms", model, elapsed);
            PerformanceLogger.logSyncCall("langchain4j", model, elapsed);
            return content;
        } catch (Exception e) {
            log.error("LangChain4j 同步调用失败: {}", e.getMessage(), e);
            throw new RuntimeException("LangChain4j 同步调用失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void chatStream(List<ChatMessage> messages, Consumer<String> onToken, ChatOptions options) {
        long startTime = System.currentTimeMillis();
        String model = streamingChatModel.toString();
        List<dev.langchain4j.data.message.ChatMessage> lcMessages = convertMessages(messages);
        long[] firstTokenTime = {-1};

        log.info("LLM 流式请求: client=langchain4j, model={}, 消息数={}, temperature={}, maxTokens={}",
                model, messages.size(),
                options != null ? options.getTemperature() : 0.7,
                options != null ? options.getMaxTokens() : 8192);

        try {
            CompletableFuture<ChatResponse> futureResponse = new CompletableFuture<>();
            streamingChatModel.chat(lcMessages, new StreamingChatResponseHandler() {
                @Override
                public void onPartialResponse(String partialResponse) {
                    if (firstTokenTime[0] < 0) {
                        firstTokenTime[0] = System.currentTimeMillis();
                    }
                    onToken.accept(partialResponse);
                }

                @Override
                public void onCompleteResponse(ChatResponse completeResponse) {
                    long elapsed = System.currentTimeMillis() - startTime;
                    long ttft = firstTokenTime[0] > 0 ? firstTokenTime[0] - startTime : -1;
                    log.info("LLM 流式响应: client=langchain4j, model={}, TTFT={}ms, 总耗时={}ms",
                            model, ttft, elapsed);
                    PerformanceLogger.logStreamCall("langchain4j", model, ttft, elapsed);
                    futureResponse.complete(completeResponse);
                }

                @Override
                public void onError(Throwable error) {
                    log.error("LangChain4j 流式调用出错: {}", error.getMessage(), error);
                    futureResponse.completeExceptionally(error);
                }
            });

            // 等待流式完成，最长 5 分钟
            futureResponse.get(5, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.error("LangChain4j 流式调用失败: {}", e.getMessage(), e);
            throw new RuntimeException("LangChain4j 流式调用失败: " + e.getMessage(), e);
        }
    }

    /**
     * 将内部 ChatMessage 列表转换为 LangChain4j ChatMessage 类型。
     */
    List<dev.langchain4j.data.message.ChatMessage> convertMessages(List<ChatMessage> messages) {
        List<dev.langchain4j.data.message.ChatMessage> result = new ArrayList<>(messages.size());
        for (ChatMessage msg : messages) {
            result.add(switch (msg.role()) {
                case ChatMessage.ROLE_SYSTEM -> SystemMessage.from(msg.content());
                case ChatMessage.ROLE_ASSISTANT -> AiMessage.from(msg.content());
                default -> UserMessage.from(msg.content());
            });
        }
        return result;
    }
}
