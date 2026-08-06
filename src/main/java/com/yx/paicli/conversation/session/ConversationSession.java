package com.yx.paicli.conversation.session;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 会话实体，表示一个独立的对话会话。
 * <p>
 * 包含会话元数据（标题、标签、状态）和生命周期时间戳。
 * 会话状态有两种：active（活跃）和 closed（已关闭）。
 * </p>
 */
public class ConversationSession {

    /** 会话状态常量 */
    public static final String STATUS_ACTIVE = "active";
    public static final String STATUS_CLOSED = "closed";

    private final String id;
    private String title;
    private String status;
    private List<String> tags;
    private long createdAt;
    private long lastModifiedAt;
    private int messageCount;

    public ConversationSession(String id, String title) {
        this.id = id;
        this.title = title;
        this.status = STATUS_ACTIVE;
        this.tags = new ArrayList<>();
        this.createdAt = System.currentTimeMillis();
        this.lastModifiedAt = this.createdAt;
        this.messageCount = 0;
    }

    /**
     * 全参数构造器，通常用于从数据库还原会话。
     */
    public ConversationSession(String id, String title, String status, List<String> tags,
                               long createdAt, long lastModifiedAt, int messageCount) {
        this.id = id;
        this.title = title;
        this.status = status;
        this.tags = tags != null ? new ArrayList<>(tags) : new ArrayList<>();
        this.createdAt = createdAt;
        this.lastModifiedAt = lastModifiedAt;
        this.messageCount = messageCount;
    }

    // ========== 业务方法 ==========

    /** 标记会话为已关闭。 */
    public void close() {
        this.status = STATUS_CLOSED;
        this.lastModifiedAt = System.currentTimeMillis();
    }

    /** 增加消息计数并更新最后修改时间。 */
    public void incrementMessageCount() {
        this.messageCount++;
        this.lastModifiedAt = System.currentTimeMillis();
    }

    /** 判断会话是否为活跃状态。 */
    public boolean isActive() {
        return STATUS_ACTIVE.equals(status);
    }

    /** 添加标签。 */
    public void addTag(String tag) {
        if (!tags.contains(tag)) {
            tags.add(tag);
            this.lastModifiedAt = System.currentTimeMillis();
        }
    }

    /** 移除标签。 */
    public void removeTag(String tag) {
        tags.remove(tag);
        this.lastModifiedAt = System.currentTimeMillis();
    }

    // ========== Getters & Setters ==========

    public String getId() { return id; }

    public String getTitle() { return title; }

    public void setTitle(String title) {
        this.title = title;
        this.lastModifiedAt = System.currentTimeMillis();
    }

    public String getStatus() { return status; }

    public List<String> getTags() { return Collections.unmodifiableList(tags); }

    public long getCreatedAt() { return createdAt; }

    public long getLastModifiedAt() { return lastModifiedAt; }

    public int getMessageCount() { return messageCount; }

    @Override
    public String toString() {
        return "ConversationSession{id='" + id + "', title='" + title + "', status='" + status +
                "', messageCount=" + messageCount + "}";
    }
}
