package com.chatbot.spokes.facebook.token.security;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacebookCredentialEncryptionMigrationTest {

    @Test
    void startupFailsWhenCurrentKeyIsMissing() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:facebook-credential-missing-key");
        FacebookCredentialEncryptionService encryptionService =
                new FacebookCredentialEncryptionService(
                        new FacebookCredentialEncryptionProperties());
        FacebookCredentialEncryptionMigration migration =
                new FacebookCredentialEncryptionMigration(
                        new JdbcTemplate(dataSource), encryptionService,
                        new DataSourceTransactionManager(dataSource), true);

        assertThrows(IllegalStateException.class,
                () -> migration.run(new DefaultApplicationArguments(new String[0])));
    }

    @Test
    void startupMigrationEncryptsLegacyValuesAndRotatesOldCiphertextInBatches() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:facebook-credential-migration;DB_CLOSE_DELAY=-1");
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("""
                CREATE TABLE facebook_connection (
                    id UUID PRIMARY KEY,
                    page_access_token VARCHAR(2048),
                    user_access_token VARCHAR(2048),
                    token_key_version VARCHAR(32),
                    token_encryption_rotated_at TIMESTAMP
                )
                """);

        FacebookCredentialEncryptionProperties properties =
                new FacebookCredentialEncryptionProperties();
        Map<String, String> keys = new HashMap<>();
        keys.put("v1", Base64.getEncoder().encodeToString(new byte[32]));
        byte[] v2Key = new byte[32];
        v2Key[0] = 2;
        keys.put("v2", Base64.getEncoder().encodeToString(v2Key));
        properties.setKeys(keys);
        properties.setCurrentKeyVersion("v1");
        FacebookCredentialEncryptionService encryptionService =
                new FacebookCredentialEncryptionService(properties);

        String oldCiphertext = encryptionService.encrypt("old-user-token");
        properties.setCurrentKeyVersion("v2");
        UUID migratedId = null;
        for (int i = 0; i < 101; i++) {
            UUID id = UUID.randomUUID();
            if (i == 0) {
                migratedId = id;
            }
            jdbcTemplate.update("""
                        INSERT INTO facebook_connection
                            (id, page_access_token, user_access_token, token_key_version)
                        VALUES (?, ?, ?, ?)
                        """,
                    id,
                    "legacy-page-token-" + i,
                    i == 0 ? oldCiphertext : null,
                    "v1");
        }

        FacebookCredentialEncryptionMigration migration =
                new FacebookCredentialEncryptionMigration(
                        jdbcTemplate, encryptionService,
                        new DataSourceTransactionManager(dataSource), true);

        migration.run(new DefaultApplicationArguments(new String[0]));

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT * FROM facebook_connection WHERE id = ?", migratedId);
        String encryptedPageToken = (String) row.get("PAGE_ACCESS_TOKEN");
        String encryptedUserToken = (String) row.get("USER_ACCESS_TOKEN");
        assertTrue(encryptedPageToken.startsWith("fbenc:v2:"));
        assertTrue(encryptedUserToken.startsWith("fbenc:v2:"));
        assertEquals("legacy-page-token-0", encryptionService.decrypt(encryptedPageToken));
        assertEquals("old-user-token", encryptionService.decrypt(encryptedUserToken));
        assertEquals("v2", row.get("TOKEN_KEY_VERSION"));
        assertTrue(row.get("TOKEN_ENCRYPTION_ROTATED_AT") != null);
        assertEquals(101, jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM facebook_connection
                WHERE token_key_version = 'v2' AND page_access_token LIKE 'fbenc:v2:%'
                """, Integer.class));

        migration.run(new DefaultApplicationArguments(new String[0]));
        assertEquals(encryptedPageToken, jdbcTemplate.queryForObject(
                "SELECT page_access_token FROM facebook_connection WHERE id = ?",
                String.class, migratedId));
    }
}
