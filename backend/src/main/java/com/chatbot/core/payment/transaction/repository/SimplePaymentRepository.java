package com.chatbot.core.payment.transaction.repository;

import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SimplePaymentRepository extends JpaRepository<SimplePayment, Long> {

    Optional<SimplePayment> findByReferenceCode(String referenceCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM SimplePayment p WHERE p.referenceCode = :referenceCode")
    Optional<SimplePayment> findByReferenceCodeWithLock(@Param("referenceCode") String referenceCode);

    Optional<SimplePayment> findByReferenceCodeAndTenantId(String referenceCode, Long tenantId);

    List<SimplePayment> findByUserIdAndTenantIdOrderByCreatedAtDesc(Long userId, Long tenantId);

    List<SimplePayment> findByTenantId(Long tenantId);

    List<SimplePayment> findByStatusAndExpiresAtBefore(PaymentStatus status, LocalDateTime dateTime);

    @Query("SELECT p FROM SimplePayment p WHERE p.status = :status AND p.createdAt > :since")
    List<SimplePayment> findPendingPaymentsSince(@Param("status") PaymentStatus status, @Param("since") LocalDateTime since);

    @Query("SELECT p FROM SimplePayment p WHERE p.status = 'PENDING' AND p.expiresAt > :now")
    List<SimplePayment> findActivePendingPayments(@Param("now") LocalDateTime now);

    boolean existsByReferenceCode(String referenceCode);
    boolean existsByBankTransactionId(String bankTransactionId);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional(
        value = "paymentTransactionManager", rollbackFor = Exception.class)
    @Query("""
        UPDATE SimplePayment p
        SET p.status = :expiredStatus
        WHERE p.referenceCode = :referenceCode
          AND p.status = :pendingStatus
          AND p.expiresAt IS NOT NULL
          AND p.expiresAt < :now
        """)
    int expirePendingPayment(
        @Param("referenceCode") String referenceCode,
        @Param("pendingStatus") PaymentStatus pendingStatus,
        @Param("expiredStatus") PaymentStatus expiredStatus,
        @Param("now") LocalDateTime now);

    // Methods for free package limit validation
    @Query("SELECT COUNT(p) FROM SimplePayment p WHERE p.tenantId = :tenantId AND p.createdAt >= :monthStart AND p.status = :status")
    Long countByTenantIdAndCreatedAtAfterAndStatus(@Param("tenantId") Long tenantId, 
                                                   @Param("monthStart") LocalDateTime monthStart, 
                                                   @Param("status") PaymentStatus status);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM SimplePayment p WHERE p.tenantId = :tenantId AND p.createdAt >= :monthStart AND p.status = :status")
    BigDecimal sumAmountByTenantIdAndCreatedAtAfterAndStatus(@Param("tenantId") Long tenantId, 
                                                           @Param("monthStart") LocalDateTime monthStart, 
                                                           @Param("status") PaymentStatus status);

    // Methods for package validation
    @Query("SELECT COUNT(p) > 0 FROM SimplePayment p WHERE p.userId = :userId AND p.tenantId = :tenantId AND p.targetPackageId = :packageId AND p.createdAt >= :since AND p.status = :status")
    boolean existsByUserIdAndTenantIdAndTargetPackageIdAndCreatedAtAfterAndStatus(@Param("userId") Long userId,
                                                                                  @Param("tenantId") Long tenantId,
                                                                                  @Param("packageId") String packageId,
                                                                                  @Param("since") LocalDateTime since,
                                                                                  @Param("status") PaymentStatus status);

    @Query("SELECT COUNT(p) FROM SimplePayment p WHERE p.tenantId = :tenantId AND p.status = :status")
    Long countByTenantIdAndStatus(@Param("tenantId") Long tenantId, @Param("status") PaymentStatus status);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM SimplePayment p WHERE p.tenantId = :tenantId AND p.status = :status")
    BigDecimal sumAmountByTenantIdAndStatus(@Param("tenantId") Long tenantId, @Param("status") PaymentStatus status);

    // Methods for payment analytics
    List<SimplePayment> findByCreatedAtBetween(LocalDateTime startDate, LocalDateTime endDate);

    List<SimplePayment> findByCreatedAtBetweenAndTenantId(LocalDateTime startDate, LocalDateTime endDate, Long tenantId);

    List<SimplePayment> findByStatusAndCreatedAtAfter(PaymentStatus status, LocalDateTime since);

    List<SimplePayment> findByStatusAndCreatedAtAfterAndTenantId(PaymentStatus status, LocalDateTime since, Long tenantId);

    @Query("SELECT COUNT(p) FROM SimplePayment p WHERE p.status = :status")
    Long countByStatus(@Param("status") PaymentStatus status);

    @Query("SELECT COUNT(p) FROM SimplePayment p WHERE p.status = :status AND p.tenantId = :tenantId")
    Long countByStatusAndTenantId(@Param("status") PaymentStatus status, @Param("tenantId") Long tenantId);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional(value = "paymentTransactionManager", rollbackFor = Exception.class)
    @Query("DELETE FROM SimplePayment p WHERE p.tenantId = :tenantId")
    void deleteByTenantId(@Param("tenantId") Long tenantId);
}
