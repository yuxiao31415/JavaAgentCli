package com.yx.paicli.conversation;

import com.yx.paicli.conversation.context.ContextWindow;
import com.yx.paicli.conversation.context.SimpleTokenEstimator;
import com.yx.paicli.conversation.context.TokenEstimator;
import com.yx.paicli.conversation.memory.*;
import com.yx.paicli.conversation.persistence.ConversationRepository;
import com.yx.paicli.conversation.persistence.DatabaseInitializer;
import com.yx.paicli.conversation.session.ConversationSession;
import com.yx.paicli.conversation.session.SessionManager;
import com.yx.paicli.conversation.session.SessionRepository;
import com.yx.paicli.llm.model.ChatMessage;
import com.yx.paicli.llm.model.LlmClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 对话管理器门面（Facade），企业级会话管理与记忆机制的对外统一入口。
 * <p>
 * 内部聚合以下子系统：
 * <ul>
 *   <li>{@link SessionManager} — 会话生命周期管理</li>
 *   <li>{@link ContextWindow} — 上下文窗口裁剪</li>
 *   <li>{@link MemoryStore} — 记忆持久化存储</li>
 *   <li>{@link MemoryRetriever} — 记忆检索</li>
 *   <li>{@link MemoryDegradationStrategy} — 记忆降级策略</li>
 *   <li>{@link SummaryGenerator} — 对话摘要生成</li>
 * </ul>
 * 保持原有 {@code addMessage/getHistory/clear/getTurnCount} 接口兼容，
 * 同时新增会话管理、记忆检索、上下文窗口等企业级能力。
 * </p>
 *
 * <h3>使用示例</h3>
 * <pre>{@code
 * ConversationManager cm = ConversationManager.builder()
 *         .dbUrl("jdbc:sqlite:conversation.db")
 *         .maxContextTokens(8000)
 *         .llmClient(llmClient)
 *         .build();
 *
 * // 创建会话
 * cm.createSession("Q3 规划讨论");
 *
 * // 添加消息
 * cm.addMessage(ChatMessage.user("Hello"));
 * cm.addMessage(ChatMessage.assistant("你好！有什么可以帮你的？"));
 *
 * // 检索记忆
 * List<MemoryRetriever.SearchResult> results = cm.searchMemories("认证方案");
 * }</pre>
 */
public class ConversationManager {

    private static final Logger log = LoggerFactory.getLogger(ConversationManager.class);

    /** 默认上下文窗口大小（8000 tokens） */
    public static final int DEFAULT_MAX_CONTEXT_TOKENS = 8000;
    /** 默认数据库文件路径 */
    public static final String DEFAULT_DB_URL = "jdbc:sqlite:conversation.db";

    // ========== 子系统 ==========

    private final SessionManager sessionManager;
    private final ContextWindow contextWindow;
    private final MemoryStore memoryStore;
    private final MemoryRetriever memoryRetriever;
    private final MemoryDegradationStrategy degradationStrategy;
    private final SummaryGenerator summaryGenerator;
    private final ConversationRepository repository;

    // ========== 兼容旧接口的内存缓冲 ==========

    /** 当前会话的内存消息缓冲（上下文窗口范围内） */
    private final List<ChatMessage> messageBuffer = new ArrayList<>();

    // ========== 构造器 ==========

    private ConversationManager(Builder builder) {
        DatabaseInitializer initializer = new DatabaseInitializer(builder.dbUrl);
        this.repository = new ConversationRepository(initializer);

        SessionRepository sessionRepo = new SessionRepository(repository);
        this.sessionManager = new SessionManager(sessionRepo, repository);

        TokenEstimator tokenEstimator = builder.tokenEstimator != null
                ? builder.tokenEstimator
                : new SimpleTokenEstimator();
        this.contextWindow = new ContextWindow(tokenEstimator, builder.maxContextTokens);

        this.memoryStore = builder.memoryStore != null
                ? builder.memoryStore
                : new SqliteMemoryStore(repository);

        this.memoryRetriever = new MemoryRetriever(memoryStore);

        if (builder.llmClient != null) {
            this.summaryGenerator = new SummaryGenerator(builder.llmClient);
            this.degradationStrategy = new MemoryDegradationStrategy(summaryGenerator, memoryStore);
        } else {
            this.summaryGenerator = null;
            this.degradationStrategy = null;
        }

        log.info("ConversationManager 初始化完成: maxTokens={}, dbUrl={}",
                builder.maxContextTokens, builder.dbUrl);
    }

    /**
     * 创建 Builder 实例。
     */
    public static Builder builder() {
        return new Builder();
    }

    // ========== 原有兼容接口 ==========

