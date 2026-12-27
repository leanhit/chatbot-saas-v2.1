package com.chatbot.core.payment.service;

import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.plan.repository.PackageRepository;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.payment.common.event.PaymentCompletedEvent;
import com.chatbot.core.payment.gateway.model.Webhook;
import com.chatbot.core.payment.gateway.model.Webhook.WebhookEventType;
import com.chatbot.core.payment.gateway.repository.WebhookDeliveryOutboxRepository;
import com.chatbot.core.payment.gateway.repository.WebhookRepository;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import com.chatbot.core.kernel.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

import com.chatbot.config.AbstractTestcontainersIntegrationTest;

/**
 * Integration test for SimplePaymentService using Testcontainers PostgreSQL database
 * Tests payment flow with real PostgreSQL database operations
 */
@TestPropertySource(properties = "simplepayment.webhook.outbox-poll-ms=3600000")
class SimplePaymentServiceIntegrationTest extends AbstractTestcontainersIntegrationTest {

    @Autowired
    private SimplePaymentRepository paymentRepository;

    @Autowired
    private SimplePaymentService simplePaymentService;

    @Autowired
    private PackageRepository packageRepository;

    @Autowired
    private WebhookRepository webhookRepository;

    @Autowired
    private WebhookDeliveryOutboxRepository webhookDeliveryOutboxRepository;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    @Qualifier("paymentTransactionManager")
    private PlatformTransactionManager paymentTransactionManager;

    @Autowired
    @Qualifier("sharedDataSource")
    private DataSource sharedDataSource;

    private Package testPackage;
    private Long testUserId = 1L;
    private Long testTenantId = 1L;
    private String outboxTestReference;
    private Long outboxTestWebhookId;

    @BeforeEach
    void setUp() {
        // Clean up database
        paymentRepository.deleteAll();
        packageRepository.deleteAll();

        // Set tenant context
        TenantContext.setTenantId(testTenantId);

        // Create test package
        testPackage = new Package();
        testPackage.setPackageId("PKG-001");
        testPackage.setName("Basic Package");
        testPackage.setPrice(BigDecimal.valueOf(100000));
        testPackage.setCurrency("VND");
        testPackage.setDuration("1 month");
        testPackage.setMessageLimit(1000);
        testPackage.setChatbotLimit(5);
        testPackage.setHasPrioritySupport(false);
        testPackage.setHasAnalytics(true);
        testPackage.setHasAdvancedAnalytics(false);
        testPackage.setHasCustomIntegrations(false);
        testPackage.setHasDedicatedSupport(false);
        testPackage.setHasCustomFeatures(false);
        testPackage.setHasSlaGuarantee(false);
        testPackage.setIsActive(true);
        testPackage.setSortOrder(1);
        testPackage.setCreatedAt(LocalDateTime.now());
        testPackage.setUpdatedAt(LocalDateTime.now());
        testPackage = packageRepository.save(testPackage);
    }

    @AfterEach
    void tearDown() {
        paymentRepository.deleteAll();
        packageRepository.deleteAll();
        if (outboxTestReference != null) {
            webhookDeliveryOutboxRepository.deleteAll(
                webhookDeliveryOutboxRepository.findByPaymentReferenceCode(outboxTestReference));
            webhookDeliveryOutboxRepository.deleteAll(
                webhookDeliveryOutboxRepository.findByPaymentReferenceCode(outboxTestReference + "-ROLLBACK"));
        }
        if (outboxTestWebhookId != null) {
            webhookRepository.deleteById(outboxTestWebhookId);
        }
        TenantContext.clear();
    }

    @Test
    void testPackageRepository_SaveAndFind() {
        // Act
        Optional<Package> foundPackage = packageRepository.findByPackageId("PKG-001");

        // Assert
        assertTrue(foundPackage.isPresent());
        assertEquals("Basic Package", foundPackage.get().getName());
        assertEquals(0, BigDecimal.valueOf(100000).compareTo(foundPackage.get().getPrice()));
    }

