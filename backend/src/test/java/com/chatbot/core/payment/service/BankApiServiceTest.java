package com.chatbot.core.payment.service;

import com.chatbot.core.payment.gateway.service.BankApiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BankApiServiceTest {
    private RedisTemplate<String, Object> redisTemplate;
    private ValueOperations<String, Object> valueOperations;
    private BankApiService bankApiService;

    @BeforeEach
    void setUp() {
        redisTemplate = mock(RedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        bankApiService = new BankApiService(redisTemplate);
    }

    @Test
    void simulatedTransactionsKeepTheirActualIdAndAmount() {
        String transactionId = bankApiService.simulateTransaction(
            "PAYABC123DEF456", new BigDecimal("50000"), "local test");

        assertEquals(transactionId, bankApiService.findTransactionByReference("PAYABC123DEF456"));
        assertTrue(bankApiService.validateTransaction(transactionId));
        assertEquals(
            new BigDecimal("50000"),
            bankApiService.findCompletedTransactionByReference("PAYABC123DEF456")
                .orElseThrow().amount());
    }

    @Test
    void readsExistingRedisTransactionWithoutGeneratingAnotherId() {
        Map<String, Object> transaction = Map.of(
            "transactionId", "BANK-REAL-1",
            "referenceCode", "PAYABC123DEF456",
            "amount", new BigDecimal("50000"),
            "description", "payment",
            "status", "COMPLETED",
            "completedAt", "2026-12-22T10:00:00"
        );
        when(valueOperations.get("bank:transaction:PAYABC123DEF456")).thenReturn(transaction);

        assertEquals("BANK-REAL-1",
            bankApiService.findTransactionByReference("PAYABC123DEF456"));
    }
}
