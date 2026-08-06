package com.yx.paicli.conversation.session;

import com.yx.paicli.conversation.persistence.ConversationRepository;
import com.yx.paicli.llm.model.ChatMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

/**
 * 会话生命周期管理器，负责会话的创建、切换、关闭和列表查询。
 * <p>
 * 维护当前活跃会话引用，所有会话操作同时持久化到 SQLite。
 * 集成消息持久化，添加消息时自动写入数据库。
 * </p>
 */
public class SessionManager {

    private static final Logger log = LoggerFactory.getLogger(SessionManager.class);

    private final SessionRepository sessionRepo;
    private final ConversationRepository repo;
    private ConversationSession currentSession;

    public SessionManager(SessionRepository sessionRepo, ConversationRepository repo) {
        this.sessionRepo = sessionRepo;
        this.repo = repo;
    }

    /**
     * 创建新会话并设为当前活跃会话。
     *
     * @param title 会话标题，为空时自动生成
     * @return 新创建的会话
     */
    public ConversationSession createSession(String title) throws SQLException {
        String id = UUID.randomUUID().toString();
        if (title == null || title.isBlank()) {
            title = "会话 " + System.currentTimeMillis();
        }
        ConversationSession session = new ConversationSession(id, title);
        sessionRepo.save(session);
        currentSession = session;
        log.info("已创建会话: {} ({})", title, id);
        return session;
    }

    /**
     * 切换到指定会话。
     *
     * @param sessionId 目标会话 ID
     * @throws IllegalArgumentException 如果会话不存在
     */
    public ConversationSession switchSession(String sessionId) throws SQLException {
        ConversationSession session = sessionRepo.findById(sessionId);
        if (session == null) {
            throw new IllegalArgumentException("会话不存在: " + sessionId);
        }
        currentSession = session;
        log.info("已切换到会话: {} ({})", session.getTitle(), sessionId);
        return session;
    }

    /**
     * 关闭当前或指定会话。
     *
     * @param sessionId   会话 ID，为 null 时关闭当前会话
     * @param keepHistory 是否保留历史消息
     */
    public void closeSession(String sessionId, boolean keepHistory) throws SQLException {
        ConversationSession session;
        if (sessionId != null) {
            session = sessionRepo.findById(sessionId);
        } else {
            session = currentSession;
        }

        if (session == null) {
            throw new IllegalArgumentException("没有可关闭的会话");
        }

        if (keepHistory) {
            session.close();
            sessionRepo.update(session);
            log.info("会话已关闭（保留历史）: {}", session.getId());
        } else {
            sessionRepo.delete(session.getId(), false);
            log.info("会话已删除（含历史消息）: {}", session.getId());
        }

        if (currentSession != null && currentSession.getId().equals(session.getId())) {
            currentSession = null;
        }
    }

    /**
     * 列出所有会话，按最近活动降序排列。
     */
    public List<ConversationSession> listSessions() throws SQLException {
        return sessionRepo.findAll();
    }

    /**
     * 按状态过滤会话列表。
     */
    public List<ConversationSession> listSessionsByStatus(String status) throws SQLException {
        return sessionRepo.findByStatus(status);
    }

    /**
     * 获取当前活跃会话。
     *
     * @return 当前会话，可能为 null
     */
    public ConversationSession getCurrentSession() {
        return currentSession;
    }

    /**
     * 获取当前会话 ID，无活跃会话时返回 null。
     */
    public String getCurrentSessionId() {
        return currentSession != null ? currentSession.getId() : null;
    }

    /**
     * 更新会话标签。
     */
    public void updateTags(String sessionId, List<String> tags) throws SQLException {
        ConversationSession session = getSession(sessionId);
        for (String tag : tags) {
            session.addTag(tag);
        }
        sessionRepo.update(session);
    }

    /**
     * 更新会话标题。
     */
    public void updateTitle(String sessionId, String title) throws SQLException {
        ConversationSession session = getSession(sessionId);
        session.setTitle(title);
        sessionRepo.update(session);
    }

    // ========== 消息持久化集成（任务 3.2） ==========

    /**
     * 向当前会话添加一条消息，同时持久化到数据库并更新消息计数。
     *
     * @param message 要添加的对话消息
     */
    public void addMessage(ChatMessage message) throws SQLException {
        if (currentSession == null) {
            // 没有活跃会话时自动创建一个
            createSession(null);
        }
        String sessionId = currentSession.getId();
        int nextSeq = repo.getMaxMessageSeq(sessionId) + 1;

        ConversationRepository.MessageRow row = new ConversationRepository.MessageRow(
                0, sessionId, message.role(), message.content(), nextSeq, System.currentTimeMillis()
        );
        repo.batchInsertMessages(sessionId, List.of(row));

        currentSession.incrementMessageCount();
        sessionRepo.updateMessageCount(sessionId, currentSession.getMessageCount(),
                currentSession.getLastModifiedAt());
    }

    /**
     * 获取当前会话的消息列表（懒加载，仅加载上下文窗口所需）。
     *
     * @param fromSeq 起始序号
     * @param limit   最大条数
     */
    public List<ConversationRepository.MessageRow> getMessages(int fromSeq, int limit) throws SQLException {
        if (currentSession == null) {
            return List.of();
        }
        return repo.findMessagesBySession(currentSession.getId(), fromSeq, limit);
    }

    /**
     * 获取当前会话的所有消息。
     */
    public List<ConversationRepository.MessageRow> getAllMessages() throws SQLException {
        if (currentSession == null) {
            return List.of();
        }
        return repo.findMessagesBySession(currentSession.getId(), 1, Integer.MAX_VALUE);
    }

    // ========== 内部辅助方法 ==========

    private ConversationSession getSession(String sessionId) throws SQLException {
        ConversationSession session = sessionRepo.findById(sessionId != null ? sessionId : getCurrentSessionId());
        if (session == null) {
            throw new IllegalArgumentException("会话不存在: " + sessionId);
        }
        return session;
    }

    /**
     * 从数据库恢复指定会话到当前活跃状态。
     */
    public void restoreSession(String sessionId) throws SQLException {
        ConversationSession session = sessionRepo.findById(sessionId);
        if (session == null) {
            throw new IllegalArgumentException("无法恢复，会话不存在: " + sessionId);
        }
        currentSession = session;
        log.info("已恢复会话: {} ({})", session.getTitle(), sessionId);
    }
}
