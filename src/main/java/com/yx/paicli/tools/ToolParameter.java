package com.yx.paicli.tools;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 工具参数定义，描述工具接受的一个输入参数。
 * <p>
 * 可序列化为 JSON Schema 兼容格式，供 LLM Function Calling 使用。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ToolParameter {

    /** 参数名称 */
    private String name;

    /** 参数类型：string, number, boolean, object, array */
    private String type;

    /** 是否必填 */
    private boolean required;

    /** 参数描述 */
    private String description;

    /**
     * 创建一个字符串类型参数。
     */
    public static ToolParameter string(String name, boolean required, String description) {
        return ToolParameter.builder()
                .name(name)
                .type("string")
                .required(required)
                .description(description)
                .build();
    }

    /**
     * 创建一个数值类型参数。
     */
    public static ToolParameter number(String name, boolean required, String description) {
        return ToolParameter.builder()
                .name(name)
                .type("number")
                .required(required)
                .description(description)
                .build();
    }

    /**
     * 创建一个布尔类型参数。
     */
    public static ToolParameter bool(String name, boolean required, String description) {
        return ToolParameter.builder()
                .name(name)
                .type("boolean")
                .required(required)
                .description(description)
                .build();
    }
}
