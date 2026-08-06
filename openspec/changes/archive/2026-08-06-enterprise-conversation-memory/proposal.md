## Why

当前 `ConversationManager` 仅提供基于内存的简单消息列表管理（add/get/clear），缺乏会话生命周期管理、上下文窗口控制、长期记忆持久化等企业级能力。随着对话轮数增长，LLM 上下文窗口会被撑爆，历史对话也无法跨会话复用。需要构建一套完整的会话管理与记忆机制，为上层业务提供可扩展的对话基础设施。

## What Changes

- 引入 **会话（ConversationSession）** 概念，支持创建、切换、关闭、列表管理多个独立会话
- 实现 **上下文窗口管理**：基于 token 估算的滑动窗口策略，自动裁剪超出限制的历史消息
- 实现 **分层记忆机制**：短期记忆（当前会话上下文窗口）、中期记忆（会话摘要）、长期记忆（跨会话持久化知识）
- 基于 SQLite 实现 **会话与记忆持久化**，会话重启后可恢复历史对话
- 提供 **记忆检索** 能力，支持关键词/语义相似度检索历史记忆片段
- 在 `docs/` 下输出完整的架构设计文档

## Capabilities

### New Capabilities
- `conversation-session-management`: 会话生命周期管理（创建、切换、关闭、列表），多会话隔离，元数据管理
- `context-window-management`: Token 估算与滑动窗口裁剪，自动保持上下文在模型限制内
- `memory-hierarchy`: 分层记忆体系——短期（上下文窗口）、中期（会话摘要）、长期（持久化知识片段），支持自动降级与召回
- `memory-persistence`: 基于 SQLite 的会话与记忆持久化存储，重启可恢复
- `memory-retrieval`: 记忆检索接口，支持全文关键词匹配与简单语义相似度检索

### Modified Capabilities
<!-- 无现有 spec 需要修改 -->

## Impact

- **新增文件**: `conversation/` 包下新增多个类（`ConversationSession`, `SessionManager`, `MemoryStore`, `ContextWindow`, `TokenEstimator`, `MemoryRetriever` 等）
- **修改文件**: 重构 `ConversationManager.java`，使其成为新架构的门面
- **依赖**: 复用项目已有的 SQLite JDBC 驱动（`sqlite-jdbc`）、Jackson 序列化、Jieba 中文分词
- **文档**: `docs/conversation-memory-design.md` 输出完整设计文档
