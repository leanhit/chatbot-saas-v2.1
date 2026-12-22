package com.chatbot.core.payment.gateway.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Optional;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class BankApiService {

    private final RedisTemplate<String, Object> redisTemplate;
    // private final RedisPaymentService redisPaymentService;
    // private final SimplePaymentRepository paymentRepository;

    // Mock bank transaction storage for development
    private final Map<String, BankTransaction> mockTransactions = new ConcurrentHashMap<>();

    /**
     * Find bank transaction by reference code
     * This is a mock implementation for development
     */
    public String findTransactionByReference(String referenceCode) {
        return findCompletedTransactionByReference(referenceCode)
            .map(BankTransactionDetails::transactionId)
            .orElse(null);
    }

    public Optional<BankTransactionDetails> findCompletedTransactionByReference(String referenceCode) {
        BankTransaction transaction = mockTransactions.get(referenceCode);
        if (transaction != null && transaction.isCompleted()) {
            return Optional.of(transaction.toDetails());
        }

        Object data = redisTemplate.opsForValue().get("bank:transaction:" + referenceCode);
        return toDetails(data)
            .filter(BankTransactionDetails::isCompleted);
    }

    /**
     * Simulate a bank transaction
     * This is for testing purposes
     */
    public String simulateTransaction(String referenceCode, BigDecimal amount, String description) {
        if (referenceCode == null || referenceCode.isBlank() || amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("A payment reference and positive amount are required");
        }
        log.info("🧪 Simulating bank transaction: {}, amount: {}", referenceCode, amount);

        String transactionId = "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        
        BankTransaction transaction = BankTransaction.builder()
                .transactionId(transactionId)
                .referenceCode(referenceCode)
                .amount(amount)
                .description(description)
                .status("COMPLETED")
                .completedAt(DateUtils.nowUtcLocalDateTime())
                .build();

        mockTransactions.put(referenceCode, transaction);

        // Store in Redis for real-time checking
        String redisKey = "bank:transaction:" + referenceCode;
        Map<String, Object> transactionData = Map.of(
            "transactionId", transactionId,
            "referenceCode", referenceCode,
            "amount", amount,
            "description", description == null ? "" : description,
            "status", "COMPLETED",
            "completedAt", transaction.getCompletedAt().toString()
        );
        redisTemplate.opsForValue().set(redisKey, transactionData, java.time.Duration.ofHours(24));
        redisTemplate.opsForValue().set(
            "bank:transaction-id:" + transactionId,
            transactionData,
            java.time.Duration.ofHours(24));

        log.info("✅ Simulated transaction created: {}", transactionId);
        return transactionId;
    }

    /**
     * Validate bank transaction
     */
    public boolean validateTransaction(String transactionId) {
        log.info("🏦 Validating bank transaction: {}", transactionId);

        // Check mock storage
        for (BankTransaction transaction : mockTransactions.values()) {
            if (transaction.getTransactionId().equals(transactionId) && transaction.isCompleted()) {
                return true;
            }
        }

        return toDetails(redisTemplate.opsForValue().get("bank:transaction-id:" + transactionId))
            .map(BankTransactionDetails::isCompleted)
            .orElse(false);
    }

    /**
     * Get transaction details
     */
    public Map<String, Object> getTransactionDetails(String transactionId) {
        log.info("🏦 Getting transaction details: {}", transactionId);

        for (BankTransaction transaction : mockTransactions.values()) {
            if (transaction.getTransactionId().equals(transactionId)) {
                return Map.of(
                    "transactionId", transaction.getTransactionId(),
                    "referenceCode", transaction.getReferenceCode(),
                    "amount", transaction.getAmount(),
                    "description", transaction.getDescription(),
                    "status", transaction.getStatus(),
                    "completedAt", transaction.getCompletedAt()
                );
            }
        }

        Object data = redisTemplate.opsForValue().get("bank:transaction-id:" + transactionId);
        return toDetails(data).map(BankTransactionDetails::asMap).orElse(null);
    }

    private Optional<BankTransactionDetails> toDetails(Object data) {
        if (data instanceof BankTransaction transaction) {
            return Optional.of(transaction.toDetails());
        }
        if (!(data instanceof Map<?, ?> map)) {
            return Optional.empty();
        }
        try {
            String transactionId = value(map, "transactionId");
            String referenceCode = value(map, "referenceCode");
            String status = value(map, "status");
            Object rawAmount = map.get("amount");
            BigDecimal amount = rawAmount == null ? null : new BigDecimal(rawAmount.toString());
            String description = value(map, "description");
            String completedAt = value(map, "completedAt");
            if (transactionId == null || referenceCode == null || status == null || amount == null) {
                return Optional.empty();
            }
            return Optional.of(new BankTransactionDetails(
                transactionId,
                referenceCode,
                amount,
                description,
                status,
                completedAt == null ? null : LocalDateTime.parse(completedAt)
            ));
        } catch (IllegalArgumentException | java.time.DateTimeException e) {
            log.warn("Ignoring malformed bank transaction data in Redis");
            return Optional.empty();
        }
    }

    private String value(Map<?, ?> map, String key) {
        Object value = map.get(key);
        return value == null ? null : value.toString();
    }

    public record BankTransactionDetails(
        String transactionId,
        String referenceCode,
        BigDecimal amount,
        String description,
        String status,
        LocalDateTime completedAt
    ) {
        public boolean isCompleted() {
            return "COMPLETED".equalsIgnoreCase(status);
        }

        private Map<String, Object> asMap() {
            return Map.of(
                "transactionId", transactionId,
                "referenceCode", referenceCode,
                "amount", amount,
                "description", description == null ? "" : description,
                "status", status,
                "completedAt", completedAt == null ? "" : completedAt
            );
        }
    }

    /**
     * Clear mock transactions (for testing)
     */
    public void clearMockTransactions() {
        mockTransactions.clear();
        log.info("🧹 Cleared mock transactions");
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    private static class BankTransaction {
        private String transactionId;
        private String referenceCode;
        private BigDecimal amount;
        private String description;
        private String status;
        private LocalDateTime completedAt;

        public boolean isCompleted() {
            return "COMPLETED".equals(status);
        }

        private BankTransactionDetails toDetails() {
            return new BankTransactionDetails(
                transactionId, referenceCode, amount, description, status, completedAt);
        }
    }
}
