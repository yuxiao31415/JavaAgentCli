package com.yx.paicli.tools.search;

import com.yx.paicli.tools.Tool;
import com.yx.paicli.tools.ToolParameter;
import com.yx.paicli.tools.ToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Stream;

/**
 * Grep 内容搜索工具，基于正则表达式递归搜索文件内容。
 * <p>
 * 支持按文件扩展名过滤搜索结果。
 * </p>
 */
@Component
public class GrepTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(GrepTool.class);
    private static final int MAX_RESULTS = 500;
    private static final int MAX_FILE_SIZE = 10 * 1024 * 1024; // 10 MB

    @Override
    public String getName() {
        return "grep";
    }

    @Override
    public String getDescription() {
        return "使用正则表达式递归搜索指定目录下的文件内容，返回匹配的文件路径、行号和行内容。支持文件类型过滤。";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("pattern", true, "正则表达式搜索模式"),
                ToolParameter.string("path", true, "搜索的根目录路径"),
                ToolParameter.string("fileTypes", false, "文件扩展名过滤，如 '.java,.xml'，不填则搜索所有文本文件")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String patternStr = (String) args.get("pattern");
        String searchPath = (String) args.get("path");
        String fileTypesStr = (String) args.get("fileTypes");

        if (patternStr == null || patternStr.isBlank()) {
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

        Pattern pattern;
        try {
            pattern = Pattern.compile(patternStr);
        } catch (PatternSyntaxException e) {
            return ToolResult.error("正则表达式语法错误: " + e.getMessage());
        }

        List<String> fileTypes = parseFileTypes(fileTypesStr);

        try (Stream<Path> files = Files.walk(rootPath)) {
            List<String> results = new ArrayList<>();
            int matchCount = 0;

            List<Path> fileList = files
                    .filter(Files::isRegularFile)
                    .filter(p -> fileTypes.isEmpty() || matchesFileType(p, fileTypes))
                    .toList();

            for (Path file : fileList) {
                if (matchCount >= MAX_RESULTS) {
                    break;
                }
                try {
                    if (Files.size(file) > MAX_FILE_SIZE) {
                        continue; // 跳过大文件
                    }
                    List<String> lines = Files.readAllLines(file);
                    for (int i = 0; i < lines.size(); i++) {
                        if (matchCount >= MAX_RESULTS) {
                            break;
                        }
                        if (pattern.matcher(lines.get(i)).find()) {
                            String relativePath = rootPath.relativize(file).toString();
                            results.add(String.format("%s:%d: %s", relativePath, i + 1, lines.get(i).strip()));
                            matchCount++;
                        }
                    }
                } catch (IOException e) {
                    log.debug("跳过不可读文件: {}", file);
                }
            }

            if (results.isEmpty()) {
                return ToolResult.success("未找到匹配 \"" + patternStr + "\" 的内容");
            }

            StringBuilder sb = new StringBuilder();
            sb.append("找到 ").append(matchCount).append(" 条匹配结果:\n\n");
            for (String result : results) {
                sb.append(result).append("\n");
            }
            if (matchCount >= MAX_RESULTS) {
                sb.append("\n(结果已截断，最多显示 ").append(MAX_RESULTS).append(" 条)");
            }

            return ToolResult.success(sb.toString());
        } catch (IOException e) {
            log.error("搜索异常: {}", searchPath, e);
            return ToolResult.error("搜索异常: " + e.getMessage());
        }
    }

    private List<String> parseFileTypes(String fileTypesStr) {
        List<String> types = new ArrayList<>();
        if (fileTypesStr != null && !fileTypesStr.isBlank()) {
            for (String ext : fileTypesStr.split(",")) {
                String trimmed = ext.trim();
                if (!trimmed.isEmpty()) {
                    types.add(trimmed.startsWith(".") ? trimmed : "." + trimmed);
                }
            }
        }
        return types;
    }

    private boolean matchesFileType(Path file, List<String> fileTypes) {
        String fileName = file.getFileName().toString().toLowerCase();
        return fileTypes.stream().anyMatch(ext -> fileName.endsWith(ext.toLowerCase()));
    }
}
