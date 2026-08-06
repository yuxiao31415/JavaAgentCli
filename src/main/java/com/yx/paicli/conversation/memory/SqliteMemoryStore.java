package com.yx.paicli.conversation.memory;

import com.yx.paicli.conversation.persistence.ConversationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

/**
 * 基于 SQLite 的记忆持久化存储实现。
 * <p>
 * 使用 {@link ConversationRepository} 进行数据库操作，
 * 查询时自动过滤已过期的记忆条目。
 * </p>
 */
public class SqliteMemoryStore implements MemoryStore {

    private static final Logger log = LoggerFactory.getLogger(SqliteMemoryStore.class);

    private final ConversationRepository repo;

    public SqliteMemoryStore(ConversationRepository repo) {
        this.repo = repo;
    }

    @Override
    public void save(MemoryEntry entry) {
        String id = entry.getId() != null ? entry.getId() : UUID.randomUUID().toString();
        try {
            repo.executeUpdate("""
                    INSERT OR REPLACE INTO memories (id, type, content, source_session_id,
                    created_at, expires_at, relevance_score)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, ps -> {
                ps.setString(1, id);
                ps.setString(2, entry.getType());
                ps.setString(3, entry.getContent());
                ps.setString(4, entry.getSourceSessionId());
                ps.setLong(5, entry.getCreatedAt());
                if (entry.getExpiresAt() != null) {
                    ps.setLong(6, entry.getExpiresAt());
                } else {
                    ps.setNull(6, java.sql.Types.INTEGER);
                }
                ps.setDouble(7, entry.getRelevanceScore());
            });
            log.debug("记忆条目已保存: id={}, type={}", id, entry.getType());
        } catch (SQLException e) {
            log.error("保存记忆条目失败: {}", e.getMessage(), e);
        }
    }

    @Override
    public MemoryEntry findById(String id) {
        try {
            return repo.executeQuerySingle(
                    "SELECT * FROM memories WHERE id = ? AND (expires_at IS NULL OR expires_at > ?)",
                    ps -> {
                        ps.setString(1, id);
                        ps.setLong(2, System.currentTimeMillis());
                    },
                    this::mapMemoryEntry
            );
        } catch (SQLException e) {
            log.error("查找记忆条目失败: {}", e.getMessage(), e);
            return null;
        }
    }

    @Override
    public List<MemoryEntry> findByType(String type) {
        try {
            return repo.executeQuery(
                    "SELECT * FROM memories WHERE type = ? AND (expires_at IS NULL OR expires_at > ?) "
                            + "ORDER BY created_at DESC",
                    ps -> {
                        ps.setString(1, type);
                        ps.setLong(2, System.currentTimeMillis());
                    },
                    this::mapMemoryEntry
            );
        } catch (SQLException e) {
            log.error("按类型查询记忆失败: {}", e.getMessage(), e);
            return List.of();
        }
    }

    @Override
    public List<MemoryEntry> findBySessionId(String sessionId) {
        try {
            return repo.executeQuery(
                    "SELECT * FROM memories WHERE source_session_id = ? "
                            + "AND (expires_at IS NULL OR expires_at > ?) "
                            + "ORDER BY created_at DESC",
                    ps -> {
                        ps.setString(1, sessionId);
                        ps.setLong(2, System.currentTimeMillis());
                    },
                    this::mapMemoryEntry
            );
        } catch (SQLException e) {
            log.error("按会话查询记忆失败: {}", e.getMessage(), e);
            return List.of();
        }
    }

    @Override
    public List<MemoryEntry> findAllValid() {
        try {
            return repo.executeQuery(
                    "SELECT * FROM memories WHERE expires_at IS NULL OR expires_at > ? "
                            + "ORDER BY created_at DESC",
                    ps -> ps.setLong(1, System.currentTimeMillis()),
                    this::mapMemoryEntry
            );
        } catch (SQLException e) {
            log.error("查询所有有效记忆失败: {}", e.getMessage(), e);
            return List.of();
        }
    }

    @Override
    public List<MemoryEntry> findAll() {
        try {
            return repo.executeQuery(
                    "SELECT * FROM memories ORDER BY created_at DESC",
                    ps -> {},
                    this::mapMemoryEntry
            );
        } catch (SQLException e) {
            log.error("查询所有记忆失败: {}", e.getMessage(), e);
            return List.of();
        }
    }

    @Override
    public void updateRelevanceScore(String id, double score) {
        try {
            repo.executeUpdate(
                    "UPDATE memories SET relevance_score = ? WHERE id = ?",
                    ps -> {
                        ps.setDouble(1, score);
                        ps.setString(2, id);
                    }
            );
        } catch (SQLException e) {
            log.error("更新记忆相关性分数失败: {}", e.getMessage(), e);
        }
    }

    @Override
    public boolean delete(String id) {
        try {
            int rows = repo.executeUpdate(
                    "DELETE FROM memories WHERE id = ?",
                    ps -> ps.setString(1, id)
            );
            return rows > 0;
        } catch (SQLException e) {
            log.error("删除记忆条目失败: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    public int cleanExpired() {
        try {
            return repo.executeUpdate(
                    "DELETE FROM memories WHERE expires_at IS NOT NULL AND expires_at <= ?",
                    ps -> ps.setLong(1, System.currentTimeMillis())
            );
        } catch (SQLException e) {
            log.error("清理过期记忆失败: {}", e.getMessage(), e);
            return 0;
        }
    }

    @Override
    public List<MemoryEntry> searchByKeyword(String keyword, int limit) {
        try {
            return repo.executeQuery(
                    "SELECT * FROM memories WHERE content LIKE ? "
                            + "AND (expires_at IS NULL OR expires_at > ?) "
                            + "ORDER BY created_at DESC LIMIT ?",
                    ps -> {
                        ps.setString(1, "%" + keyword + "%");
                        ps.setLong(2, System.currentTimeMillis());
                        ps.setInt(3, limit);
                    },
                    this::mapMemoryEntry
            );
        } catch (SQLException e) {
            log.error("关键词搜索记忆失败: {}", e.getMessage(), e);
            return List.of();
        }
    }

    // ========== 辅助方法 ==========

    private MemoryEntry mapMemoryEntry(ResultSet rs) throws SQLException {
        long expires = rs.getLong("expires_at");
        Long expiresAt = rs.wasNull() ? null : expires;

        return new MemoryEntry(
                rs.getString("id"),
                rs.getString("type"),
                rs.getString("content"),
                rs.getString("source_session_id"),
                rs.getLong("created_at"),
                expiresAt,
                rs.getDouble("relevance_score")
        );
    }
}