    /**
     * 添加一条消息到当前会话。
     * <p>
     * 消息同时写入内存缓冲和 SQLite，触发上下文窗口裁剪和记忆降级检查。
     * </p>
     *
     * @param message 对话消息
     */
    public void addMessage(ChatMessage message) {
        // 1. 添加到内存缓冲
        messageBuffer.add(message);

        // 2. 持久化到 SQLite
        try {
            sessionManager.addMessage(message);
        } catch (SQLException e) {
            log.error("消息持久化失败: {}", e.getMessage(), e);
        }

        // 3. 上下文窗口裁剪 + 记忆降级
        int beforeSize = messageBuffer.size();
        boolean hasSummary = degradationStrategy != null
                && degradationStrategy.getCurrentSummary() != null
                && !degradationStrategy.getCurrentSummary().isBlank();

        List<ChatMessage> fitted = contextWindow.fit(new ArrayList<>(messageBuffer), hasSummary);
        ContextWindow.TruncationInfo truncation = contextWindow.getLastTruncation();

        if (truncation != null && truncation.wasTruncated()) {
            // 从原始缓冲的头部收集被裁剪的消息（裁剪总是从最早的消息开始）
            int removedCount = beforeSize - fitted.size() + (hasSummary ? 1 : 0);
            if (removedCount > 0 && removedCount <= beforeSize) {
                List<ChatMessage> evicted = new ArrayList<>(messageBuffer.subList(0, removedCount));

                if (degradationStrategy != null) {
                    degradationStrategy.onMessagesEvicted(evicted, sessionManager.getCurrentSessionId());
                }
            }

            // 更新内存缓冲为裁剪后的内容
            messageBuffer.clear();
            messageBuffer.addAll(fitted);
        }
    }

    /**
     * 获取当前上下文窗口内的对话历史（不可变视图）。
     * <p>
     * 返回经过 {@link ContextWindow} 裁剪后的消息列表，确保不超过 token 限制。
     * </p>
     *
     * @return 对话消息列表
     */
    public List<ChatMessage> getHistory() {
        String summary = degradationStrategy != null ? degradationStrategy.getCurrentSummary() : null;
        boolean hasSummary = summary != null && !summary.isBlank();
        return Collections.unmodifiableList(contextWindow.fit(new ArrayList<>(messageBuffer), hasSummary));
    }

    /**
     * 清空当前会话的消息缓冲。
     * <p>
     * 注意：此方法仅清空内存缓冲，已持久化的消息不会删除。
     * 如需完全删除会话，请使用 {@link #closeSession(String, boolean)}。
     * </p>
     */
    public void clear() {
        messageBuffer.clear();
        if (degradationStrategy != null) {
            degradationStrategy.flushPendingBuffer();
        }
        log.debug("内存消息缓冲已清空");
    }

    /**
     * 当前会话的用户消息轮数。
     *
     * @return 用户消息数量
     */
    public int getTurnCount() {
        return (int) messageBuffer.stream()
                .filter(m -> ChatMessage.ROLE_USER.equals(m.role()))
                .count();
    }

    // ========== 新增加企业级接口 ==========

    // ---- 会话管理 ----

    /**
     * 创建新会话并设为当前活跃会话。
     *
     * @param title 会话标题，为空时自动生成
     * @return 新创建的会话
     */
    public ConversationSession createSession(String title) {
        try {
            clear(); // 清空当前缓冲
            return sessionManager.createSession(title);
        } catch (SQLException e) {
            log.error("创建会话失败: {}", e.getMessage(), e);
            throw new RuntimeException("创建会话失败", e);
        }
    }

    /**
     * 切换到指定会话，自动加载其最近的消息到内存缓冲。
     *
     * @param sessionId 目标会话 ID
     * @return 切换后的会话
     */
    public ConversationSession switchSession(String sessionId) {
        try {
            clear();
            ConversationSession session = sessionManager.switchSession(sessionId);

            // 从数据库加载消息到内存（懒加载：仅加载上下文窗口所需）
            List<ConversationRepository.MessageRow> rows =
                    sessionManager.getMessages(1, DEFAULT_MAX_CONTEXT_TOKENS);
            for (ConversationRepository.MessageRow row : rows) {
                messageBuffer.add(new ChatMessage(row.role(), row.content()));
            }

            log.info("已切换到会话: {}, 加载 {} 条消息", sessionId, rows.size());
            return session;
        } catch (SQLException e) {
            log.error("切换会话失败: {}", e.getMessage(), e);
            throw new RuntimeException("切换会话失败", e);
        }
    }

    /**
     * 关闭会话。
     *
     * @param sessionId   会话 ID，为 null 时关闭当前会话
     * @param keepHistory 是否保留历史消息和记忆
     */
    public void closeSession(String sessionId, boolean keepHistory) {
        try {
            if (keepHistory && degradationStrategy != null && !messageBuffer.isEmpty()) {
                // 关闭前对剩余消息生成摘要
                degradationStrategy.forceSummarize(
                        sessionId != null ? sessionId : sessionManager.getCurrentSessionId(),
                        new ArrayList<>(messageBuffer)
                );
            }
            sessionManager.closeSession(sessionId, keepHistory);
            clear();
        } catch (SQLException e) {
            log.error("关闭会话失败: {}", e.getMessage(), e);
            throw new RuntimeException("关闭会话失败", e);
        }
    }

