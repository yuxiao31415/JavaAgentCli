package com.yx.paicli.tools;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 工具执行结果。
 * <p>
 * 包含执行状态、输出内容和错误信息。
 * 使用静态工厂方法创建成功或失败的结果。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ToolResult {

    /** 执行是否成功 */
    private boolean success;

    /** 执行输出内容 */
    private String content;

    /** 错误信息（仅在 success=false 时有意义） */
    private String errorMessage;

    /**
     * 创建一个执行成功的结果。
     *
     * @param content 输出内容
     * @return 成功结果
     */
    public static ToolResult success(String content) {
        return ToolResult.builder()
                .success(true)
                .content(content)
                .build();
    }

    /**
     * 创建一个执行失败的结果。
     *
     * @param errorMessage 错误描述
     * @return 失败结果
     */
    public static ToolResult error(String errorMessage) {
        return ToolResult.builder()
                .success(false)
                .errorMessage(errorMessage)
                .build();
    }
}
