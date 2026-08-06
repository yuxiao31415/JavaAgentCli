package com.yx.paicli.conversation.session;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yx.paicli.conversation.persistence.ConversationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 会话持久化仓库，封装 {@link ConversationSession} 的 CRUD 操作。
 * <p>
 * 使用 Jackson 序列化标签列表为 JSON 存储到 SQLite。
 * 提供按状态过滤、按最近活动排序等查询能力。
 * </p>
 */
public class SessionRepository {

    private static final Logger log = LoggerFactory.getLogger(SessionRepository.class);

    private final ConversationRepository repo;
    private final ObjectMapper objectMapper;

    public SessionRepository(ConversationRepository repo) {
        this.repo = repo;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 保存新会话。
     */
    public void save(ConversationSession session) throws SQLException {
        String sql = """
                INSERT INTO sessions (id, title, status, tags, created_at, last_modified_at, message_count)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        repo.executeUpdate(sql, ps -> {
            ps.setString(1, session.getId());
            ps.setString(2, session.getTitle());
            ps.setString(3, session.getStatus());
            ps.setString(4, serializeTags(session.getTags()));
            ps.setLong(5, session.getCreatedAt());
            ps.setLong(6, session.getLastModifiedAt());
            ps.setInt(7, session.getMessageCount());
        });
        log.debug("会话已保存: {}", session.getId());
    }

    /**
     * 更新会话元数据。
     */
    public void update(ConversationSession session) throws SQLException {
        String sql = """
                UPDATE sessions
                SET title = ?, status = ?, tags = ?, last_modified_at = ?, message_count = ?
                WHERE id = ?
                """;
        repo.executeUpdate(sql, ps -> {
            ps.setString(1, session.getTitle());
            ps.setString(2, session.getStatus());
            ps.setString(3, serializeTags(session.getTags()));
            ps.setLong(4, session.getLastModifiedAt());
            ps.setInt(5, session.getMessageCount());
            ps.setString(6, session.getId());
        });
    }

    /**
     * 更新会话消息计数。
     */
    public void updateMessageCount(String sessionId, int messageCount, long lastModifiedAt) throws SQLException {
        String sql = "UPDATE sessions SET message_count = ?, last_modified_at = ? WHERE id = ?";
        repo.executeUpdate(sql, ps -> {
            ps.setInt(1, messageCount);
            ps.setLong(2, lastModifiedAt);
            ps.setString(3, sessionId);
        });
    }

    /**
     * 按 ID 查找会话。
     */
    public ConversationSession findById(String id) throws SQLException {
        String sql = """
                SELECT id, title, status, tags, created_at, last_modified_at, message_count
                FROM sessions WHERE id = ?
                """;
        return repo.executeQuerySingle(sql,
                ps -> ps.setString(1, id),
                this::mapSession
        );
    }

    /**
     * 列出所有会话，按最近修改时间降序排列。
     */
    public List<ConversationSession> findAll() throws SQLException {
        String sql = """
                SELECT id, title, status, tags, created_at, last_modified_at, message_count
                FROM sessions ORDER BY last_modified_at DESC
                """;
        return repo.executeQuery(sql, ps -> {}, this::mapSession);
    }

    /**
     * 按状态过滤会话。
     */
    public List<ConversationSession> findByStatus(String status) throws SQLException {
        String sql = """
                SELECT id, title, status, tags, created_at, last_modified_at, message_count
                FROM sessions WHERE status = ? ORDER BY last_modified_at DESC
                """;
        return repo.executeQuery(sql,
                ps -> ps.setString(1, status),
                this::mapSession
        );
    }

    /**
     * 删除会话及其关联数据。
     */
    public void delete(String id, boolean keepMessages) throws SQLException {
        repo.executeInTransaction(conn -> {
            if (!keepMessages) {
                repo.deleteMessagesBySession(id);
            }
            repo.executeUpdate("DELETE FROM sessions WHERE id = ?",
                    ps -> ps.setString(1, id));
        });
        log.debug("会话已删除: {}, 保留消息: {}", id, keepMessages);
    }

    // ========== 辅助方法 ==========

    private ConversationSession mapSession(java.sql.ResultSet rs) throws SQLException {
        return new ConversationSession(
                rs.getString("id"),
                rs.getString("title"),
                rs.getString("status"),
                deserializeTags(rs.getString("tags")),
                rs.getLong("created_at"),
                rs.getLong("last_modified_at"),
                rs.getInt("message_count")
        );
    }

    private String serializeTags(List<String> tags) {
        try {
            return objectMapper.writeValueAsString(tags);
        } catch (JsonProcessingException e) {
            log.warn("标签序列化失败，返回空数组: {}", e.getMessage());
            return "[]";
        }
    }

    private List<String> deserializeTags(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.warn("标签反序列化失败: {}", e.getMessage());
            return new ArrayList<>();
        }
    }
}
