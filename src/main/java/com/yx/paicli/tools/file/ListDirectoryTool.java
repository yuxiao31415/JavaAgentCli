package com.yx.paicli.tools.file;

import com.yx.paicli.tools.Tool;
import com.yx.paicli.tools.ToolParameter;
import com.yx.paicli.tools.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 目录列表工具，列出指定目录中的文件和子目录。
 */
@Component
public class ListDirectoryTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(ListDirectoryTool.class);

    @Override
    public String getName() {
        return "list_directory";
    }

    @Override
    public String getDescription() {
        return "列出指定目录中的文件和子目录。";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("dirPath", true, "要列出的目录绝对路径")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String dirPath = (String) args.get("dirPath");

        if (dirPath == null || dirPath.isBlank()) {
            return ToolResult.error("参数 dirPath 不能为空");
        }

        Path path = Path.of(dirPath);
        if (!Files.exists(path)) {
            return ToolResult.error("目录不存在: " + dirPath);
        }
        if (!Files.isDirectory(path)) {
            return ToolResult.error("路径不是目录: " + dirPath);
        }

        try (Stream<Path> entries = Files.list(path)) {
            StringBuilder sb = new StringBuilder();
            sb.append(dirPath).append("\n");

            List<Path> sorted = entries.sorted(
                    Comparator.comparing((Path p) -> !Files.isDirectory(p))
                            .thenComparing(Path::getFileName)
            ).toList();

            if (sorted.isEmpty()) {
                sb.append("(空目录)");
                return ToolResult.success(sb.toString());
            }

            for (Path entry : sorted) {
                String prefix = Files.isDirectory(entry) ? "📁 " : "📄 ";
                String name = entry.getFileName().toString();
                String sizeInfo = "";
                if (!Files.isDirectory(entry)) {
                    try {
                        long size = Files.size(entry);
                        sizeInfo = " (" + formatSize(size) + ")";
                    } catch (IOException ignored) {
                        // ignore
                    }
                }
                sb.append(prefix).append(name).append(sizeInfo).append("\n");
            }

            log.debug("列出目录成功: {} ({} 项)", dirPath, sorted.size());
            return ToolResult.success(sb.toString());
        } catch (IOException e) {
            log.error("列出目录失败: {}", dirPath, e);
            return ToolResult.error("列出目录失败: " + e.getMessage());
        }
    }

    private String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.1f MB", bytes / (1024.0 * 1024));
        return String.format("%.1f GB", bytes / (1024.0 * 1024 * 1024));
    }
}
