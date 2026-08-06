## Purpose

Provides durable storage for conversation sessions, messages, and memory entries using SQLite, enabling session recovery after application restart.

## ADDED Requirements

### Requirement: Session Persistence

The system SHALL persist all session metadata to SQLite, allowing sessions to survive application restarts.

#### Scenario: Session restored after restart
- **WHEN** the application restarts after a session was created and populated with messages
- **THEN** the session appears in the session list with correct metadata, message count, and can be resumed

#### Scenario: Closed session persisted
- **WHEN** a session is closed with `keepHistory=true`
- **THEN** the session's metadata and all its message history remain stored in SQLite

### Requirement: Message Persistence

The system SHALL persist all conversation messages to SQLite associated with their session.

#### Scenario: Message round-trip
- **WHEN** a user message and assistant response are added to a session
- **THEN** both messages are stored in the database with correct role, content, sequence number, and timestamp

#### Scenario: Lazy loading of messages
- **WHEN** a session with 1000 messages is loaded
- **THEN** the system loads only the most recent messages needed to fill the context window, not all 1000

### Requirement: Memory Entry Persistence

The system SHALL persist long-term memory entries to SQLite with support for typed entries and TTL.

#### Scenario: Memory entry stored with type
- **WHEN** a memory entry of type "user_preference" is created with content and TTL
- **THEN** the entry is stored with all fields (id, type, content, sourceSessionId, createdAt, expiresAt) and queryable by type

#### Scenario: Expired memory cleanup
- **WHEN** the application queries memory entries
- **THEN** entries with expiresAt in the past are automatically excluded from results

### Requirement: Database Schema Migration

The system SHALL initialize the SQLite database schema on first use and support forward-compatible schema additions.

#### Scenario: First-run schema creation
- **WHEN** the application starts and the database file does not exist
- **THEN** the system creates the database and all required tables (sessions, messages, memories) automatically

#### Scenario: Schema already exists
- **WHEN** the application starts and the database schema already exists
- **THEN** the system verifies schema compatibility and proceeds without modification
