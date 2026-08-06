package com.yx.paicli.tools.file;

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
 * 文件工具集单元测试。
 */
@DisplayName("文件工具集测试")
class FileToolsTest {

    @TempDir
    Path tempDir;

    private ReadFileTool readFileTool;
    private WriteFileTool writeFileTool;
    private EditFileTool editFileTool;
    private DeleteFileTool deleteFileTool;
    private ListDirectoryTool listDirectoryTool;

    @BeforeEach
    void setUp() {
        readFileTool = new ReadFileTool();
        writeFileTool = new WriteFileTool();
        editFileTool = new EditFileTool();
        deleteFileTool = new DeleteFileTool();
        listDirectoryTool = new ListDirectoryTool();
    }

    // ===== ReadFileTool =====

    @Test
    @DisplayName("读取存在的文件")
    void shouldReadFile() throws IOException {
        Path file = tempDir.resolve("test.txt");
        Files.writeString(file, "Hello\nWorld");

        ToolResult result = readFileTool.execute(Map.of("filePath", file.toString()));
        assertTrue(result.isSuccess());
        assertTrue(result.getContent().contains("Hello"));
        assertTrue(result.getContent().contains("World"));
    }

    @Test
    @DisplayName("读取不存在的文件应返回错误")
    void shouldReturnErrorForMissingFile() {
        ToolResult result = readFileTool.execute(Map.of("filePath", tempDir.resolve("nope.txt").toString()));
        assertFalse(result.isSuccess());
        assertTrue(result.getErrorMessage().contains("不存在"));
    }

    @Test
    @DisplayName("读取目录应返回错误")
    void shouldReturnErrorForDirectory() {
        ToolResult result = readFileTool.execute(Map.of("filePath", tempDir.toString()));
        assertFalse(result.isSuccess());
        assertTrue(result.getErrorMessage().contains("目录"));
    }

    @Test
    @DisplayName("filePath 为空应返回错误")
    void shouldReturnErrorForEmptyPath() {
        ToolResult result = readFileTool.execute(Map.of("filePath", ""));
        assertFalse(result.isSuccess());
    }

    // ===== WriteFileTool =====

    @Test
    @DisplayName("写入文件成功")
    void shouldWriteFile() {
        Path file = tempDir.resolve("output.txt");
        ToolResult result = writeFileTool.execute(Map.of(
                "filePath", file.toString(),
                "content", "测试内容"
        ));
        assertTrue(result.isSuccess());
        assertTrue(Files.exists(file));
    }

    @Test
    @DisplayName("覆盖已存在文件")
    void shouldOverwriteFile() throws IOException {
        Path file = tempDir.resolve("overwrite.txt");
        Files.writeString(file, "原始内容");

        writeFileTool.execute(Map.of("filePath", file.toString(), "content", "新内容"));
        assertEquals("新内容", Files.readString(file));
    }

    @Test
    @DisplayName("自动创建父目录")
    void shouldCreateParentDirs() {
        Path file = tempDir.resolve("sub/dir/file.txt");
        ToolResult result = writeFileTool.execute(Map.of(
                "filePath", file.toString(),
                "content", "内容"
        ));
        assertTrue(result.isSuccess());
        assertTrue(Files.exists(file));
    }

    @Test
    @DisplayName("content 为空应返回错误")
    void shouldReturnErrorForNullContent() {
        java.util.HashMap<String, Object> args = new java.util.HashMap<>();
        args.put("filePath", tempDir.resolve("x.txt").toString());
        args.put("content", null);
        ToolResult result = writeFileTool.execute(args);
        assertFalse(result.isSuccess());
    }

    // ===== EditFileTool =====

    @Test
    @DisplayName("编辑文件成功")
    void shouldEditFile() throws IOException {
        Path file = tempDir.resolve("edit.txt");
        Files.writeString(file, "Hello World");

        ToolResult result = editFileTool.execute(Map.of(
                "filePath", file.toString(),
                "oldString", "World",
                "newString", "Java"
        ));
        assertTrue(result.isSuccess());
        assertEquals("Hello Java", Files.readString(file));
    }

    @Test
    @DisplayName("oldString 不唯一应返回错误")
    void shouldReturnErrorForNonUniqueMatch() throws IOException {
        Path file = tempDir.resolve("dup.txt");
        Files.writeString(file, "abc abc abc");

        ToolResult result = editFileTool.execute(Map.of(
                "filePath", file.toString(),
                "oldString", "abc",
                "newString", "xyz"
        ));
        assertFalse(result.isSuccess());
        assertTrue(result.getErrorMessage().contains("3 次"));
    }

    @Test
    @DisplayName("oldString 不存在应返回错误")
    void shouldReturnErrorForNoMatch() throws IOException {
        Path file = tempDir.resolve("nomatch.txt");
        Files.writeString(file, "nothing here");

        ToolResult result = editFileTool.execute(Map.of(
                "filePath", file.toString(),
                "oldString", "notfound",
                "newString", "x"
        ));
        assertFalse(result.isSuccess());
        assertTrue(result.getErrorMessage().contains("未在文件中找到"));
    }

    // ===== DeleteFileTool =====

    @Test
    @DisplayName("删除文件成功")
    void shouldDeleteFile() throws IOException {
        Path file = tempDir.resolve("to_delete.txt");
        Files.writeString(file, "delete me");

        ToolResult result = deleteFileTool.execute(Map.of("filePath", file.toString()));
        assertTrue(result.isSuccess());
        assertFalse(Files.exists(file));
    }

    @Test
    @DisplayName("删除不存在的文件应返回错误")
    void shouldReturnErrorForMissingFileOnDelete() {
        ToolResult result = deleteFileTool.execute(Map.of("filePath", tempDir.resolve("ghost.txt").toString()));
        assertFalse(result.isSuccess());
    }

    // ===== ListDirectoryTool =====

    @Test
    @DisplayName("列出目录内容")
    void shouldListDirectory() throws IOException {
        Files.createFile(tempDir.resolve("a.txt"));
        Files.createFile(tempDir.resolve("b.txt"));
        Files.createDirectory(tempDir.resolve("subdir"));

        ToolResult result = listDirectoryTool.execute(Map.of("dirPath", tempDir.toString()));
        assertTrue(result.isSuccess());
        String content = result.getContent();
        assertTrue(content.contains("a.txt"));
        assertTrue(content.contains("b.txt"));
        assertTrue(content.contains("subdir"));
    }

    @Test
    @DisplayName("列出空目录")
    void shouldHandleEmptyDirectory() {
        ToolResult result = listDirectoryTool.execute(Map.of("dirPath", tempDir.toString()));
        assertTrue(result.isSuccess());
        assertTrue(result.getContent().contains("空目录"));
    }

    @Test
    @DisplayName("列出不存在的目录应返回错误")
    void shouldReturnErrorForMissingDirectory() {
        ToolResult result = listDirectoryTool.execute(Map.of("dirPath", tempDir.resolve("nope").toString()));
        assertFalse(result.isSuccess());
    }
}
