package com.yx.paicli.conversation.persistence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * 通用持久化仓库，封装 SQLite 数据库连接管理和基础 CRUD 操作。
 * <p>
 * 提供连接获取、事务支持以及通用的参数化查询辅助方法。
 * 不负责业务逻辑，仅作为数据访问抽象层。
 * </p>
 */
public class ConversationRepository {

    private static final Logger log = LoggerFactory.getLogger(ConversationRepository.class);

    private final DatabaseInitializer initializer;
    private Connection connection;

    public ConversationRepository(DatabaseInitializer initializer) {
        this.initializer = initializer;
    }

    /**
     * 获取数据库连接。如果尚未初始化或连接已关闭，则重新建立连接。
     */
    public Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = initializer.initialize();
        }
        return connection;
    }

    /**
     * 关闭数据库连接。
     */
    public void close() {
        if (connection != null) {
            try {
                if (!connection.isClosed()) {
                    connection.close();
                    log.info("数据库连接已关闭");
                }
            } catch (SQLException e) {
                log.error("关闭数据库连接时发生错误: {}", e.getMessage(), e);
            }
        }
    }

    /**
     * 在事务中执行一组操作。
     *
     * @param runnable 需要在事务中执行的操作
     */
    public void executeInTransaction(SqlRunnable runnable) throws SQLException {
        Connection conn = getConnection();
        boolean originalAutoCommit = conn.getAutoCommit();
        try {
            conn.setAutoCommit(false);
            runnable.run(conn);
            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            log.error("事务回滚: {}", e.getMessage(), e);
            throw e;
        } finally {
            conn.setAutoCommit(originalAutoCommit);
        }
    }

    /**
     * 执行单个更新操作（INSERT/UPDATE/DELETE），返回影响行数。
     */
    public int executeUpdate(String sql, PreparedStatementSetter setter) throws SQLException {
        Connection conn = getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setter.setParameters(ps);
            return ps.executeUpdate();
        }
    }

    /**
     * 执行更新操作并返回生成的主键。
     */
    public long executeInsert(String sql, PreparedStatementSetter setter) throws SQLException {
        Connection conn = getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            setter.setParameters(ps);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        return -1;
    }

    /**
     * 执行查询操作。
     */
    public <T> List<T> executeQuery(String sql, PreparedStatementSetter setter, RowMapper<T> mapper)
            throws SQLException {
        Connection conn = getConnection();
        List<T> results = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setter.setParameters(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapper.mapRow(rs));
                }
            }
        }
        return results;
    }

    /**
     * 执行返回单个结果的查询，无结果时返回 null。
     */
    public <T> T executeQuerySingle(String sql, PreparedStatementSetter setter, RowMapper<T> mapper)
            throws SQLException {
        List<T> results = executeQuery(sql, setter, mapper);
        return results.isEmpty() ? null : results.get(0);
    }

    // ========== 消息持久化扩展（任务 3.1） ==========

    /**
     * 批量写入消息到指定会话。
     */
    public void batchInsertMessages(String sessionId, List<MessageRow> messages) throws SQLException {
        String sql = """
                INSERT INTO messages (session_id, role, content, seq, created_at)
                VALUES (?, ?, ?, ?, ?)
                """;
        Connection conn = getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (MessageRow msg : messages) {
                ps.setString(1, sessionId);
                ps.setString(2, msg.role());
                ps.setString(3, msg.content());
                ps.setInt(4, msg.seq());
                ps.setLong(5, msg.createdAt());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * 按会话 ID 和序号范围查询消息（支持懒加载）。
     *
     * @param sessionId 会话 ID
     * @param fromSeq   起始序号（包含），用于分页
     * @param limit     最大返回条数
     */
    public List<MessageRow> findMessagesBySession(String sessionId, int fromSeq, int limit) throws SQLException {
        String sql = """
                SELECT id, session_id, role, content, seq, created_at
                FROM messages
                WHERE session_id = ? AND seq >= ?
                ORDER BY seq ASC
                LIMIT ?
                """;
        return executeQuery(sql, ps -> {
            ps.setString(1, sessionId);
            ps.setInt(2, fromSeq);
            ps.setInt(3, limit);
        }, rs -> new MessageRow(
                rs.getLong("id"),
                rs.getString("session_id"),
                rs.getString("role"),
                rs.getString("content"),
                rs.getInt("seq"),
                rs.getLong("created_at")
        ));
    }

    /**
     * 获取会话的最大消息序号。
     */
    public int getMaxMessageSeq(String sessionId) throws SQLException {
        String sql = "SELECT COALESCE(MAX(seq), 0) FROM messages WHERE session_id = ?";
        Integer result = executeQuerySingle(sql,
                ps -> ps.setString(1, sessionId),
                rs -> rs.getInt(1));
        return result != null ? result : 0;
    }

    /**
     * 删除会话的所有消息。
     */
    public int deleteMessagesBySession(String sessionId) throws SQLException {
        String sql = "DELETE FROM messages WHERE session_id = ?";
        return executeUpdate(sql, ps -> ps.setString(1, sessionId));
    }

    // ========== 功能接口 ==========

    @FunctionalInterface
    public interface PreparedStatementSetter {
        void setParameters(PreparedStatement ps) throws SQLException;
    }

    @FunctionalInterface
    public interface RowMapper<T> {
        T mapRow(ResultSet rs) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlRunnable {
        void run(Connection conn) throws SQLException;
    }

    /**
     * 消息行数据记录，用于数据库与业务层之间的数据传输。
     */
    public record MessageRow(long id, String sessionId, String role, String content, int seq, long createdAt) {
    }
}
