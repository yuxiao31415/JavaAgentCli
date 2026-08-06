package com.yx.paicli.llm.model;

import lombok.Data;

/**
 * LLM 调用配置选项。
 */
@Data
public class ChatOptions {

    /** 温度参数，控制输出随机性，范围 0.0 ~ 2.0 */
    private double temperature = 0.7;

    /** 最大输出 token 数 */
    private int maxTokens = 8192;

    /** 模型名称，为 null 时使用 provider 默认配置 */
    private String model;

    public ChatOptions() {
    }

    public ChatOptions(double temperature, int maxTokens, String model) {
        this.temperature = temperature;
        this.maxTokens = maxTokens;
        this.model = model;
    }
}
