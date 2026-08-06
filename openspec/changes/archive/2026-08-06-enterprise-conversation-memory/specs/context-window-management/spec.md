## Purpose

Manages the LLM context window by estimating token usage and applying sliding-window truncation to keep conversation history within model token limits.

## ADDED Requirements

### Requirement: Token Estimation

The system SHALL estimate the token count of a ChatMessage based on its content length and role, using a configurable estimation strategy.

#### Scenario: Estimate tokens for English text
- **WHEN** a message contains 100 English words (~500 characters)
- **THEN** the estimated token count is approximately 130 tokens (roughly 4 chars/token for English)

#### Scenario: Estimate tokens for Chinese text
- **WHEN** a message contains 200 Chinese characters
- **THEN** the estimated token count is approximately 130 tokens (roughly 1.5 chars/token for Chinese)

#### Scenario: Mixed language estimation
- **WHEN** a message contains both English and Chinese text
- **THEN** the system detects character ranges and applies weighted estimation

### Requirement: Context Window Limit

The system SHALL enforce a configurable maximum token limit for the conversation context sent to the LLM.

#### Scenario: History within limit
- **WHEN** the total estimated tokens of all messages is below the configured maxTokens limit
- **THEN** all messages are included unchanged

#### Scenario: History exceeds limit
- **WHEN** the total estimated tokens exceeds the configured maxTokens limit
- **THEN** the system applies truncation to fit within the limit while preserving the system message

### Requirement: Sliding Window Truncation

The system SHALL truncate messages using a sliding window strategy that preserves the system message, recent messages, and may optionally insert a summary of truncated messages.

#### Scenario: Truncate oldest messages first
- **WHEN** a conversation with 50 messages exceeds the token limit
- **THEN** the system removes the oldest user/assistant message pairs first, keeping the most recent messages intact

#### Scenario: System message always preserved
- **WHEN** truncation is applied to a conversation containing a system message
- **THEN** the system message is never removed regardless of its token count

#### Scenario: Summary placeholder insertion
- **WHEN** truncation removes 10 or more messages from the beginning and a summary is available
- **THEN** the system inserts a synthetic system message containing the conversation summary at the truncation boundary

### Requirement: Truncation Notification

The system SHALL provide information about what was truncated from the context window.

#### Scenario: Query truncation status
- **WHEN** a query is sent after truncation occurred
- **THEN** the system can report how many messages were truncated and their estimated token count
