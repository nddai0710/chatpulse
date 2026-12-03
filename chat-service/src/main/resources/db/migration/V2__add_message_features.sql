-- =============================================================================
-- Flyway Migration V2: Add Edit & Pin Message Features
-- Supports Phase 2 enhancements: Message Editing & Message Pinning
-- =============================================================================

ALTER TABLE tbl_message
    ADD COLUMN IF NOT EXISTS is_edited BOOLEAN DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS is_pinned BOOLEAN DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS pinned_at TIMESTAMP(6),
    ADD COLUMN IF NOT EXISTS pinned_by BIGINT REFERENCES tbl_user(id) ON DELETE SET NULL;

-- Index to optimize querying pinned messages per conversation
CREATE INDEX IF NOT EXISTS idx_message_pinned 
    ON tbl_message(conversation_id, pinned_at DESC) 
    WHERE is_pinned = TRUE;

