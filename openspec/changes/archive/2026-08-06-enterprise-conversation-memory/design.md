## Context

当前项目基于 Spring Boot 4.1.0 + Java 17，已具备以下基础设施：
- `ConversationManager`: 简单内存消息列表（add/get/clear）
- `ChatMessage`: record 类型 (role, content)，支持 system/user/assistant 三种角色
- `LlmClient`: LLM 调用抽象接口（同步 chat + 流式 chatStream）
- 依赖：SQLite JDBC (`sqlite-jdbc`)、Jackson JSON、OkHttp、Jieba 中文分词

当前 `ConversationManager` 仅维护单会话的内存 List，无持久化、无上下文控制、无记忆机制。

## Goals / Non-Goals

**Goals:**
- 在 `conversation/` 包下构建完整的企业级会话管理与记忆体系
- 实现会话生命周期管理、上下文窗口控制、分层记忆、持久化、检索五大能力
- 向上层业务提供统一的门面接口，隐藏内部复杂性
- 输出完整设计文档到 `docs/conversation-memory-design.md`

**Non-Goals:**
- 不修改 `conversation/` 包以外的模块（config、llm 等）
- 不引入外部向量数据库（Milvus/Pinecone 等），语义检索使用轻量级本地方案
- 不实现多用户/多租户隔离（当前为单用户 CLI 场景）
- 不实现记忆的导出/导入功能

## Decisions

### 1. 架构模式：门面 + 策略 + 仓储

**选择**: 使用 **Facade（ConversationManager 重构） + Strategy（TokenEstimationStrategy, MemoryDegradationStrategy） + Repository（SessionRepository, MemoryRepository）** 模式。

**理由**:
- Facade 保持 `ConversationManager` 作为唯一对外入口，内部委托给各子系统
- Strategy 允许 Token 估算策略（英文/中文/混合）和记忆降级策略（摘要触发条件）可插拔替换
- Repository 抽象数据访问，当前用 SQLite，未来可切换为其他存储

**替代方案**: 单一 Service 类 + 直接 JDBC —— 拒绝，因为耦合度高、难以测试和扩展

### 2. 包结构

```
com.yx.paicli.conversation
├── ConversationManager.java          # 门面（重构现有类）
├── session/
│   ├── ConversationSession.java      # 会话实体
│   ├── SessionManager.java           # 会话生命周期
│   └── SessionRepository.java        # 会话持久化
├── context/
│   ├── ContextWindow.java            # 上下文窗口
│   ├── TokenEstimator.java           # Token 估算接口
│   └── SimpleTokenEstimator.java     # 基于字符数的估算实现
├── memory/
│   ├── MemoryEntry.java              # 记忆条目实体
│   ├── MemoryStore.java              # 记忆存储接口
│   ├── SqliteMemoryStore.java        # SQLite 实现
│   ├── MemoryRetriever.java          # 记忆检索
│   ├── SummaryGenerator.java         # 摘要生成器
│   └── MemoryDegradationStrategy.java # 降级策略
└── persistence/
    ├── DatabaseInitializer.java      # Schema 初始化
    └── ConversationRepository.java   # 通用持久化操作
```

### 3. 数据模型设计

**sessions 表**:
```sql
CREATE TABLE IF NOT EXISTS sessions (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'active',  -- 'active' | 'closed'
    tags TEXT DEFAULT '[]',                 -- JSON array
    created_at INTEGER NOT NULL,
    last_modified_at INTEGER NOT NULL,
    message_count INTEGER DEFAULT 0
);
```

**messages 表**:
```sql
CREATE TABLE IF NOT EXISTS messages (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    session_id TEXT NOT NULL,
    role TEXT NOT NULL,        -- 'system' | 'user' | 'assistant'
    content TEXT NOT NULL,
    seq INTEGER NOT NULL,      -- message sequence within session
    created_at INTEGER NOT NULL,
    FOREIGN KEY (session_id) REFERENCES sessions(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_messages_session_seq ON messages(session_id, seq);
```

