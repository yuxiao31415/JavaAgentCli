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
import java.util.List;
import java.util.Map;

/**
 * 文件读取工具，读取指定文件的文本内容。
 * <p>
 * 支持行数限制以防大文件导致内存溢出。
 * </p>
 */
@Component
public class ReadFileTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(ReadFileTool.class);
    private static final int DEFAULT_MAX_LINES = 2000;

    @Override
    public String getName() {
        return "read_file";
    }

    @Override
    public String getDescription() {
        return "读取指定文件的文本内容。支持行数限制，超出限制时返回截断提示。";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("filePath", true, "要读取的文件绝对路径"),
                ToolParameter.number("maxLines", false, "最大读取行数，默认 " + DEFAULT_MAX_LINES)
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String filePath = (String) args.get("filePath");
        if (filePath == null || filePath.isBlank()) {
            return ToolResult.error("参数 filePath 不能为空");
        }

        Path path = Path.of(filePath);
        if (!Files.exists(path)) {
            return ToolResult.error("文件不存在: " + filePath);
        }
        if (Files.isDirectory(path)) {
            return ToolResult.error("路径是目录而非文件: " + filePath);
        }
        if (!Files.isReadable(path)) {
            return ToolResult.error("文件不可读: " + filePath);
        }

        int maxLines = DEFAULT_MAX_LINES;
        Object maxLinesArg = args.get("maxLines");
        if (maxLinesArg instanceof Number) {
            maxLines = ((Number) maxLinesArg).intValue();
        }

        try {
            List<String> allLines = Files.readAllLines(path);
            if (allLines.isEmpty()) {
                return ToolResult.success("(空文件)");
            }

            StringBuilder sb = new StringBuilder();
            boolean truncated = allLines.size() > maxLines;
            List<String> lines = truncated ? allLines.subList(0, maxLines) : allLines;

            for (int i = 0; i < lines.size(); i++) {
                sb.append(String.format("%d\t%s%n", i + 1, lines.get(i)));
            }

            if (truncated) {
                sb.append(String.format("%n... (文件共 %d 行，仅显示前 %d 行)", allLines.size(), maxLines));
            }

            log.debug("读取文件成功: {} ({} 行)", filePath, allLines.size());
            return ToolResult.success(sb.toString());
        } catch (IOException e) {
            log.error("读取文件失败: {}", filePath, e);
            return ToolResult.error("读取文件失败: " + e.getMessage());
        }
    }
}