    @Test
    void testPaymentRepository_SaveAndFindByReference() {
        // Arrange
        SimplePayment payment = new SimplePayment();
        payment.setReferenceCode("REF-TEST-001");
        payment.setAmount(BigDecimal.valueOf(100000));
        payment.setStatus(PaymentStatus.PENDING);
        payment.setUserId(testUserId);
        payment.setTenantId(testTenantId);
        payment.setCreatedAt(LocalDateTime.now());
        payment.setUpdatedAt(LocalDateTime.now());
        paymentRepository.save(payment);

        // Act
        Optional<SimplePayment> foundPayment = paymentRepository.findByReferenceCode("REF-TEST-001");

        // Assert
        assertTrue(foundPayment.isPresent());
        assertEquals("REF-TEST-001", foundPayment.get().getReferenceCode());
        assertEquals(PaymentStatus.PENDING, foundPayment.get().getStatus());
        assertEquals(testUserId, foundPayment.get().getUserId());
    }

    @Test
    void testPaymentRepository_FindByReference_NotFound() {
        // Act
        Optional<SimplePayment> foundPayment = paymentRepository.findByReferenceCode("REF-NONEXISTENT");

        // Assert
        assertFalse(foundPayment.isPresent());
    }

    @Test
    void simplePaymentMapsCreatedAtToOneDatabaseColumn() {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(sharedDataSource);

        assertEquals(1, jdbcTemplate.queryForObject("""
            SELECT COUNT(*)
            FROM information_schema.columns
            WHERE table_schema IN ('user_db', 'public')
              AND table_name = 'simple_payments'
              AND column_name = 'created_at'
            """, Integer.class));
    }

