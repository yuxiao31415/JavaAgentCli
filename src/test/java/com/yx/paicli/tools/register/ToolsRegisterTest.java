package com.yx.paicli.tools.register;

import com.yx.paicli.tools.Tool;
import com.yx.paicli.tools.ToolParameter;
import com.yx.paicli.tools.ToolResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ToolsRegister 单元测试。
 */
@DisplayName("ToolsRegister 测试")
class ToolsRegisterTest {

    private ToolsRegister register;

    @BeforeEach
    void setUp() {
        register = new ToolsRegister(List.of());
        register.init();
    }

    @Test
    @DisplayName("注册工具成功")
    void shouldRegisterTool() {
        Tool mockTool = createMockTool("test_tool", "测试工具");
        register.register(mockTool);

        assertEquals(1, register.size());
        assertTrue(register.getTool("test_tool").isPresent());
    }

    @Test
    @DisplayName("注册同名工具应抛出异常")
    void shouldThrowOnDuplicateName() {
        Tool tool1 = createMockTool("test_tool", "工具1");
        Tool tool2 = createMockTool("test_tool", "工具2");

        register.register(tool1);
        assertThrows(IllegalArgumentException.class, () -> register.register(tool2));
    }

    @Test
    @DisplayName("批量注册工具")
    void shouldRegisterAllTools() {
        Tool tool1 = createMockTool("tool_a", "工具A");
        Tool tool2 = createMockTool("tool_b", "工具B");

        register.registerAll(List.of(tool1, tool2));
        assertEquals(2, register.size());
    }

    @Test
    @DisplayName("查找已注册工具")
    void shouldFindRegisteredTool() {
        Tool mockTool = createMockTool("find_me", "查找测试");
        register.register(mockTool);

        Optional<Tool> found = register.getTool("find_me");
        assertTrue(found.isPresent());
        assertEquals("find_me", found.get().getName());
    }

    @Test
    @DisplayName("查找未注册工具返回空")
    void shouldReturnEmptyForUnknownTool() {
        Optional<Tool> found = register.getTool("unknown");
        assertTrue(found.isEmpty());
    }

    @Test
    @DisplayName("列出所有工具")
    void shouldListAllTools() {
        register.register(createMockTool("t1", "工具1"));
        register.register(createMockTool("t2", "工具2"));

        List<Tool> tools = register.listTools();
        assertEquals(2, tools.size());
    }

    @Test
    @DisplayName("空注册中心返回空列表")
    void shouldReturnEmptyListWhenNoTools() {
        assertTrue(register.listTools().isEmpty());
    }

    @Test
    @DisplayName("execute 执行已注册工具")
    void shouldExecuteRegisteredTool() {
        Tool mockTool = new Tool() {
            @Override
            public String getName() { return "exec_test"; }
            @Override
            public String getDescription() { return "执行测试"; }
            @Override
            public List<ToolParameter> getParameters() { return List.of(); }
            @Override
            public ToolResult execute(Map<String, Object> args) {
                return ToolResult.success("执行完成");
            }
        };
        register.register(mockTool);

        ToolResult result = register.execute("exec_test", Map.of());
        assertTrue(result.isSuccess());
        assertEquals("执行完成", result.getContent());
    }

    @Test
    @DisplayName("execute 未注册工具返回错误")
    void shouldReturnErrorForUnregisteredTool() {
        ToolResult result = register.execute("unknown_tool", Map.of());
        assertFalse(result.isSuccess());
        assertTrue(result.getErrorMessage().contains("未注册"));
    }

    @Test
    @DisplayName("getToolDefinitions 导出 JSON")
    void shouldExportToolDefinitions() {
        register.register(createMockTool("hello", "打招呼"));

        String json = register.getToolDefinitions();
        assertNotNull(json);
        assertTrue(json.contains("hello"));
        assertTrue(json.contains("打招呼"));
        assertTrue(json.contains("\"type\""));
        assertTrue(json.contains("\"function\""));
    }

    @Test
    @DisplayName("空注册中心导出空数组")
    void shouldExportEmptyArray() {
        String json = register.getToolDefinitions().trim();
        assertEquals("[]", json);
    }

    private Tool createMockTool(String name, String description) {
        return new Tool() {
            @Override
            public String getName() { return name; }

            @Override
            public String getDescription() { return description; }

            @Override
            public List<ToolParameter> getParameters() {
                return List.of(ToolParameter.string("input", true, "输入参数"));
            }

            @Override
            public ToolResult execute(Map<String, Object> args) {
                return ToolResult.success("ok");
            }
        };
    }
}
