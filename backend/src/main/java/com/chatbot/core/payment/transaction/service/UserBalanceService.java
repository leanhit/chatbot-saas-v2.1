package com.chatbot.core.payment.transaction.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.chatbot.core.user.repository.UserRepository;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.model.UserBalanceEntry;
import com.chatbot.core.user.repository.UserBalanceEntryRepository;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserBalanceService {
    private final UserRepository userRepository;
    private final UserBalanceEntryRepository balanceEntryRepository;

    /** Add a positive amount to the user's balance in an independent transaction. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW, transactionManager = "userTransactionManager")
    public void updateUserBalanceInSeparateTransaction(Long userId, BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Credit amount must be positive");
        }
        applyChange(userId, amount, "CREDIT", null, "Balance credit");
    }

    /**
     * Deduct user balance
     */
    @Transactional(transactionManager = "userTransactionManager")
    public void deductUserBalance(Long userId, BigDecimal amount) {
        deductUserBalance(userId, amount, null);
    }

    @Transactional(transactionManager = "userTransactionManager")
    public void deductUserBalance(Long userId, BigDecimal amount, String paymentReference) {
        log.info("💸 Deducting balance for user: {}, amount: {}", userId, amount);
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Deduction amount must be positive");
        }
        applyChange(userId, amount, paymentReference == null ? "PACKAGE_PURCHASE_DEBIT" : "REFUND_DEBIT",
            paymentReference, "Balance debit");
    }

    /**
     * Check if user has sufficient balance
     */
    @Transactional(readOnly = true, transactionManager = "userTransactionManager")
    public boolean hasSufficientBalance(Long userId, BigDecimal requiredAmount) {
        log.debug("Checking balance for user: {}, required: {}", userId, requiredAmount);
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
        return requiredAmount != null
            && requiredAmount.signum() >= 0
            && user.getBalance().compareTo(requiredAmount) >= 0;
    }

    /**
     * Credit user balance
     */
    @Transactional(transactionManager = "userTransactionManager")
    public void creditUserBalance(Long userId, BigDecimal amount) {
        creditUserBalance(userId, amount, null);
    }

    @Transactional(transactionManager = "userTransactionManager")
    public void creditUserBalance(Long userId, BigDecimal amount, String paymentReference) {
        log.info("💰 Crediting balance for user: {}, amount: {}", userId, amount);
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Credit amount must be positive");
        }
        applyChange(userId, amount, paymentReference == null ? "CREDIT" : "PAYMENT_CREDIT",
            paymentReference, "Payment balance credit");
    }

    private void applyChange(
            Long userId, BigDecimal amount, String operation,
            String paymentReference, String description) {
        User user = userRepository.findByIdWithLock(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
        if (paymentReference != null) {
            var existing = balanceEntryRepository
                .findByPaymentReferenceAndOperation(paymentReference, operation);
            if (existing.isPresent()) {
                UserBalanceEntry entry = existing.get();
                if (!entry.getUserId().equals(userId)
                        || entry.getAmount().compareTo(amount) != 0) {
                    throw new IllegalStateException(
                        "Payment reference was already used for a different balance operation");
                }
                return;
            }
        }

        BigDecimal nextBalance;
        if (operation.endsWith("_DEBIT")) {
            if (user.getBalance().compareTo(amount) < 0) {
                throw new IllegalStateException("Insufficient balance");
            }
            nextBalance = user.getBalance().subtract(amount);
        } else {
            nextBalance = user.getBalance().add(amount);
        }
        user.setBalance(nextBalance);
        userRepository.save(user);

        UserBalanceEntry entry = new UserBalanceEntry();
        entry.setUserId(userId);
        entry.setPaymentReference(paymentReference);
        entry.setOperation(operation);
        entry.setAmount(amount);
        entry.setBalanceAfter(nextBalance);
        entry.setDescription(description);
        balanceEntryRepository.save(entry);
    }
}
