package com.yx.paicli.tools.search;

import com.yx.paicli.tools.Tool;
import com.yx.paicli.tools.ToolParameter;
import com.yx.paicli.tools.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Glob 文件匹配工具，使用 Glob 模式匹配并查找文件。
 */
@Component
public class GlobTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(GlobTool.class);
    private static final int MAX_RESULTS = 500;

    @Override
    public String getName() {
        return "glob";
    }

    @Override
    public String getDescription() {
        return "使用 Glob 模式匹配文件路径，支持递归搜索。例如 '**/*.java' 匹配所有 Java 文件。";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("pattern", true, "Glob 模式，如 '**/*.java' 或 'src/**/*.xml'"),
                ToolParameter.string("path", true, "搜索的根目录路径")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String globPattern = (String) args.get("pattern");
        String searchPath = (String) args.get("path");

        if (globPattern == null || globPattern.isBlank()) {
            return ToolResult.error("参数 pattern 不能为空");
        }
        if (searchPath == null || searchPath.isBlank()) {
            return ToolResult.error("参数 path 不能为空");
        }

        Path rootPath = Path.of(searchPath);
        if (!Files.exists(rootPath)) {
            return ToolResult.error("搜索路径不存在: " + searchPath);
        }
        if (!Files.isDirectory(rootPath)) {
            return ToolResult.error("搜索路径不是目录: " + searchPath);
        }

        try {
            PathMatcher matcher = FileSystems.getDefault().getPathMatcher("glob:" + globPattern);

            List<Path> matches = new ArrayList<>();
            Files.walkFileTree(rootPath, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (matches.size() >= MAX_RESULTS) {
                        return FileVisitResult.TERMINATE;
                    }
                    Path relative = rootPath.relativize(file);
                    if (matcher.matches(relative) || matcher.matches(file)) {
                        matches.add(file);
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
            });

            if (matches.isEmpty()) {
                return ToolResult.success("未找到匹配模式 \"" + globPattern + "\" 的文件");
            }

            StringBuilder sb = new StringBuilder();
            sb.append("找到 ").append(matches.size()).append(" 个文件:\n");
            for (Path match : matches) {
                String relative = rootPath.relativize(match).toString();
                try {
                    long size = Files.size(match);
                    sb.append(relative).append(" (").append(formatSize(size)).append(")\n");
                } catch (IOException e) {
                    sb.append(relative).append("\n");
                }
            }
            if (matches.size() >= MAX_RESULTS) {
                sb.append("\n(结果已截断，最多显示 ").append(MAX_RESULTS).append(" 个文件)");
            }

            log.debug("Glob 搜索完成: {} -> {} 个文件", globPattern, matches.size());
            return ToolResult.success(sb.toString());
        } catch (Exception e) {
            log.error("Glob 搜索异常: {}", globPattern, e);
            return ToolResult.error("Glob 搜索异常: " + e.getMessage());
        }
    }

    private String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.1f MB", bytes / (1024.0 * 1024));
        return String.format("%.1f GB", bytes / (1024.0 * 1024 * 1024));
    }
}
