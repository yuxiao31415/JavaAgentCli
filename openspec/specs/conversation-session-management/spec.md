## Purpose

Provides multi-session conversation lifecycle management, allowing users to create, switch, close, and list independent conversation sessions with isolation and metadata tracking.

## ADDED Requirements

### Requirement: Session Creation

The system SHALL allow creating a new conversation session with a unique identifier and optional metadata (title, tags, creation timestamp).

#### Scenario: Create session with defaults
- **WHEN** user requests creation of a new session without specifying metadata
- **THEN** system creates a session with a unique UUID, auto-generated title based on timestamp, and records the creation time

#### Scenario: Create session with custom title
- **WHEN** user requests creation of a new session with a custom title "Q3 Planning Discussion"
- **THEN** system creates a session with the specified title and associates it with the session

### Requirement: Session Switching

The system SHALL allow switching the active conversation context between existing sessions, preserving each session's independent message history.

#### Scenario: Switch to another existing session
- **WHEN** user switches from session A to session B
- **THEN** session A's message history is preserved unchanged, and subsequent messages are appended to session B

#### Scenario: Switch to non-existent session
- **WHEN** user attempts to switch to a session ID that does not exist
- **THEN** system returns an error indicating the session was not found

### Requirement: Session Closure

The system SHALL support closing (deactivating) a session, optionally with persistence of its message history.

#### Scenario: Close session with persistence
- **WHEN** user closes a session with `keepHistory=true`
- **THEN** the session is marked as inactive but its message history remains queryable

#### Scenario: Close session without persistence
- **WHEN** user closes a session with `keepHistory=false`
- **THEN** the session and all its associated messages are permanently removed

### Requirement: Session Listing

The system SHALL provide the ability to list all sessions with their metadata, ordered by last activity time descending.

#### Scenario: List all sessions
- **WHEN** user requests the session list
- **THEN** system returns all sessions sorted by lastModified descending, each including id, title, message count, creation time, and active status

#### Scenario: Filter sessions by status
- **WHEN** user requests only active (or only closed) sessions
- **THEN** system returns the filtered subset matching the requested status

### Requirement: Session Metadata

Each session SHALL carry metadata including title, creation time, last modified time, message count, and a set of user-defined tags.

#### Scenario: Update session tags
- **WHEN** user adds tags ["important", "review-later"] to a session
- **THEN** the session metadata is updated and the tags are persisted

#### Scenario: Auto-update lastModified
- **WHEN** any message is added to a session
- **THEN** the session's lastModified timestamp is automatically updated
