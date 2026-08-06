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
 * 文件写入工具，创建或覆盖写入文件。
 * <p>
 * 如果目标文件的父目录不存在，会自动创建。
 * </p>
 */
@Component
public class WriteFileTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(WriteFileTool.class);

    @Override
    public String getName() {
        return "write_file";
    }

    @Override
    public String getDescription() {
        return "将内容写入指定文件。如果文件已存在则覆盖，父目录不存在时自动创建。";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("filePath", true, "要写入的文件绝对路径"),
                ToolParameter.string("content", true, "要写入的文件内容")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String filePath = (String) args.get("filePath");
        String content = (String) args.get("content");

        if (filePath == null || filePath.isBlank()) {
            return ToolResult.error("参数 filePath 不能为空");
        }
        if (content == null) {
            return ToolResult.error("参数 content 不能为空");
        }

        Path path = Path.of(filePath);
        try {
            // 自动创建父目录
            Path parent = path.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
                log.debug("自动创建父目录: {}", parent);
            }

            Files.writeString(path, content);
            log.debug("写入文件成功: {} ({} 字符)", filePath, content.length());
            return ToolResult.success("文件写入成功: " + filePath);
        } catch (IOException e) {
            log.error("写入文件失败: {}", filePath, e);
            return ToolResult.error("写入文件失败: " + e.getMessage());
        }
    }
}
