package com.yx.paicli.tools.register;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yx.paicli.tools.Tool;
import com.yx.paicli.tools.ToolParameter;
import com.yx.paicli.tools.ToolResult;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工具注册中心，统一管理所有 Agent 本地工具。
 * <p>
 * 作为 Spring Component 单例，在容器启动时通过 {@code @Autowired List<Tool>}
 * 自动收集所有 Tool Bean 并注册。同时保留手动注册入口用于运行时动态添加工具。
 * </p>
 */
@Component
public class ToolsRegister {

    private static final Logger log = LoggerFactory.getLogger(ToolsRegister.class);

    private final Map<String, Tool> tools = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<Tool> autoDiscoveredTools;

    /**
     * Spring 构造器注入所有 Tool Bean。
     * <p>
     * 通过 {@code @Autowired} 自动收集容器中所有实现了 {@link Tool} 接口的 Bean。
     * 如果没有 Tool Bean，传入空列表。
     * </p>
     */
    public ToolsRegister(List<Tool> autoDiscoveredTools) {
        this.autoDiscoveredTools = autoDiscoveredTools != null ? autoDiscoveredTools : List.of();
    }

    /**
     * 容器启动后自动注册所有发现的 Tool Bean。
     */
    @PostConstruct
    public void init() {
        if (!autoDiscoveredTools.isEmpty()) {
            registerAll(autoDiscoveredTools);
            log.info("自动注册了 {} 个工具", autoDiscoveredTools.size());
        } else {
            log.info("未发现任何 Tool Bean，工具注册中心为空");
        }
    }

    /**
     * 注册单个工具。
     *
     * @param tool 工具实例
     * @throws IllegalArgumentException 如果已存在同名工具
     */
    public void register(Tool tool) {
        String name = tool.getName();
        if (tools.containsKey(name)) {
            throw new IllegalArgumentException(
                    "工具 \"" + name + "\" 已注册，不允许覆盖。请使用不同的工具名称。");
        }
        tools.put(name, tool);
        log.debug("注册工具: {}", name);
    }

    /**
     * 批量注册工具。
     *
     * @param toolList 工具列表
     */
    public void registerAll(List<Tool> toolList) {
        for (Tool tool : toolList) {
            register(tool);
        }
    }

    /**
     * 按名称查找工具。
     *
     * @param name 工具名称
     * @return 工具实例的 Optional，未注册时为空
     */
    public Optional<Tool> getTool(String name) {
        return Optional.ofNullable(tools.get(name));
    }

    /**
     * 获取所有已注册的工具。
     *
     * @return 工具列表（不可变视图）
     */
    public List<Tool> listTools() {
        return List.copyOf(tools.values());
    }

    /**
     * 按名称执行已注册的工具。
     *
     * @param name 工具名称
     * @param args 参数键值对
     * @return 执行结果
     */
    public ToolResult execute(String name, Map<String, Object> args) {
        Tool tool = tools.get(name);
        if (tool == null) {
            return ToolResult.error("工具 \"" + name + "\" 未注册，请先注册后再调用。");
        }
        try {
            return tool.execute(args);
        } catch (Exception e) {
            log.error("工具 \"{}\" 执行异常", name, e);
            return ToolResult.error("工具执行异常: " + e.getMessage());
        }
    }

    /**
     * 获取 LLM Function Calling 兼容格式的工具定义列表。
     * <p>
     * 返回的 JSON 格式适用于 OpenAI / Spring AI 的 Function Calling 规范。
     * </p>
     *
     * @return Function Calling 格式的工具定义 JSON 字符串
     */
    public String getToolDefinitions() {
        if (tools.isEmpty()) {
            return "[]";
        }

        List<Map<String, Object>> functionList = new ArrayList<>();
        for (Tool tool : tools.values()) {
            Map<String, Object> funcDef = new LinkedHashMap<>();
            funcDef.put("type", "function");

            Map<String, Object> function = new LinkedHashMap<>();
            function.put("name", tool.getName());
            function.put("description", tool.getDescription());
            function.put("parameters", buildParametersSchema(tool.getParameters()));

            funcDef.put("function", function);
            functionList.add(funcDef);
        }
        try {
            return objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValueAsString(functionList);
        } catch (JsonProcessingException e) {
            log.error("序列化工具定义失败", e);
            return "[]";
        }
    }

    /**
     * 获取已注册的工具数量。
     *
     * @return 工具数量
     */
    public int size() {
        return tools.size();
    }

    /**
     * 构建参数的 JSON Schema。
     */
    private Map<String, Object> buildParametersSchema(List<ToolParameter> params) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");

        Map<String, Object> properties = new LinkedHashMap<>();
        List<String> required = new ArrayList<>();

        for (ToolParameter param : params) {
            Map<String, Object> propDef = new LinkedHashMap<>();
            propDef.put("type", param.getType());
            propDef.put("description", param.getDescription());
            properties.put(param.getName(), propDef);

            if (param.isRequired()) {
                required.add(param.getName());
            }
        }

        schema.put("properties", properties);
        if (!required.isEmpty()) {
            schema.put("required", required);
        }
        return schema;
    }
}
