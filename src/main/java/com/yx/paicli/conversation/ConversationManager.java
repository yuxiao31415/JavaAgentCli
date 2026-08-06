package com.yx.paicli.conversation;

import com.yx.paicli.llm.model.ChatMessage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 对话管理器，维护内存中的对话历史。
 * <p>
 * 负责管理多轮对话消息列表，支持添加消息、获取完整历史和清空操作。
 * 当前实现为内存存储，后续可扩展持久化策略。
 * </p>
 */
public class ConversationManager {

    private final List<ChatMessage> history = new ArrayList<>();

    /**
     * 添加一条消息到对话历史。
     *
     * @param message 对话消息
     */
    public void addMessage(ChatMessage message) {
        history.add(message);
    }

    /**
     * 获取完整的对话历史（不可变视图）。
     *
     * @return 对话消息列表
     */
    public List<ChatMessage> getHistory() {
        return Collections.unmodifiableList(history);
    }

    /**
     * 清空对话历史。
     */
    public void clear() {
        history.clear();
    }

    /**
     * 当前对话轮数（以用户消息计数）。
     *
     * @return 用户消息数量
     */
    public int getTurnCount() {
        return (int) history.stream()
                .filter(m -> ChatMessage.ROLE_USER.equals(m.role()))
                .count();
    }
}
