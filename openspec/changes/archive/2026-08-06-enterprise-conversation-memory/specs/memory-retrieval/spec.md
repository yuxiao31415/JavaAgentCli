## Purpose

Enables searching and retrieving conversation memories through keyword-based full-text matching and simple semantic similarity search across all memory tiers.

## ADDED Requirements

### Requirement: Keyword Search

The system SHALL support full-text keyword search across stored memories and messages, with Chinese text segmentation support.

#### Scenario: Single keyword search
- **WHEN** user searches for "authentication" across memory entries
- **THEN** the system returns all memory entries and messages whose content contains the keyword, ranked by relevance (match frequency and recency)

#### Scenario: Chinese segmented search
- **WHEN** user searches for "用户认证流程" across conversation history
- **THEN** the system uses Chinese word segmentation (Jieba) to split the query into tokens and matches against the segmented index

#### Scenario: Multi-keyword search
- **WHEN** user searches with multiple keywords like "deployment error timeout"
- **THEN** the system returns entries matching any keyword, sorted by the number of keyword matches

### Requirement: Semantic Similarity Search

The system SHALL support approximate semantic similarity search using a lightweight embedding approach.

#### Scenario: Similarity search by description
- **WHEN** user searches for "how to handle login failures" and a memory entry contains "authentication error handling strategy"
- **THEN** the system returns that entry with a relevance score, even though exact keywords don't match

#### Scenario: Similarity threshold filtering
- **WHEN** a similarity search yields results with varying relevance scores
- **THEN** the system filters out results below a configurable relevance threshold (default: 0.5)

### Requirement: Hybrid Search

The system SHALL combine keyword and semantic search results into a unified ranked result set.

#### Scenario: Merged keyword and semantic results
- **WHEN** a search query is executed
- **THEN** the system performs both keyword and semantic search, merges results with deduplication, and ranks them using a weighted scoring formula (keyword match weight + semantic similarity weight)

#### Scenario: Search scope limitation
- **WHEN** user specifies search scope as "current-session" or "all-sessions" or "long-term-only"
- **THEN** the system limits the search to only the specified scope

### Requirement: Search Result Format

Each search result SHALL include the matched content, source context (session id, message role), match type (keyword/semantic/hybrid), relevance score, and timestamp.

#### Scenario: Search result metadata
- **WHEN** a search returns a matching memory entry
- **THEN** the result includes: content excerpt with highlighted matches, source session ID, creation timestamp, memory tier (short/medium/long), and relevance score (0.0–1.0)
