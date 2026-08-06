package com.yx.paicli.conversation.memory;

import java.util.List;

/**
 * 记忆存储接口，定义记忆条目的持久化和查询操作。
 * <p>
 * 实现类负责记忆的 CRUD、过期清理和按类型查询。
 * 当前实现为 {@link SqliteMemoryStore}，未来可替换为其他存储后端。
 * </p>
 */
public interface MemoryStore {

    /**
     * 保存一条记忆条目。
     *
     * @param entry 记忆条目
     */
    void save(MemoryEntry entry);

    /**
     * 按 ID 查找记忆条目。
     *
     * @param id 记忆 ID
     * @return 记忆条目，不存在时返回 null
     */
    MemoryEntry findById(String id);

    /**
     * 查询指定类型的所有记忆条目（自动过滤已过期）。
     *
     * @param type 记忆类型
     * @return 记忆条目列表
     */
    List<MemoryEntry> findByType(String type);

    /**
     * 查询指定会话关联的所有记忆条目。
     *
     * @param sessionId 会话 ID
     * @return 记忆条目列表
     */
    List<MemoryEntry> findBySessionId(String sessionId);

    /**
     * 查询所有未过期的记忆条目。
     *
     * @return 有效记忆条目列表
     */
    List<MemoryEntry> findAllValid();

    /**
     * 查询所有记忆条目（含已过期，用于管理）。
     *
     * @return 全部记忆条目列表
     */
    List<MemoryEntry> findAll();

    /**
     * 更新记忆条目的相关性分数。
     */
    void updateRelevanceScore(String id, double score);

    /**
     * 删除指定记忆条目。
     *
     * @param id 记忆 ID
     * @return 是否删除成功
     */
    boolean delete(String id);

    /**
     * 清理所有已过期的记忆条目。
     *
     * @return 清理的条目数
     */
    int cleanExpired();

    /**
     * 按关键词搜索记忆内容（简单 LIKE 匹配）。
     */
    List<MemoryEntry> searchByKeyword(String keyword, int limit);
}
