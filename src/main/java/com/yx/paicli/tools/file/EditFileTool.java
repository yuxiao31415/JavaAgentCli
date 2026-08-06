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
 * 文件编辑工具，通过精确字符串替换实现文件编辑。
 * <p>
 * 搜索 oldString 在文件中的出现位置并替换为 newString。
 * oldString 必须恰好出现一次，出现零次或多次时报错。
 * </p>
 */
@Component
public class EditFileTool implements Tool {

    private static final Logger log = LoggerFactory.getLogger(EditFileTool.class);

    @Override
    public String getName() {
        return "edit_file";
    }

    @Override
    public String getDescription() {
        return "通过精确字符串替换编辑文件。oldString 必须在文件中恰好出现一次，否则返回错误。";
    }

    @Override
    public List<ToolParameter> getParameters() {
        return List.of(
                ToolParameter.string("filePath", true, "要编辑的文件绝对路径"),
                ToolParameter.string("oldString", true, "要被替换的原始文本，必须在文件中唯一出现"),
                ToolParameter.string("newString", true, "替换后的新文本")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String filePath = (String) args.get("filePath");
        String oldString = (String) args.get("oldString");
        String newString = (String) args.get("newString");

        if (filePath == null || filePath.isBlank()) {
            return ToolResult.error("参数 filePath 不能为空");
        }
        if (oldString == null) {
            return ToolResult.error("参数 oldString 不能为空");
        }
        if (newString == null) {
            return ToolResult.error("参数 newString 不能为空");
        }

        Path path = Path.of(filePath);
        if (!Files.exists(path)) {
            return ToolResult.error("文件不存在: " + filePath);
        }

        try {
            String content = Files.readString(path);
            int count = countOccurrences(content, oldString);

            if (count == 0) {
                return ToolResult.error("未在文件中找到匹配的文本，请检查 oldString 是否正确。");
            }
            if (count > 1) {
                return ToolResult.error(
                        "oldString 在文件中出现了 " + count + " 次，不是唯一匹配。请提供更多上下文使匹配唯一。");
            }

            String newContent = content.replace(oldString, newString);
            Files.writeString(path, newContent);
            log.debug("编辑文件成功: {}", filePath);
            return ToolResult.success("文件编辑成功: " + filePath);
        } catch (IOException e) {
            log.error("编辑文件失败: {}", filePath, e);
            return ToolResult.error("编辑文件失败: " + e.getMessage());
        }
    }

    /**
     * 统计子字符串在内容中出现的次数。
     */
    private int countOccurrences(String content, String search) {
        int count = 0;
        int idx = 0;
        while ((idx = content.indexOf(search, idx)) != -1) {
            count++;
            idx += search.length();
        }
        return count;
    }
}