    @Test
    void webhookOutboxSharesPaymentTransactionCommitAndRollback() {
        outboxTestReference = "REF-OUTBOX-" + java.util.UUID.randomUUID();
        Webhook webhook = Webhook.builder()
            .name("Outbox integration test")
            .url("https://example.com/outbox-test")
            .secret("test-secret")
            .isActive(true)
            .eventTypes(java.util.EnumSet.of(WebhookEventType.PAYMENT_COMPLETED))
            .build();
        webhook = webhookRepository.saveAndFlush(webhook);
        outboxTestWebhookId = webhook.getId();

        TransactionTemplate transaction = new TransactionTemplate(paymentTransactionManager);
        transaction.executeWithoutResult(status -> {
            eventPublisher.publishEvent(paymentCompletedEvent(outboxTestReference));
            eventPublisher.publishEvent(paymentCompletedEvent(outboxTestReference));
        });

        assertEquals(1, webhookDeliveryOutboxRepository.countByPaymentReferenceCode(outboxTestReference));

        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            eventPublisher.publishEvent(paymentCompletedEvent(outboxTestReference + "-ROLLBACK"));
            throw new IllegalStateException("force transaction rollback");
        }));

        assertEquals(0, webhookDeliveryOutboxRepository
            .countByPaymentReferenceCode(outboxTestReference + "-ROLLBACK"));
    }

    @Test
    void concurrentPaymentCompletionOnlyTransitionsAndEnqueuesOnce() throws Exception {
        outboxTestReference = "REF-RACE-" + java.util.UUID.randomUUID();
        Webhook webhook = Webhook.builder()
            .name("Race integration test")
            .url("https://example.com/race-test")
            .secret("test-secret")
            .isActive(true)
            .eventTypes(java.util.EnumSet.of(WebhookEventType.PAYMENT_COMPLETED))
            .build();
        webhook = webhookRepository.saveAndFlush(webhook);
        outboxTestWebhookId = webhook.getId();

        SimplePayment payment = new SimplePayment();
        payment.setReferenceCode(outboxTestReference);
        payment.setUserId(testUserId);
        payment.setTenantId(testTenantId);
        payment.setAmount(new BigDecimal("10000"));
        payment.setCurrency("VND");
        payment.setStatus(PaymentStatus.PENDING);
        paymentRepository.saveAndFlush(payment);

        var executor = Executors.newFixedThreadPool(2);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try {
            var completion = (java.util.concurrent.Callable<Boolean>) () -> {
                TenantContext.setTenantId(testTenantId);
                ready.countDown();
                try {
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timed out waiting to start concurrent payment completion");
                    }
                    return simplePaymentService.completePayment(outboxTestReference, "BANK-RACE");
                } finally {
                    TenantContext.clear();
                }
            };
            var first = executor.submit(completion);
            var second = executor.submit(completion);
            assertTrue(ready.await(10, TimeUnit.SECONDS), "Both payment completion calls should be ready");
            start.countDown();

            int successfulCompletions = (first.get(30, TimeUnit.SECONDS) ? 1 : 0)
                + (second.get(30, TimeUnit.SECONDS) ? 1 : 0);

            assertEquals(1, successfulCompletions);
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS),
                "Payment completion workers should terminate");
        }

        assertEquals(PaymentStatus.COMPLETED,
            paymentRepository.findByReferenceCode(outboxTestReference).orElseThrow().getStatus());
        assertEquals(1, webhookDeliveryOutboxRepository.countByPaymentReferenceCode(outboxTestReference));
    }

    @Test
    void paymentMigrationsEnforceUniqueBankIdsAndCreateOutboxes() {
        String schema = "payment_migration_test_" + java.util.UUID.randomUUID().toString().replace("-", "");
        JdbcTemplate jdbcTemplate = new JdbcTemplate(sharedDataSource);
        jdbcTemplate.execute("CREATE SCHEMA " + schema);
        jdbcTemplate.execute("""
            CREATE TABLE %s.simple_payments (
                id bigint PRIMARY KEY,
                bank_transaction_id varchar(100)
            )
            """.formatted(schema));
        Flyway flyway = Flyway.configure()
            .dataSource(sharedDataSource)
            .schemas(schema)
            .defaultSchema(schema)
            .baselineOnMigrate(true)
            .baselineVersion(MigrationVersion.fromVersion("4"))
            .locations("classpath:db/migration/shared")
            .load();

        try {
            flyway.migrate();
            assertEquals(1, jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM pg_indexes
                WHERE schemaname = ?
                  AND indexname = 'uq_simple_payments_bank_transaction_id'
                """, Integer.class, schema));
            jdbcTemplate.update("INSERT INTO " + schema
                + ".simple_payments (id, bank_transaction_id) VALUES (1, 'BANK-DUP')");
            assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("INSERT INTO " + schema
                    + ".simple_payments (id, bank_transaction_id) VALUES (2, 'BANK-DUP')"));
            assertEquals(schema + ".webhook_delivery_outbox",
                jdbcTemplate.queryForObject("SELECT to_regclass(?)", String.class,
                    schema + ".webhook_delivery_outbox"));
            assertEquals(schema + ".payment_refund_outbox",
                jdbcTemplate.queryForObject("SELECT to_regclass(?)", String.class,
                    schema + ".payment_refund_outbox"));
            assertEquals(1, jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.table_constraints
                WHERE table_schema = ?
                  AND table_name = 'payment_refund_outbox'
                  AND constraint_type = 'UNIQUE'
                """, Integer.class, schema));
            assertEquals("YES", jdbcTemplate.queryForObject("""
                SELECT is_nullable
                FROM information_schema.columns
                WHERE table_schema = ?
                  AND table_name = 'payment_refund_outbox'
                  AND column_name = 'next_attempt_at'
                """, String.class, schema));
        } finally {
            jdbcTemplate.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }

    private PaymentCompletedEvent paymentCompletedEvent(String referenceCode) {
        return new PaymentCompletedEvent(
            this,
            referenceCode,
            testUserId,
            testTenantId,
            new BigDecimal("10000"),
            "VND",
            "BANK-OUTBOX",
            null,
            LocalDateTime.now(),
            "outbox transaction test");
    }

}