**memories 表**:
```sql
CREATE TABLE IF NOT EXISTS memories (
    id TEXT PRIMARY KEY,
    type TEXT NOT NULL DEFAULT 'general',   -- 'user_preference' | 'fact' | 'summary' | 'general'
    content TEXT NOT NULL,
    source_session_id TEXT,
    created_at INTEGER NOT NULL,
    expires_at INTEGER,                     -- NULL = never expires
    relevance_score REAL DEFAULT 0.0,
    FOREIGN KEY (source_session_id) REFERENCES sessions(id) ON DELETE SET NULL
);
```

### 4. Token 估算策略

**选择**: 基于字符范围的混合估算，不引入外部 tokenizer 库。

**算法**:
- 中文字符/标点 (U+4E00–U+9FFF, U+3000–U+303F 等): ~1.5 chars/token
- 英文/数字: ~4 chars/token
- 每个消息加 4 token 的角色/格式开销
- 总计再乘以 1.1 的安全系数

**理由**: 项目依赖中已有 Jieba 分词器，但 token 估算不需要精确 tokenization，快速估算即可。引入 tiktoken 等库会增加复杂度和依赖体积。

**替代方案**: 精确 tokenizer (tiktoken-java) —— 拒绝，增加依赖且对中文支持不完善；纯字符数估算 —— 拒绝，对中英文混合场景误差太大

### 5. 记忆降级流程

```
┌─────────────────┐
│  新消息添加到    │
│  上下文窗口      │
└────────┬────────┘
         │ 检查token是否超限
         ▼
    是否超限? ──否──▶ 保持原样
         │
        是
         ▼
┌─────────────────┐
│  标记最旧的消息  │
│  对为"待降级"    │
└────────┬────────┘
         │ 被标记消息数 ≥ 阈值(10)?
         ▼
    是否达到阈值? ──否──▶ 仅删除，不摘要
         │
        是
         ▼
┌─────────────────┐
│  调用LLM生成摘要 │
│  存储为中期记忆  │
└────────┬────────┘
         ▼
┌─────────────────┐
│  从上下文窗口    │
│  移除已降级消息  │
└─────────────────┘
```

### 6. 记忆检索实现

**关键词检索**: 使用 SQLite LIKE/FTS + Jieba 分词。对中文内容先用 Jieba 分词建立索引，检索时对查询分词后执行 OR 匹配。

**语义检索**: 使用轻量级方案——基于 Jieba 分词 + TF-IDF 向量 + 余弦相似度。不使用外部向量数据库，所有计算在内存中完成：
1. 对存储的记忆分词，构建 TF-IDF 向量
2. 对查询分词，计算查询向量
3. 计算余弦相似度并排序
4. 记忆数量 < 10000 时性能可接受

**混合排序公式**: `score = 0.4 × keyword_match_score + 0.6 × semantic_similarity`

### 7. 摘要生成

借用项目已有的 `LlmClient` 进行摘要生成，使用专门的摘要 prompt：
- 系统提示词指定摘要格式（要点列表，不超过 200 字）
- 将被降级的消息拼接后发送给 LLM
- 增量摘要时，将旧摘要 + 新消息一起发送

## Risks / Trade-offs

- **[性能] 大量记忆时语义检索变慢**: TF-IDF 在记忆数 > 10000 时性能下降 → 当前为单用户 CLI 场景，预估记忆 < 5000 条，可接受；后续可迁移到嵌入式向量数据库（如 LanceDB）
- **[精度] Token 估算有误差**: 字符比例估算误差约 ±20% → 通过 1.1 安全系数和可配置的 maxTokens 预留缓冲解决
- **[成本] 摘要生成消耗 LLM token**: 每次摘要需调用 LLM → 设置降级阈值（默认累积 10 条消息才触发），减少调用频率；摘要 prompt 设计为精简模式
- **[一致性] 应用崩溃时内存数据丢失**: 当前设计先写 SQLite 再更新内存 → 使用 WAL 模式提升写入性能同时保证持久性

## Open Questions

- 长期记忆的自动提取策略（是否从对话中自动识别"偏好/事实"并存储？当前设计为手动标记，后续可引入 LLM 自动提取）
- 是否需要会话的导入/导出功能（JSON 格式）
