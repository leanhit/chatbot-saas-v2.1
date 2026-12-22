package com.chatbot.core.payment.gateway.config;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for bank details and mock bank API settings
 */
@Data
@Configuration
@Validated
@ConfigurationProperties(prefix = "simplepayment.bank")
public class PaymentBankConfig {

    @NotBlank
    private String bankName = "Vietcombank";
    private String name;
    @NotBlank
    @Pattern(regexp = "[0-9]{6,20}")
    private String accountNumber = "1234567890";
    @NotBlank
    private String accountName = "CHATBOT SaaS";
    private String branch = "Ho Chi Minh City";
    @Pattern(regexp = "[0-9]{6}")
    private String bankBin;
    
    // Mock bank API settings
    private String mockApiUrl = "http://localhost:8081/mock-bank";
    private boolean useMockApi = true;
    private int retryAttempts = 3;
    private long retryDelayMs = 1000;
    private String webhookSecret;

    public String getBankName() {
        return name != null ? name : bankName;
    }

    public void setBankName(String bankName) {
        this.bankName = bankName;
        this.name = bankName;
    }
}
