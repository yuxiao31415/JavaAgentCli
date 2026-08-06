package com.yx.paicli.conversation.persistence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * SQLite 数据库初始化器，负责在应用启动时自动创建所需的表结构。
 * <p>
 * 管理三张核心表：sessions（会话）、messages（消息）、memories（记忆）。
 * 使用 IF NOT EXISTS 保证幂等性，多次执行不会出错。
 * </p>
 */
public class DatabaseInitializer {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private static final String CREATE_SESSIONS_TABLE = """
            CREATE TABLE IF NOT EXISTS sessions (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'active',
                tags TEXT DEFAULT '[]',
                created_at INTEGER NOT NULL,
                last_modified_at INTEGER NOT NULL,
                message_count INTEGER DEFAULT 0
            );
            """;

    private static final String CREATE_MESSAGES_TABLE = """
            CREATE TABLE IF NOT EXISTS messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                session_id TEXT NOT NULL,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                seq INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE
            );
            """;

    private static final String CREATE_MESSAGES_INDEX = """
            CREATE INDEX IF NOT EXISTS idx_messages_session_seq
            ON messages(session_id, seq);
            """;

    private static final String CREATE_MEMORIES_TABLE = """
            CREATE TABLE IF NOT EXISTS memories (
                id TEXT PRIMARY KEY,
                type TEXT NOT NULL DEFAULT 'general',
                content TEXT NOT NULL,
                source_session_id TEXT,
                created_at INTEGER NOT NULL,
                expires_at INTEGER,
                relevance_score REAL DEFAULT 0.0,
                FOREIGN KEY (source_session_id) REFERENCES sessions(id) ON DELETE SET NULL
            );
            """;

    private static final String CREATE_MEMORIES_INDEX = """
            CREATE INDEX IF NOT EXISTS idx_memories_type
            ON memories(type);
            """;

    private final String dbUrl;

    /**
     * @param dbUrl SQLite 数据库连接 URL，如 "jdbc:sqlite:conversation.db"
     */
    public DatabaseInitializer(String dbUrl) {
        this.dbUrl = dbUrl;
    }

    /**
     * 执行数据库初始化，创建所有必要的表结构。
     * 使用 WAL 模式提升并发读写性能。
     *
     * @return 初始化完成后的数据库连接
     */
    public Connection initialize() throws SQLException {
        log.info("正在初始化 SQLite 数据库: {}", dbUrl);
        Connection conn = DriverManager.getConnection(dbUrl);

        try (Statement stmt = conn.createStatement()) {
            // 启用 WAL 模式以提升并发读写性能
            stmt.execute("PRAGMA journal_mode=WAL;");
            // 启用外键约束
            stmt.execute("PRAGMA foreign_keys=ON;");

            stmt.execute(CREATE_SESSIONS_TABLE);
            stmt.execute(CREATE_MESSAGES_TABLE);
            stmt.execute(CREATE_MESSAGES_INDEX);
            stmt.execute(CREATE_MEMORIES_TABLE);
            stmt.execute(CREATE_MEMORIES_INDEX);

            log.info("SQLite 数据库初始化完成，所有表结构已就绪");
        }

        return conn;
    }
}
