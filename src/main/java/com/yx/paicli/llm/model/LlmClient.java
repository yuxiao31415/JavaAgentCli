package com.yx.paicli.llm.model;

import java.util.List;
import java.util.function.Consumer;

/**
 * LLM 客户端统一抽象接口。
 * <p>
 * 所有 LLM 客户端实现（Spring AI、LangChain4j、OkHttp 等）必须实现此接口，
 * 使上层对话逻辑与具体实现解耦。
 * </p>
 */
public interface LlmClient {

    /**
     * 同步对话，返回完整响应文本。
     *
     * @param messages 对话消息列表
     * @param options  调用选项
     * @return LLM 响应文本
     */
    String chat(List<ChatMessage> messages, ChatOptions options);

    /**
     * 流式对话，通过回调逐 token 返回响应内容。
     *
     * @param messages 对话消息列表
     * @param onToken  每个 token 到达时的回调
     * @param options  调用选项
     */
    void chatStream(List<ChatMessage> messages, Consumer<String> onToken, ChatOptions options);
}
