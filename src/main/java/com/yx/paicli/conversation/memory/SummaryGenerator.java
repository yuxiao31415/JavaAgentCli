package com.yx.paicli.conversation.memory;

import com.yx.paicli.llm.model.ChatMessage;
import com.yx.paicli.llm.model.ChatOptions;
import com.yx.paicli.llm.model.LlmClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.UUID;

/**
 * 对话摘要生成器，复用 {@link LlmClient} 将对话消息压缩为精炼摘要。
 * <p>
 * 支持全量摘要（对整个会话生成摘要）和增量摘要（在已有摘要基础上追加新消息）。
 * 摘要格式为要点列表，不超过 200 字。
 * </p>
 */
public class SummaryGenerator {

    private static final Logger log = LoggerFactory.getLogger(SummaryGenerator.class);

    private static final String SUMMARY_SYSTEM_PROMPT = """
            你是一个对话摘要助手。请用不超过200字总结以下对话要点，以无序列表形式输出：
            - 讨论的主题
            - 做出的决策
            - 用户表达的偏好或习惯
            - 待解决的问题
            只输出要点列表，不要添加额外说明。
            """;

    private static final String INCREMENTAL_SYSTEM_PROMPT = """
            你是一个对话摘要助手。以下是之前对话的摘要和后续对话内容。
            请将后续对话的内容合并到摘要中，保持不超过200字，以无序列表形式输出：
            - 讨论的主题
            - 做出的决策
            - 用户表达的偏好或习惯
            - 待解决的问题
            只输出合并后的要点列表，不要添加额外说明。
            """;

    private final LlmClient llmClient;

    public SummaryGenerator(LlmClient llmClient) {
        this.llmClient = llmClient;
    }

    /**
     * 生成对话摘要（全量模式）。
     *
     * @param messages 需要摘要的对话消息
     * @return 摘要文本
     */
    public String generateSummary(List<ChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return "";
        }

        List<ChatMessage> prompt = buildPrompt(SUMMARY_SYSTEM_PROMPT, messages);
        log.debug("生成全量对话摘要，消息数: {}", messages.size());

        try {
            String summary = llmClient.chat(prompt, new ChatOptions(0.3, 512, null));
            log.debug("摘要生成完成，长度: {} 字符", summary.length());
            return summary;
        } catch (Exception e) {
            log.error("生成摘要失败: {}", e.getMessage(), e);
            return "";
        }
    }

    /**
     * 增量模式：在已有摘要基础上合并新消息。
     *
     * @param existingSummary 已有的对话摘要
     * @param newMessages     新增的对话消息
     * @return 合并后的摘要文本
     */
    public String generateIncrementalSummary(String existingSummary, List<ChatMessage> newMessages) {
        if (newMessages == null || newMessages.isEmpty()) {
            return existingSummary != null ? existingSummary : "";
        }

        String context = "【之前的对话摘要】\n" + (existingSummary != null ? existingSummary : "(无)")
                + "\n\n【后续对话内容】";

        List<ChatMessage> prompt = buildPrompt(INCREMENTAL_SYSTEM_PROMPT,
                context + "\n" + formatMessages(newMessages));

        log.debug("生成增量对话摘要，已有摘要长度: {}, 新消息数: {}",
                existingSummary != null ? existingSummary.length() : 0, newMessages.size());

        try {
            String summary = llmClient.chat(prompt, new ChatOptions(0.3, 512, null));
            log.debug("增量摘要生成完成，长度: {} 字符", summary.length());
            return summary;
        } catch (Exception e) {
            log.error("生成增量摘要失败: {}", e.getMessage(), e);
            return existingSummary != null ? existingSummary : "";
        }
    }

    /**
     * 创建摘要记忆条目。
     */
    public MemoryEntry createSummaryEntry(String content, String sessionId) {
        return MemoryEntry.permanent(
                UUID.randomUUID().toString(),
                MemoryEntry.TYPE_SUMMARY,
                content,
                sessionId
        );
    }

    // ========== 内部方法 ==========

    private List<ChatMessage> buildPrompt(String systemPrompt, List<ChatMessage> messages) {
        return List.of(
                ChatMessage.system(systemPrompt),
                ChatMessage.user(formatMessages(messages))
        );
    }

    private List<ChatMessage> buildPrompt(String systemPrompt, String userContent) {
        return List.of(
                ChatMessage.system(systemPrompt),
                ChatMessage.user(userContent)
        );
    }

    private String formatMessages(List<ChatMessage> messages) {
        StringBuilder sb = new StringBuilder();
        for (ChatMessage msg : messages) {
            String roleLabel = switch (msg.role()) {
                case ChatMessage.ROLE_USER -> "用户";
                case ChatMessage.ROLE_ASSISTANT -> "助手";
                case ChatMessage.ROLE_SYSTEM -> "系统";
                default -> msg.role();
            };
            sb.append(roleLabel).append(": ").append(msg.content()).append("\n");
        }
        return sb.toString();
    }
}
