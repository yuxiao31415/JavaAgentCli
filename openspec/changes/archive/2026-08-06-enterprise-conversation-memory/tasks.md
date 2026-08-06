## 1. 持久化层基础设施

- [x] 1.1 创建 `persistence/DatabaseInitializer.java`，实现 SQLite 数据库初始化与三张表（sessions/messages/memories）的自动建表
- [x] 1.2 创建 `persistence/ConversationRepository.java`，封装通用 SQLite CRUD 操作（连接管理、事务支持）

## 2. 会话生命周期管理

- [x] 2.1 创建 `session/ConversationSession.java` 实体类，包含 id、title、status、tags、createdAt、lastModifiedAt、messageCount 字段
- [x] 2.2 创建 `session/SessionRepository.java`，实现会话的 CRUD 持久化操作（增删改查、按状态过滤、按最近活动排序）
- [x] 2.3 创建 `session/SessionManager.java`，实现会话创建、切换、关闭、列表、元数据更新等生命周期管理

## 3. 消息持久化

- [x] 3.1 扩展 `persistence/ConversationRepository.java`，实现消息的批量写入、按会话+序号范围查询（支持懒加载）
- [x] 3.2 在 `SessionManager` 中集成消息持久化，添加消息时自动写入数据库并更新会话 messageCount

## 4. 上下文窗口管理

- [x] 4.1 创建 `context/TokenEstimator.java` 接口，定义 `estimateTokens(ChatMessage)` 方法
- [x] 4.2 创建 `context/SimpleTokenEstimator.java`，实现基于字符范围的混合 token 估算（中文 1.5 chars/token，英文 4 chars/token，加角色开销和安全系数）
- [x] 4.3 创建 `context/ContextWindow.java`，实现滑动窗口裁剪逻辑：总 token 超限时从最早消息开始移除，保留 system 消息，支持可选的摘要占位插入

## 5. 分层记忆机制

- [x] 5.1 创建 `memory/MemoryEntry.java` 实体类，包含 id、type、content、sourceSessionId、createdAt、expiresAt、relevanceScore 字段
- [x] 5.2 创建 `memory/MemoryStore.java` 接口，定义记忆条目和摘要的存储、查询、过期清理方法
- [x] 5.3 创建 `memory/SqliteMemoryStore.java`，实现基于 SQLite 的记忆持久化存储
- [x] 5.4 创建 `memory/SummaryGenerator.java`，复用 `LlmClient` 生成对话摘要（精简 prompt，200 字要点列表）
- [x] 5.5 创建 `memory/MemoryDegradationStrategy.java`，实现降级触发策略（消息数阈值检查、调用摘要生成、存储中期记忆）

## 6. 记忆检索

- [x] 6.1 创建 `memory/MemoryRetriever.java`，实现关键词检索（Jieba 分词 + SQLite LIKE 匹配）、语义检索（TF-IDF 向量 + 余弦相似度）、混合排序（0.4 × keyword + 0.6 × semantic）
- [x] 6.2 支持按范围过滤（current-session / all-sessions / long-term-only）

## 7. ConversationManager 门面重构

- [x] 7.1 重构 `ConversationManager.java`，作为门面聚合 SessionManager、ContextWindow、MemoryStore、MemoryRetriever
- [x] 7.2 保持原有 `addMessage/getHistory/clear/getTurnCount` 接口兼容，内部委托给子系统
- [x] 7.3 新增门面方法：`createSession`、`switchSession`、`closeSession`、`listSessions`、`searchMemories`、`getContextWindow`

## 8. 文档输出

- [x] 8.1 编写 `docs/conversation-memory-design.md`，包含架构概览、模块职责、数据模型、流程图、使用示例和扩展指南
