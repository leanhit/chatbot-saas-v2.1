package com.chatbot.spokes.facebook.token.security;

import com.chatbot.shared.utils.DateUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@Slf4j
public class FacebookCredentialEncryptionMigration implements ApplicationRunner {

    private static final int BATCH_SIZE = 100;

    private final JdbcTemplate jdbcTemplate;
    private final FacebookCredentialEncryptionService encryptionService;
    private final TransactionTemplate transactionTemplate;
    private final boolean enabled;

    public FacebookCredentialEncryptionMigration(
            @Qualifier("facebookJdbcTemplate") JdbcTemplate jdbcTemplate,
            FacebookCredentialEncryptionService encryptionService,
            @Qualifier("facebookTransactionManager") PlatformTransactionManager transactionManager,
            @Value("${facebook.credential.encryption.migrate-legacy-on-startup:true}")
            boolean enabled) {
        this.jdbcTemplate = jdbcTemplate;
        this.encryptionService = encryptionService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            log.warn("Facebook legacy credential encryption migration is disabled");
            return;
        }

        encryptionService.validateCurrentKey();
        int migrated = 0;
        while (true) {
            Integer batchSize = transactionTemplate.execute(status -> migrateBatch());
            if (batchSize == null || batchSize == 0) {
                break;
            }
            migrated += batchSize;
        }
        if (migrated > 0) {
            log.info("Encrypted or rotated credentials for {} Facebook connections", migrated);
        }
    }

    private int migrateBatch() {
        String version = encryptionService.currentKeyVersion();
        List<LegacyCredentials> legacyConnections = jdbcTemplate.query("""
                        SELECT id, page_access_token, user_access_token
                        FROM facebook_connection
                        WHERE (
                            (NULLIF(BTRIM(page_access_token), '') IS NOT NULL
                             AND page_access_token NOT LIKE 'fbenc:%')
                            OR (NULLIF(BTRIM(user_access_token), '') IS NOT NULL
                                AND user_access_token NOT LIKE 'fbenc:%')
                            OR (token_key_version IS DISTINCT FROM ?
                                AND (NULLIF(BTRIM(page_access_token), '') IS NOT NULL
                                     OR NULLIF(BTRIM(user_access_token), '') IS NOT NULL))
                        )
                        ORDER BY id
                        LIMIT ?
                        """,
                (resultSet, rowNumber) -> mapLegacyCredentials(resultSet), version, BATCH_SIZE);
        if (legacyConnections.isEmpty()) {
            return 0;
        }

        List<Object[]> updates = new ArrayList<>(legacyConnections.size());
        for (LegacyCredentials credentials : legacyConnections) {
            updates.add(new Object[] {
                    encryptionService.rotate(credentials.pageAccessToken()),
                    encryptionService.rotate(credentials.userAccessToken()),
                    version,
                    DateUtils.nowUtcLocalDateTime(),
                    credentials.id()
            });
        }
        jdbcTemplate.batchUpdate("""
                        UPDATE facebook_connection
                        SET page_access_token = ?,
                            user_access_token = ?,
                            token_key_version = ?,
                            token_encryption_rotated_at = ?
                        WHERE id = ?
                        """,
                updates);
        return updates.size();
    }

    private LegacyCredentials mapLegacyCredentials(ResultSet resultSet) throws SQLException {
        return new LegacyCredentials(
                resultSet.getObject("id", UUID.class),
                resultSet.getString("page_access_token"),
                resultSet.getString("user_access_token"));
    }

    private record LegacyCredentials(
            UUID id, String pageAccessToken, String userAccessToken) {
    }
}
