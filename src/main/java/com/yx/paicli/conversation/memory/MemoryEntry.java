package com.yx.paicli.conversation.memory;

/**
 * 记忆条目实体，表示一条持久化的记忆/知识片段。
 * <p>
 * 记忆类型包括：
 * <ul>
 *   <li>{@code user_preference} — 用户偏好</li>
 *   <li>{@code fact} — 事实/知识</li>
 *   <li>{@code summary} — 对话摘要（中期记忆）</li>
 *   <li>{@code general} — 通用记忆</li>
 * </ul>
 * 支持 TTL 过期机制，expiresAt 为 null 表示永不过期。
 * </p>
 */
public class MemoryEntry {

    // 记忆类型常量
    public static final String TYPE_SUMMARY = "summary";
    public static final String TYPE_USER_PREFERENCE = "user_preference";
    public static final String TYPE_FACT = "fact";
    public static final String TYPE_GENERAL = "general";

    private final String id;
    private final String type;
    private final String content;
    private final String sourceSessionId;
    private final long createdAt;
    private final Long expiresAt;      // null = 永不过期
    private double relevanceScore;

    public MemoryEntry(String id, String type, String content, String sourceSessionId,
                       long createdAt, Long expiresAt, double relevanceScore) {
        this.id = id;
        this.type = type;
        this.content = content;
        this.sourceSessionId = sourceSessionId;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.relevanceScore = relevanceScore;
    }

    /**
     * 工厂方法：创建一条不会过期的记忆条目。
     */
    public static MemoryEntry permanent(String id, String type, String content, String sourceSessionId) {
        return new MemoryEntry(id, type, content, sourceSessionId,
                System.currentTimeMillis(), null, 0.0);
    }

    /**
     * 工厂方法：创建一条带 TTL 的记忆条目。
     */
    public static MemoryEntry withTtl(String id, String type, String content, String sourceSessionId,
                                      long ttlMillis) {
        return new MemoryEntry(id, type, content, sourceSessionId,
                System.currentTimeMillis(),
                System.currentTimeMillis() + ttlMillis,
                0.0);
    }

    /** 判断记忆是否已过期。 */
    public boolean isExpired() {
        return expiresAt != null && System.currentTimeMillis() > expiresAt;
    }

    // ========== Getters ==========

    public String getId() { return id; }
    public String getType() { return type; }
    public String getContent() { return content; }
    public String getSourceSessionId() { return sourceSessionId; }
    public long getCreatedAt() { return createdAt; }
    public Long getExpiresAt() { return expiresAt; }
    public double getRelevanceScore() { return relevanceScore; }

    public void setRelevanceScore(double relevanceScore) {
        this.relevanceScore = relevanceScore;
    }

    @Override
    public String toString() {
        return "MemoryEntry{id='" + id + "', type='" + type + "', content='" +
                (content.length() > 50 ? content.substring(0, 50) + "..." : content) + "'}";
    }
}
