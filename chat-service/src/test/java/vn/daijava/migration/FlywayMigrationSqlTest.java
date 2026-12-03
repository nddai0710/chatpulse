package vn.daijava.migration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Flyway Migration SQL Validation Tests")
class FlywayMigrationSqlTest {

    private String readMigration(String filename) throws IOException {
        ClassPathResource resource = new ClassPathResource("db/migration/" + filename);
        assertTrue(resource.exists(), "Migration file should exist on classpath: " + filename);
        byte[] bytes = resource.getInputStream().readAllBytes();
        String sql = new String(bytes, StandardCharsets.UTF_8);
        assertFalse(sql.isBlank(), "Migration file must not be blank: " + filename);
        return sql;
    }

    @Test
    @DisplayName("Should define unquoted PostgreSQL ENUM types and all 8 core tables in V1")
    void testV1SchemaAndEnums() throws IOException {
        String v1 = readMigration("V1__init_schema.sql");

        assertFalse(v1.contains("CREATE TYPE \""),
                "PostgreSQL ENUM types must be unquoted lowercase to match Hibernate 6 NAMED_ENUM validation");

        List<String> expectedTables = List.of(
                "tbl_role",
                "tbl_user",
                "tbl_user_has_role",
                "tbl_conversation",
                "tbl_conversation_has_member",
                "tbl_message",
                "tbl_message_reaction",
                "tbl_message_status"
        );
        for (String table : expectedTables) {
            assertTrue(v1.contains("CREATE TABLE IF NOT EXISTS " + table),
                    "V1 schema missing table: " + table);
        }
    }

    @Test
    @DisplayName("Should include edit and pin columns in V2 migration")
    void testV2EditAndPinColumns() throws IOException {
        String v2 = readMigration("V2__add_message_features.sql");

        assertTrue(v2.contains("is_edited"));
        assertTrue(v2.contains("is_pinned"));
        assertTrue(v2.contains("pinned_at"));
        assertTrue(v2.contains("pinned_by"));
    }

    @Test
    @DisplayName("Should include initial roles, users and welcome conversation in V3 seed")
    void testV3SeedMigration() throws IOException {
        String v3 = readMigration("V3__seed_initial_data.sql");

        assertTrue(v3.contains("INSERT INTO tbl_role"));
        assertTrue(v3.contains("INSERT INTO tbl_user"));
        assertTrue(v3.contains("INSERT INTO tbl_conversation"));
    }

    @Test
    @DisplayName("Should include email verification columns and active backfill in V4 migration")
    void testV4EmailVerificationMigration() throws IOException {
        String v4 = readMigration("V4__add_email_verification.sql");

        assertTrue(v4.contains("email_verified"));
        assertTrue(v4.contains("verification_code"));
        assertTrue(v4.contains("verification_code_expires_at"));
        assertTrue(v4.contains("UPDATE tbl_user"));
    }
}
