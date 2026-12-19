package com.chatbot.config;

import com.chatbot.shared.utils.DateUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.util.Optional;

/**
 * JPA Auditing trung tâm cho tất cả persistence unit.
 * Timestamp audit dùng UTC qua DateUtils.nowUtcLocalDateTime().
 */
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "utcDateTimeProvider")
public class JpaAuditingConfig {

    @Bean
    public DateTimeProvider utcDateTimeProvider() {
        return () -> Optional.of(DateUtils.nowUtcLocalDateTime());
    }
}
