package com.chatbot.core.payment.service;

import com.chatbot.core.payment.transaction.service.UserBalanceService;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.model.UserBalanceEntry;
import com.chatbot.core.user.repository.UserBalanceEntryRepository;
import com.chatbot.core.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserBalanceServiceTest {
    private UserRepository userRepository;
    private UserBalanceEntryRepository entryRepository;
    private UserBalanceService userBalanceService;
    private User user;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        entryRepository = mock(UserBalanceEntryRepository.class);
        userBalanceService = new UserBalanceService(userRepository, entryRepository);
        user = User.builder()
            .id(7L)
            .balance(new BigDecimal("100"))
            .build();
        when(userRepository.findByIdWithLock(7L)).thenReturn(Optional.of(user));
    }

    @Test
    void creditsBalanceAndWritesLedgerWithReference() {
        userBalanceService.creditUserBalance(7L, new BigDecimal("25"), "PAY-1");

        assertEquals(new BigDecimal("125"), user.getBalance());
        verify(userRepository).save(user);
        verify(entryRepository).save(any(UserBalanceEntry.class));
    }

    @Test
    void repeatedPaymentCreditIsIdempotent() {
        UserBalanceEntry existing = new UserBalanceEntry();
        existing.setUserId(7L);
        existing.setPaymentReference("PAY-1");
        existing.setOperation("PAYMENT_CREDIT");
        existing.setAmount(new BigDecimal("25"));
        when(entryRepository.findByPaymentReferenceAndOperation("PAY-1", "PAYMENT_CREDIT"))
            .thenReturn(Optional.of(existing));

        userBalanceService.creditUserBalance(7L, new BigDecimal("25"), "PAY-1");

        assertEquals(new BigDecimal("100"), user.getBalance());
        verify(userRepository, never()).save(user);
        verify(entryRepository, never()).save(any(UserBalanceEntry.class));
    }

    @Test
    void debitsBalanceAndWritesLedgerWithReference() {
        userBalanceService.deductUserBalance(7L, new BigDecimal("40"), "REFUND-1");

        assertEquals(new BigDecimal("60"), user.getBalance());
        ArgumentCaptor<UserBalanceEntry> entryCaptor =
            ArgumentCaptor.forClass(UserBalanceEntry.class);
        verify(entryRepository).save(entryCaptor.capture());
        assertEquals("REFUND_DEBIT", entryCaptor.getValue().getOperation());
        assertEquals("REFUND-1", entryCaptor.getValue().getPaymentReference());
        assertEquals(new BigDecimal("40"), entryCaptor.getValue().getAmount());
        assertEquals(new BigDecimal("60"), entryCaptor.getValue().getBalanceAfter());
    }

    @Test
    void repeatedRefundDebitIsIdempotent() {
        UserBalanceEntry existing = new UserBalanceEntry();
        existing.setUserId(7L);
        existing.setPaymentReference("REFUND-1");
        existing.setOperation("REFUND_DEBIT");
        existing.setAmount(new BigDecimal("40"));
        when(entryRepository.findByPaymentReferenceAndOperation("REFUND-1", "REFUND_DEBIT"))
            .thenReturn(Optional.of(existing));

        userBalanceService.deductUserBalance(7L, new BigDecimal("40"), "REFUND-1");

        assertEquals(new BigDecimal("100"), user.getBalance());
        verify(userRepository, never()).save(user);
        verify(entryRepository, never()).save(any(UserBalanceEntry.class));
    }

    @Test
    void preventsOverdraftWithoutWritingLedger() {
        assertThrows(IllegalStateException.class, () ->
            userBalanceService.deductUserBalance(7L, new BigDecimal("101")));

        assertEquals(new BigDecimal("100"), user.getBalance());
        verify(entryRepository, never()).save(any(UserBalanceEntry.class));
    }
}
