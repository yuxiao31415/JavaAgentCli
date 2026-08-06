package com.yx.paicli.tools.database;

import com.yx.paicli.tools.Tool;
import com.yx.paicli.tools.ToolParameter;
import com.yx.paicli.tools.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * SQLite 数据库查询工具，以只读模式执行 SELECT 查询。
 * <p>
 * 基于项目已有的 SQLite JDBC 依赖，支持结果集大小限制。
 * </p>
 */
@Component
public class SqliteQueryTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(SqliteQueryTool.class);
    private static final int DEFAULT_MAX_ROWS = 1000;

    @Override
    public String getName() {
        return "sqlite_query";
    }

    @Override
    public String getDescription() {
        return "以只读模式对 SQLite 数据库执行 SELECT 查询。支持结果集行数限制，默认最多返回 " + DEFAULT_MAX_ROWS + " 行。";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("dbPath", true, "SQLite 数据库文件路径"),
                ToolParameter.string("sql", true, "要执行的 SQL SELECT 查询语句"),
                ToolParameter.number("maxRows", false, "最大返回行数，默认 " + DEFAULT_MAX_ROWS)
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String dbPath = (String) args.get("dbPath");
        String sql = (String) args.get("sql");

        if (dbPath == null || dbPath.isBlank()) {
            return ToolResult.error("参数 dbPath 不能为空");
        }
        if (sql == null || sql.isBlank()) {
            return ToolResult.error("参数 sql 不能为空");
        }

        // 安全检查：只允许 SELECT 查询
        String upperSql = sql.trim().toUpperCase();
        if (!upperSql.startsWith("SELECT") && !upperSql.startsWith("PRAGMA")
                && !upperSql.startsWith("EXPLAIN")) {
            return ToolResult.error("该工具仅支持只读查询（SELECT/PRAGMA/EXPLAIN），不允许: " + sql);
        }

        Path path = Path.of(dbPath);
        if (!Files.exists(path)) {
            return ToolResult.error("数据库文件不存在: " + dbPath);
        }

        int maxRows = DEFAULT_MAX_ROWS;
        Object maxRowsArg = args.get("maxRows");
        if (maxRowsArg instanceof Number) {
            maxRows = ((Number) maxRowsArg).intValue();
        }

        String jdbcUrl = "jdbc:sqlite:" + path.toAbsolutePath().toString().replace('\\', '/');

        // SQLite 连接配置：只读模式
        try (Connection conn = DriverManager.getConnection(jdbcUrl + "?readonly=true");
             Statement stmt = conn.createStatement()) {

            stmt.setQueryTimeout(30); // 查询超时 30 秒
            ResultSet rs = stmt.executeQuery(sql);

            // 获取列信息
            ResultSetMetaData meta = rs.getMetaData();
            int columnCount = meta.getColumnCount();
            List<String> columnNames = new ArrayList<>();
            for (int i = 1; i <= columnCount; i++) {
                columnNames.add(meta.getColumnName(i));
            }

            // 读取数据
            List<List<String>> rows = new ArrayList<>();
            int rowCount = 0;
            while (rs.next() && rowCount < maxRows) {
                List<String> row = new ArrayList<>();
                for (int i = 1; i <= columnCount; i++) {
                    String value = rs.getString(i);
                    row.add(value != null ? value : "NULL");
                }
                rows.add(row);
                rowCount++;
            }

            boolean truncated = rs.next(); // 是否还有更多行

            // 构建结果
            StringBuilder result = new StringBuilder();

            // 列头
            result.append(String.join(" | ", columnNames)).append("\n");
            result.append("-".repeat(Math.min(80, columnNames.stream()
                    .mapToInt(String::length).max().orElse(10) * columnNames.size() + 3 * (columnNames.size() - 1)))).append("\n");

            // 数据行
            for (List<String> row : rows) {
                result.append(String.join(" | ", row)).append("\n");
            }

            result.append("\n").append(rowCount).append(" 行");
            if (truncated) {
                result.append(" (结果已截断，超过 ").append(maxRows).append(" 行的限制)");
            }

            log.debug("SQLite 查询成功: {} -> {} 行", dbPath, rowCount);
            return ToolResult.success(result.toString());
        } catch (SQLException e) {
            log.error("SQLite 查询失败: {} -> {}", dbPath, sql, e);
            return ToolResult.error("SQL 查询失败: " + e.getMessage());
        }
    }
}
