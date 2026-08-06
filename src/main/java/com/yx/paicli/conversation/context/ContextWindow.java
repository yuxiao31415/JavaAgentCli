package com.yx.paicli.conversation.context;

import com.yx.paicli.llm.model.ChatMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 上下文窗口管理器，负责将对话消息列表裁剪到 LLM 的 token 限制以内。
 * <p>
 * 核心策略：
 * <ul>
 *   <li>system 消息永久保留（行为约束不可丢弃）</li>
 *   <li>超限时从最早的非 system 消息开始移除</li>
 *   <li>可选：在裁剪边界插入摘要占位消息</li>
 *   <li>提供裁剪统计信息供上层使用</li>
 * </ul>
 * </p>
 */
public class ContextWindow {

    private static final Logger log = LoggerFactory.getLogger(ContextWindow.class);

    private final TokenEstimator tokenEstimator;
    private final int maxTokens;

    /** 上次裁剪的统计信息 */
    private TruncationInfo lastTruncation;

    /**
     * @param tokenEstimator Token 估算策略
     * @param maxTokens      上下文窗口最大 token 限制
     */
    public ContextWindow(TokenEstimator tokenEstimator, int maxTokens) {
        this.tokenEstimator = tokenEstimator;
        this.maxTokens = maxTokens;
    }

    /**
     * 将消息列表适配到 token 限制以内。
     * <p>
     * 返回的消息列表可能是原列表的子集（裁剪后）或摘要增强后的列表。
     * 不会修改输入的 messages 列表。
     * </p>
     *
     * @param messages         完整的对话消息列表
     * @param summaryAvailable 是否有可用的对话摘要（用于插入占位）
     * @return 适配后的消息列表
     */
    public List<ChatMessage> fit(List<ChatMessage> messages, boolean summaryAvailable) {
        if (messages == null || messages.isEmpty()) {
            lastTruncation = TruncationInfo.empty();
            return List.of();
        }

        int totalTokens = estimateTotal(messages);

        if (totalTokens <= maxTokens) {
            // 未超限，原样返回
            lastTruncation = TruncationInfo.empty();
            return new ArrayList<>(messages);
        }

        // 超限，执行滑动窗口裁剪
        return truncate(messages, summaryAvailable);
    }

    /**
     * 简易适配方法，默认无摘要可用。
     */
    public List<ChatMessage> fit(List<ChatMessage> messages) {
        return fit(messages, false);
    }

    /**
     * 获取上次裁剪的统计信息。
     */
    public TruncationInfo getLastTruncation() {
        return lastTruncation;
    }

    /**
     * 获取当前配置的最大 token 限制。
     */
    public int getMaxTokens() {
        return maxTokens;
    }

    // ========== 内部实现 ==========

    private List<ChatMessage> truncate(List<ChatMessage> messages, boolean summaryAvailable) {
        List<ChatMessage> systemMessages = new ArrayList<>();
        List<ChatMessage> nonSystemMessages = new ArrayList<>();

        for (ChatMessage msg : messages) {
            if (ChatMessage.ROLE_SYSTEM.equals(msg.role())) {
                systemMessages.add(msg);
            } else {
                nonSystemMessages.add(msg);
            }
        }

        int systemTokens = estimateTotal(systemMessages);
        int availableTokens = maxTokens - systemTokens;

        if (availableTokens <= 0) {
            // 极端情况：system 消息本身就超限了
            log.warn("System 消息自身 token ({}) 超过限制 ({})，强制保留但可能失败",
                    systemTokens, maxTokens);
            lastTruncation = new TruncationInfo(nonSystemMessages.size(),
                    estimateTotal(nonSystemMessages));
            return systemMessages;
        }

        // 从最新消息开始往前累加，找到能容纳的最近 N 条消息
        int keptFromIndex = nonSystemMessages.size();
        int keptTokens = 0;

        // 如果有摘要且被裁剪消息 ≥ 10 条，预留摘要占位 token
        int summaryReserve = summaryAvailable ? 100 : 0;

        for (int i = nonSystemMessages.size() - 1; i >= 0; i--) {
            ChatMessage msg = nonSystemMessages.get(i);
            int msgTokens = tokenEstimator.estimateTokens(msg);
            if (keptTokens + msgTokens > availableTokens - summaryReserve) {
                break;
            }
            keptTokens += msgTokens;
            keptFromIndex = i;
        }

        int removedCount = keptFromIndex;

        List<ChatMessage> result = new ArrayList<>(systemMessages);

        // 是否插入摘要占位
        if (removedCount >= 10 && summaryAvailable) {
            result.add(ChatMessage.system("【对话摘要】之前的对话要点已整合为记忆，"
                    + "如需详细信息请使用记忆检索。"));
        }

        // 保留的消息
        for (int i = keptFromIndex; i < nonSystemMessages.size(); i++) {
            result.add(nonSystemMessages.get(i));
        }

        int removedTokens = estimateTotal(nonSystemMessages.subList(0, keptFromIndex));
        lastTruncation = new TruncationInfo(removedCount, removedTokens);

        log.debug("上下文窗口裁剪: 移除 {} 条消息 (~{} tokens), 保留 {} 条 (~{} tokens)",
                removedCount, removedTokens,
                nonSystemMessages.size() - keptFromIndex, keptTokens);

        return result;
    }

    private int estimateTotal(List<ChatMessage> messages) {
        if (messages.isEmpty()) return 0;
        return messages.stream().mapToInt(tokenEstimator::estimateTokens).sum();
    }

    // ========== 类型定义 ==========

    /**
     * 裁剪统计信息，记录被裁剪的消息数量和 token 数。
     */
    public record TruncationInfo(int removedMessageCount, int removedTokens) {
        public static TruncationInfo empty() {
            return new TruncationInfo(0, 0);
        }

        public boolean wasTruncated() {
            return removedMessageCount > 0;
        }
    }
}
