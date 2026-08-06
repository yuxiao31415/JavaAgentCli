package com.yx.paicli.tools;

import java.util.List;
import java.util.Map;

/**
 * Agent 本地工具统一接口。
 * <p>
 * 所有本地工具（文件操作、Shell 执行、搜索等）必须实现此接口，
 * 使 {@code ToolsRegister} 能够统一管理和调度工具。
 * </p>
 */
public interface Tool {

    /**
     * 获取工具唯一名称，如 "read_file"、"shell_exec"。
     *
     * @return 工具名称
     */
    String getName();

    /**
     * 获取工具功能描述，供 LLM 理解工具用途。
     *
     * @return 工具描述
     */
    String getDescription();

    /**
     * 获取工具的参数定义列表。
     *
     * @return 参数定义列表，无参数时返回空列表
     */
    List<ToolParameter> getParameters();

    /**
     * 执行工具调用。
     *
     * @param args 参数键值对，key 对应 {@link ToolParameter#getName()}
     * @return 执行结果
     */
    ToolResult execute(Map<String, Object> args);
}