    /**
     * 列出所有会话。
     *
     * @return 会话列表（按最近活动降序）
     */
    public List<ConversationSession> listSessions() {
        try {
            return sessionManager.listSessions();
        } catch (SQLException e) {
            log.error("列出会话失败: {}", e.getMessage(), e);
            return List.of();
        }
    }

    /**
     * 获取当前活跃会话。
     */
    public ConversationSession getCurrentSession() {
        return sessionManager.getCurrentSession();
    }

    // ---- 记忆检索 ----

    /**
     * 在全部记忆中搜索。
     *
     * @param query 查询文本
     * @param limit 最大返回数
     * @return 按相关度降序排列的搜索结果
     */
    public List<MemoryRetriever.SearchResult> searchMemories(String query, int limit) {
        return memoryRetriever.retrieve(query, MemoryRetriever.SCOPE_ALL_SESSIONS,
                sessionManager.getCurrentSessionId(), limit);
    }

    /**
     * 在指定范围内搜索记忆。
     *
     * @param query 查询文本
     * @param scope 搜索范围（current-session / all-sessions / long-term-only）
     * @param limit 最大返回数
     * @return 搜索结果
     */
    public List<MemoryRetriever.SearchResult> searchMemories(String query, String scope, int limit) {
        return memoryRetriever.retrieve(query, scope, sessionManager.getCurrentSessionId(), limit);
    }

    // ---- 上下文窗口 ----

    /**
     * 获取当前上下文窗口中的消息（应用 token 裁剪）。
     */
    public List<ChatMessage> getContextWindow() {
        return getHistory();
    }

    /**
     * 获取上下文窗口裁剪统计信息。
     */
    public ContextWindow.TruncationInfo getContextWindowInfo() {
        return contextWindow.getLastTruncation();
    }

    // ---- 记忆管理 ----

    /**
     * 手动保存一条长期记忆。
     */
    public void saveMemory(String type, String content) {
        MemoryEntry entry = MemoryEntry.permanent(
                java.util.UUID.randomUUID().toString(),
                type, content,
                sessionManager.getCurrentSessionId()
        );
        memoryStore.save(entry);
        log.info("长期记忆已保存: type={}", type);
    }

    /**
     * 手动对当前会话生成摘要。
     *
     * @return 生成的摘要文本
     */
    public String summarizeCurrentSession() {
        if (degradationStrategy == null) {
            log.warn("未配置 LlmClient，无法生成摘要");
            return "";
        }
        return degradationStrategy.forceSummarize(
                sessionManager.getCurrentSessionId(),
                new ArrayList<>(messageBuffer)
        );
    }

    /**
     * 清理过期的长期记忆。
     */
    public int cleanExpiredMemories() {
        return memoryStore.cleanExpired();
    }

    /**
     * 关闭资源（数据库连接等）。
     */
    public void shutdown() {
        if (degradationStrategy != null && degradationStrategy.hasPendingMessages()) {
            degradationStrategy.flushPendingBuffer();
        }
        repository.close();
        log.info("ConversationManager 已关闭");
    }

    // ========== Builder ==========

    /**
     * {@link ConversationManager} 的构建器。
     */
    public static class Builder {
        private String dbUrl = DEFAULT_DB_URL;
        private int maxContextTokens = DEFAULT_MAX_CONTEXT_TOKENS;
        private LlmClient llmClient;
        private TokenEstimator tokenEstimator;
        private MemoryStore memoryStore;

        /** 设置 SQLite 数据库文件路径 */
        public Builder dbUrl(String dbUrl) {
            this.dbUrl = dbUrl;
            return this;
        }

        /** 设置上下文窗口最大 token 数 */
        public Builder maxContextTokens(int maxContextTokens) {
            this.maxContextTokens = maxContextTokens;
            return this;
        }

        /** 设置 LLM 客户端（用于对话摘要生成），为 null 时禁用摘要功能 */
        public Builder llmClient(LlmClient llmClient) {
            this.llmClient = llmClient;
            return this;
        }

        /** 设置自定义 Token 估算器 */
        public Builder tokenEstimator(TokenEstimator tokenEstimator) {
            this.tokenEstimator = tokenEstimator;
            return this;
        }

        /** 设置自定义记忆存储实现 */
        public Builder memoryStore(MemoryStore memoryStore) {
            this.memoryStore = memoryStore;
            return this;
        }

        public ConversationManager build() {
            return new ConversationManager(this);
        }
    }
}
