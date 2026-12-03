-- =============================================================================
-- Flyway Migration V1: Baseline Schema for ChatPulse Service
-- Defines PostgreSQL Enum Types, Core Tables, Foreign Keys, and Indexes
-- =============================================================================

-- 1. PostgreSQL Custom Enum Types
DO $$ BEGIN
    CREATE TYPE gender AS ENUM ('MALE', 'FEMALE', 'OTHER');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE userstatus AS ENUM ('NONE', 'ACTIVE', 'INACTIVE');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE usertype AS ENUM ('SystemAdmin', 'Admin', 'Manager', 'User');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE conversationstatus AS ENUM ('ACTIVE', 'INACTIVE');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE conversationtype AS ENUM ('PRIVATE', 'GROUP');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE memberrole AS ENUM ('OWNER', 'ADMIN', 'MEMBER');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE messagetype AS ENUM ('TEXT', 'IMAGE', 'FILE');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE messagestatus AS ENUM ('SENT', 'DELETED');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE messagereadstatus AS ENUM ('DELIVERED', 'READ');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

-- 2. Core Security & User Tables
CREATE TABLE IF NOT EXISTS tbl_role (
    id SERIAL PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    name VARCHAR(255),
    description VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS tbl_user (
    id BIGSERIAL PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    first_name VARCHAR(255),
    last_name VARCHAR(255),
    gender gender,
    date_of_birth TIMESTAMP(6),
    email VARCHAR(255) UNIQUE,
    phone VARCHAR(15),
    username VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255),
    avatar_url VARCHAR(500),
    last_seen_at TIMESTAMP(6),
    type usertype,
    status userstatus
);

CREATE TABLE IF NOT EXISTS tbl_user_has_role (
    id SERIAL PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    role_id INTEGER REFERENCES tbl_role(id) ON DELETE CASCADE,
    user_id BIGINT REFERENCES tbl_user(id) ON DELETE CASCADE
);

-- 3. Conversation & Membership Tables
CREATE TABLE IF NOT EXISTS tbl_conversation (
    id BIGSERIAL PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    name VARCHAR(255),
    avatar_url VARCHAR(255),
    description TEXT,
    type conversationtype NOT NULL,
    status conversationstatus NOT NULL,
    created_by BIGINT
);

CREATE TABLE IF NOT EXISTS tbl_conversation_has_member (
    id SERIAL PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    conversation_id BIGINT NOT NULL REFERENCES tbl_conversation(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES tbl_user(id) ON DELETE CASCADE,
    role memberrole NOT NULL,
    joined_at TIMESTAMP(6)
);

-- 4. Messaging, Reaction & Read Status Tables
CREATE TABLE IF NOT EXISTS tbl_message (
    id BIGSERIAL PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    conversation_id BIGINT NOT NULL REFERENCES tbl_conversation(id) ON DELETE CASCADE,
    sender_id BIGINT NOT NULL REFERENCES tbl_user(id) ON DELETE CASCADE,
    reply_to_message_id BIGINT REFERENCES tbl_message(id) ON DELETE SET NULL,
    content TEXT,
    message_type messagetype NOT NULL,
    status messagestatus NOT NULL
);

CREATE TABLE IF NOT EXISTS tbl_message_reaction (
    id BIGSERIAL PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    message_id BIGINT NOT NULL REFERENCES tbl_message(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES tbl_user(id) ON DELETE CASCADE,
    emoji VARCHAR(32) NOT NULL,
    CONSTRAINT uq_message_user UNIQUE (message_id, user_id)
);

CREATE TABLE IF NOT EXISTS tbl_message_status (
    id SERIAL PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    message_id BIGINT NOT NULL REFERENCES tbl_message(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES tbl_user(id) ON DELETE CASCADE,
    status messagereadstatus NOT NULL,
    read_at TIMESTAMP(6)
);

-- 5. Performance Indexes
CREATE INDEX IF NOT EXISTS idx_user_username ON tbl_user(username);
CREATE INDEX IF NOT EXISTS idx_user_email ON tbl_user(email);
CREATE INDEX IF NOT EXISTS idx_conv_member_user ON tbl_conversation_has_member(user_id);
CREATE INDEX IF NOT EXISTS idx_conv_member_conv ON tbl_conversation_has_member(conversation_id);
CREATE INDEX IF NOT EXISTS idx_message_conv_created ON tbl_message(conversation_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_message_sender ON tbl_message(sender_id);
CREATE INDEX IF NOT EXISTS idx_message_status_user ON tbl_message_status(user_id, status);

