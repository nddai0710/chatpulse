-- =============================================================================
-- Flyway Migration V3: Seed Initial Roles, Users, and Default Conversations
-- =============================================================================

-- 1. Default Roles
INSERT INTO tbl_role (id, name, description, created_at, updated_at)
VALUES 
    (1, 'Admin', 'Administrator role with full management permissions', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (2, 'User', 'Standard user role for regular chat participation', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (3, 'Manager', 'Channel and group manager role', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('tbl_role', 'id'), coalesce(max(id), 1), max(id) IS NOT NULL) FROM tbl_role;

-- 2. Default Users
-- Passwords:
-- admin: admin123 -> $2a$10$F2XvdAIXISKhtrGEuD8MneSdchhKGudiOA2h56aalU5J4QtP8UJta
-- john_doe / jane_doe: user123 -> $2a$10$altALuBwY9SV9DyYuKnHaOVcoCdpLBOtmhdkNpd4l3.iFCLQGJ.mC
INSERT INTO tbl_user (id, username, password, first_name, last_name, email, phone, gender, type, status, created_at, updated_at)
VALUES
    (1, 'admin', '$2a$10$F2XvdAIXISKhtrGEuD8MneSdchhKGudiOA2h56aalU5J4QtP8UJta', 'System', 'Admin', 'admin@daijava.vn', '0900000001', 'MALE', 'Admin', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (2, 'john_doe', '$2a$10$altALuBwY9SV9DyYuKnHaOVcoCdpLBOtmhdkNpd4l3.iFCLQGJ.mC', 'John', 'Doe', 'john@daijava.vn', '0900000002', 'MALE', 'User', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (3, 'jane_doe', '$2a$10$altALuBwY9SV9DyYuKnHaOVcoCdpLBOtmhdkNpd4l3.iFCLQGJ.mC', 'Jane', 'Doe', 'jane@daijava.vn', '0900000003', 'FEMALE', 'User', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('tbl_user', 'id'), coalesce(max(id), 1), max(id) IS NOT NULL) FROM tbl_user;

-- 3. User Role Assignments
INSERT INTO tbl_user_has_role (id, user_id, role_id, created_at, updated_at)
VALUES
    (1, 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (2, 2, 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (3, 3, 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('tbl_user_has_role', 'id'), coalesce(max(id), 1), max(id) IS NOT NULL) FROM tbl_user_has_role;

-- 4. Default Conversations
INSERT INTO tbl_conversation (id, name, description, type, status, created_by, created_at, updated_at)
VALUES
    (1, 'General Discussion', 'Official company discussion room for team collaboration', 'GROUP', 'ACTIVE', 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (2, 'John & Jane Direct', 'Direct private discussion', 'PRIVATE', 'ACTIVE', 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('tbl_conversation', 'id'), coalesce(max(id), 1), max(id) IS NOT NULL) FROM tbl_conversation;

-- 5. Conversation Membership
INSERT INTO tbl_conversation_has_member (id, conversation_id, user_id, role, joined_at, created_at, updated_at)
VALUES
    (1, 1, 1, 'OWNER', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (2, 1, 2, 'ADMIN', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (3, 1, 3, 'MEMBER', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (4, 2, 2, 'OWNER', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    (5, 2, 3, 'MEMBER', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('tbl_conversation_has_member', 'id'), coalesce(max(id), 1), max(id) IS NOT NULL) FROM tbl_conversation_has_member;

-- 6. Welcome Pinned Message
INSERT INTO tbl_message (id, conversation_id, sender_id, content, message_type, status, is_edited, is_pinned, pinned_at, pinned_by, created_at, updated_at)
VALUES
    (1, 1, 1, 'Welcome to ChatPulse! Spring Boot 3 + PostgreSQL + WebSocket STOMP real-time chat service.', 'TEXT', 'SENT', FALSE, TRUE, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('tbl_message', 'id'), coalesce(max(id), 1), max(id) IS NOT NULL) FROM tbl_message;

