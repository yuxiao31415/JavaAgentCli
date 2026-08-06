package com.yx.paicli.conversation.context;

import com.yx.paicli.llm.model.ChatMessage;

/**
 * Token 估算接口，用于估算对话消息的 token 数量。
 * <p>
 * 不同的实现可以提供不同的估算精度：
 * 从简单的字符比例估算到精确的 tokenizer（如 tiktoken）。
 * </p>
 */
@FunctionalInterface
public interface TokenEstimator {

    /**
     * 估算单条消息的 token 数量。
     *
     * @param message 对话消息
     * @return 估算的 token 数
     */
    int estimateTokens(ChatMessage message);
}
