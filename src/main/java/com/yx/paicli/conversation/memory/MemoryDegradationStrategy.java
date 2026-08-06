package com.yx.paicli.conversation.memory;

import com.yx.paicli.conversation.context.ContextWindow;
import com.yx.paicli.llm.model.ChatMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 记忆降级策略，管理消息从短期记忆到中期记忆的降级流程。
 * <p>
 * 核心逻辑：
 * <ol>
 *   <li>监听上下文窗口裁剪事件</li>
 *   <li>当被裁剪的消息数达到触发阈值时，生成对话摘要（中期记忆）</li>
 *   <li>暂存未达阈值的被裁剪消息，等待累积触发</li>
 *   <li>支持增量摘要——在已有摘要基础上追加新内容</li>
 * </ol>
 * </p>
 */
public class MemoryDegradationStrategy {

    private static final Logger log = LoggerFactory.getLogger(MemoryDegradationStrategy.class);

    /** 默认触发摘要的消息数阈值 */
    public static final int DEFAULT_TRIGGER_COUNT = 10;
    /** 默认最大摘要字数 */
    public static final int DEFAULT_MAX_SUMMARY_LENGTH = 200;

    private final SummaryGenerator summaryGenerator;
    private final MemoryStore memoryStore;
    private final int triggerCount;
    private final int maxSummaryLength;

    /** 暂存区：累积被裁剪但尚未触发摘要的消息 */
    private final List<ChatMessage> pendingBuffer = new ArrayList<>();
    /** 当前会话的最新摘要 */
    private String currentSummary;
    /** 当前会话 ID */
    private String currentSessionId;
    /** 总降级消息计数 */
    private int totalDegradedCount;

    public MemoryDegradationStrategy(SummaryGenerator summaryGenerator, MemoryStore memoryStore) {
        this(summaryGenerator, memoryStore, DEFAULT_TRIGGER_COUNT, DEFAULT_MAX_SUMMARY_LENGTH);
    }

    public MemoryDegradationStrategy(SummaryGenerator summaryGenerator, MemoryStore memoryStore,
                                     int triggerCount, int maxSummaryLength) {
        this.summaryGenerator = summaryGenerator;
        this.memoryStore = memoryStore;
        this.triggerCount = triggerCount;
        this.maxSummaryLength = maxSummaryLength;
    }

    /**
     * 处理上下文窗口裁剪事件。
     * <p>
     * 当 {@link ContextWindow} 裁剪消息后，调用此方法将裁剪的消息加入降级流程。
     * 如果累积消息数达到触发阈值，则生成摘要存入中期记忆。
     * </p>
     *
     * @param evictedMessages 被裁剪的消息列表
     * @param sessionId       当前会话 ID
     */
    public void onMessagesEvicted(List<ChatMessage> evictedMessages, String sessionId) {
        if (evictedMessages == null || evictedMessages.isEmpty()) {
            return;
        }

        // 检查会话是否切换，切换时重置暂存区
        if (!sessionId.equals(currentSessionId)) {
            flushPendingBuffer();
            currentSessionId = sessionId;
            currentSummary = null;
        }

        // 过滤掉 system 消息（不应该被降级）
        List<ChatMessage> degradable = evictedMessages.stream()
                .filter(m -> !ChatMessage.ROLE_SYSTEM.equals(m.role()))
                .toList();

        pendingBuffer.addAll(degradable);
        log.debug("暂存区累积消息: {}/{} 条", pendingBuffer.size(), triggerCount);

        // 检查是否触发摘要
        if (pendingBuffer.size() >= triggerCount) {
            triggerSummaryGeneration();
        }
    }

    /**
     * 手动触发摘要生成（用于会话关闭等场景）。
     *
     * @param sessionId 会话 ID
     * @param messages  需要摘要的消息列表
     * @return 生成的摘要文本
     */
    public String forceSummarize(String sessionId, List<ChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return currentSummary;
        }

        String summary;
        if (currentSummary != null) {
            summary = summaryGenerator.generateIncrementalSummary(currentSummary, messages);
        } else {
            summary = summaryGenerator.generateSummary(messages);
        }

        if (summary != null && !summary.isBlank()) {
            currentSummary = summary;
            saveSummary(summary, sessionId);
        }

        pendingBuffer.clear();
        return summary;
    }

    /**
     * 获取当前会话的摘要。
     */
    public String getCurrentSummary() {
        return currentSummary;
    }

    /**
     * 获取总降级消息计数。
     */
    public int getTotalDegradedCount() {
        return totalDegradedCount;
    }

    /**
     * 是否有待处理的降级消息。
     */
    public boolean hasPendingMessages() {
        return !pendingBuffer.isEmpty();
    }

    /**
     * 强行刷新暂存区（不生成摘要）。
     */
    public void flushPendingBuffer() {
        if (!pendingBuffer.isEmpty()) {
            log.debug("刷新暂存区，丢弃 {} 条待降级消息", pendingBuffer.size());
            pendingBuffer.clear();
        }
    }

    // ========== 内部方法 ==========

    private void triggerSummaryGeneration() {
        List<ChatMessage> toSummarize = new ArrayList<>(pendingBuffer);
        pendingBuffer.clear();
        totalDegradedCount += toSummarize.size();

        log.info("触发记忆降级: {} 条消息 → 生成中期记忆摘要", toSummarize.size());

        String summary;
        if (currentSummary != null && !currentSummary.isBlank()) {
            summary = summaryGenerator.generateIncrementalSummary(currentSummary, toSummarize);
        } else {
            summary = summaryGenerator.generateSummary(toSummarize);
        }

        if (summary != null && !summary.isBlank()) {
            // 截断到最大长度
            if (summary.length() > maxSummaryLength) {
                summary = summary.substring(0, maxSummaryLength);
            }
            currentSummary = summary;
            saveSummary(summary, currentSessionId);
        }
    }

    private void saveSummary(String summary, String sessionId) {
        MemoryEntry entry = summaryGenerator.createSummaryEntry(summary, sessionId);
        memoryStore.save(entry);
        log.debug("中期记忆（摘要）已保存: sessionId={}, summaryLength={}", sessionId, summary.length());
    }
}
