package com.yx.paicli.tools.search;

import com.yx.paicli.tools.ToolResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 搜索工具集单元测试。
 */
@DisplayName("搜索工具集测试")
class SearchToolsTest {

    @TempDir
    Path tempDir;

    private GrepTool grepTool;
    private GlobTool globTool;

    @BeforeEach
    void setUp() throws IOException {
        grepTool = new GrepTool();
        globTool = new GlobTool();

        // 创建测试文件结构
        Files.writeString(tempDir.resolve("Hello.java"), "public class Hello {\n    public static void main(String[] args) {\n        sayHello();\n    }\n\n    static void sayHello() {\n        System.out.println(\"Hello!\");\n    }\n}\n");
        Files.writeString(tempDir.resolve("Config.xml"), "<config><name>test</name></config>");
        Files.writeString(tempDir.resolve("notes.txt"), "TODO: fix bug\nFIXME: refactor\nNOTE: review");

        Path subDir = tempDir.resolve("sub");
        Files.createDirectory(subDir);
        Files.writeString(subDir.resolve("Util.java"), "package sub;\npublic class Util {\n    public static String trim(String s) { return s.trim(); }\n}\n");
    }

    // ===== GrepTool =====

    @Test
    @DisplayName("搜索匹配内容")
    void shouldGrepForPattern() {
        ToolResult result = grepTool.execute(Map.of(
                "pattern", "class",
                "path", tempDir.toString()
        ));
        assertTrue(result.isSuccess());
        assertTrue(result.getContent().contains("Hello.java"));
        assertTrue(result.getContent().contains("Util.java"));
        assertTrue(result.getContent().contains("class"));
    }

    @Test
    @DisplayName("按文件类型过滤")
    void shouldFilterByFileType() {
        ToolResult result = grepTool.execute(Map.of(
                "pattern", "class",
                "path", tempDir.toString(),
                "fileTypes", ".java"
        ));
        assertTrue(result.isSuccess());
        assertTrue(result.getContent().contains("Hello.java"));
        // Config.xml 不应该出现在结果中（虽然也包含 class? 不，xml 里没有 class）
        assertFalse(result.getContent().contains("Config.xml"));
    }

    @Test
    @DisplayName("无匹配结果")
    void shouldReturnNoMatchMessage() {
        ToolResult result = grepTool.execute(Map.of(
                "pattern", "ZZZNOTFOUNDZZZ",
                "path", tempDir.toString()
        ));
        assertTrue(result.isSuccess());
        assertTrue(result.getContent().contains("未找到匹配"));
    }

    @Test
    @DisplayName("搜索路径不存在应返回错误")
    void shouldReturnErrorForBadPath() {
        ToolResult result = grepTool.execute(Map.of(
                "pattern", ".*",
                "path", tempDir.resolve("nope").toString()
        ));
        assertFalse(result.isSuccess());
    }

    @Test
    @DisplayName("正则语法错误应返回错误")
    void shouldReturnErrorForBadRegex() {
        ToolResult result = grepTool.execute(Map.of(
                "pattern", "[",
                "path", tempDir.toString()
        ));
        assertFalse(result.isSuccess());
        assertTrue(result.getErrorMessage().contains("正则表达式"));
    }

    // ===== GlobTool =====

    @Test
    @DisplayName("Glob 匹配 Java 文件")
    void shouldGlobForJavaFiles() {
        ToolResult result = globTool.execute(Map.of(
                "pattern", "**/*.java",
                "path", tempDir.toString()
        ));
        assertTrue(result.isSuccess());
        assertTrue(result.getContent().contains("Hello.java"));
        assertTrue(result.getContent().contains("Util.java"));
    }

    @Test
    @DisplayName("Glob 无匹配文件")
    void shouldReturnNoMatchForGlob() {
        ToolResult result = globTool.execute(Map.of(
                "pattern", "**/*.py",
                "path", tempDir.toString()
        ));
        assertTrue(result.isSuccess());
        assertTrue(result.getContent().contains("未找到"));
    }

    @Test
    @DisplayName("Glob 路径不存在应返回错误")
    void shouldReturnErrorForBadGlobPath() {
        ToolResult result = globTool.execute(Map.of(
                "pattern", "*",
                "path", tempDir.resolve("ghost").toString()
        ));
        assertFalse(result.isSuccess());
    }
}
