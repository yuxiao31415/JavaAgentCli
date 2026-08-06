## Purpose

Implements a three-tier memory architecture—short-term (active context window), medium-term (conversation summaries), and long-term (cross-session persistent knowledge)—with automatic degradation and recall between tiers.

## ADDED Requirements

### Requirement: Short-Term Memory

The system SHALL maintain the current conversation's context window as short-term memory, bounded by the token limit.

#### Scenario: Short-term memory retrieval
- **WHEN** the LLM is queried with the current conversation
- **THEN** all messages within the context window are provided as short-term memory

#### Scenario: Short-term memory overflow
- **WHEN** the conversation exceeds the context window limit
- **THEN** the oldest messages are degraded to medium-term memory (summarized) before removal

### Requirement: Medium-Term Memory (Summarization)

The system SHALL generate and store conversation summaries as medium-term memory, triggered when messages are evicted from the short-term context window or when the session is closed.

#### Scenario: Auto-summarize on eviction
- **WHEN** messages are evicted from the context window and a summarization trigger count (default: 10 messages) is reached
- **THEN** the system generates a concise summary of the evicted messages and stores it as medium-term memory

#### Scenario: Manual summarization request
- **WHEN** user explicitly requests summarization of the current session
- **THEN** the system generates a summary covering all messages in the session and stores it as medium-term memory

#### Scenario: Incremental summary update
- **WHEN** new messages are evicted from an already-summarized session
- **THEN** the system appends to the existing summary rather than regenerating from scratch

### Requirement: Long-Term Memory

The system SHALL support extracting and storing persistent knowledge fragments as long-term memory that survives across sessions.

#### Scenario: Extract knowledge from conversation
- **WHEN** user or system identifies a reusable piece of information (e.g., user preference, project context, factual knowledge)
- **THEN** the system stores it as a long-term memory entry with type, content, source session reference, and creation timestamp

#### Scenario: Long-term memory survives session closure
- **WHEN** a session is closed or deleted
- **THEN** long-term memory entries extracted from that session remain available unless explicitly deleted

#### Scenario: Memory entry expiration
- **WHEN** a long-term memory entry has a TTL (time-to-live) set
- **THEN** the entry is automatically removed after the TTL expires

### Requirement: Memory Recall Across Tiers

The system SHALL provide a unified memory recall interface that retrieves relevant information from all three memory tiers.

#### Scenario: Recall from all tiers
- **WHEN** a memory recall query is issued
- **THEN** the system searches short-term (current context), medium-term (session summaries), and long-term (persistent knowledge) memories, returning merged results ranked by relevance

#### Scenario: Tier priority in recall
- **WHEN** the same information exists in both short-term and long-term memory
- **THEN** the short-term version takes priority as it is more contextually relevant
