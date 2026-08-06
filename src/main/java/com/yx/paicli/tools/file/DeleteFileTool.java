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
 * 文件删除工具，删除指定文件。
 */
@Component
public class DeleteFileTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(DeleteFileTool.class);

    @Override
    public String getName() {
        return "delete_file";
    }

    @Override
    public String getDescription() {
        return "删除指定的文件。";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("filePath", true, "要删除的文件绝对路径")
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
            return ToolResult.error("路径是目录而非文件，请使用其他工具: " + filePath);
        }

        try {
            Files.delete(path);
            log.debug("删除文件成功: {}", filePath);
            return ToolResult.success("文件删除成功: " + filePath);
        } catch (IOException e) {
            log.error("删除文件失败: {}", filePath, e);
            return ToolResult.error("删除文件失败: " + e.getMessage());
        }
    }
}
