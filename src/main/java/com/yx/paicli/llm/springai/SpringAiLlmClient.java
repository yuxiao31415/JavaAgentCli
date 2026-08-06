package com.yx.paicli.llm.springai;

import com.yx.paicli.llm.model.ChatMessage;
import com.yx.paicli.llm.model.ChatOptions;
import com.yx.paicli.llm.model.LlmClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 基于 Spring AI 的 {@link LlmClient} 实现。
 * <p>
 * 内部包装 Spring AI 的 {@link ChatClient}，将自定义消息模型转换为 Spring AI 类型，
 * 支持同步和流式对话。
 * </p>
 */
public class SpringAiLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(SpringAiLlmClient.class);

    private final ChatClient chatClient;

    public SpringAiLlmClient(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    @Override
    public String chat(List<ChatMessage> messages, ChatOptions options) {
        List<Message> springMessages = convertMessages(messages);
        log.debug("同步调用 LLM，消息数: {}", springMessages.size());

        return chatClient.prompt()
                .messages(springMessages)
                .call()
                .content();
    }

    @Override
    public void chatStream(List<ChatMessage> messages, Consumer<String> onToken, ChatOptions options) {
        List<Message> springMessages = convertMessages(messages);
        log.debug("流式调用 LLM，消息数: {}", springMessages.size());

        chatClient.prompt()
                .messages(springMessages)
                .stream()
                .content()
                .doOnNext(onToken)
                .doOnError(e -> log.error("流式调用出错: {}", e.getMessage(), e))
                .blockLast();
    }

    /**
     * 将自定义 ChatMessage 列表转换为 Spring AI Message 列表。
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
}
