package com.chatbot.core.payment.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "simplepayment.bank-api")
public class PaymentBankApiConfig {
    private String provider = "mock";
    private String apiUrl = "http://localhost:3000/mock-bank";
    private String apiKey;
    private String webhookSecret;
    private int timeout = 30000;
    private int retryAttempts = 3;
    private long retryDelay = 1000;
}
