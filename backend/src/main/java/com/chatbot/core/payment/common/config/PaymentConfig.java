package com.chatbot.core.payment.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Main configuration for the payment module
 * Enables scheduling; JPA auditing is centralized in JpaAuditingConfig
 */
@Configuration
@EnableScheduling
public class PaymentConfig {
    // Additional configuration can be added here
}
