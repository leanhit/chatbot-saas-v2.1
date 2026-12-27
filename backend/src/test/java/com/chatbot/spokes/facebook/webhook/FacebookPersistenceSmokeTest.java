package com.chatbot.spokes.facebook.webhook;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.ConversationStatus;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import com.chatbot.spokes.facebook.webhook.model.FacebookInboundDedup;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;

import javax.sql.DataSource;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class FacebookPersistenceSmokeTest {

    private static final Long TENANT_ID = 731004L;
    private static final UUID CONNECTION_ID =
            UUID.fromString("36e7c743-6652-4c10-ae1d-c6c3e147c9ac");

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void persistsConversationMessagesOutboundAndDedupWithTenantData() {
        LocalContainerEntityManagerFactoryBean factory = entityManagerFactory();
        var entityManager = factory.getObject().createEntityManager();
        try {
            TenantContext.setTenantId(TENANT_ID);
            entityManager.getTransaction().begin();

            Conversation conversation = Conversation.builder()
                    .tenantId(TENANT_ID)
                    .connectionId(CONNECTION_ID)
                    .externalUserId("psid-persistence-test")
                    .ownerId("owner-persistence-test")
                    .status(ConversationStatus.OPEN)
                    .channel(Channel.FACEBOOK)
                    .isClosedByAgent(false)
                    .isTakenOverByAgent(false)
                    .customerTier("Standard")
                    .language("vi")
                    .build();
            entityManager.persist(conversation);
            entityManager.flush();

            Message inbound = Message.builder()
                    .tenantId(TENANT_ID)
                    .conversationId(conversation.getId())
                    .sender("user")
                    .content("Hello")
                    .messageType("TEXT")
                    .externalMessageId("mid-persistence-test")
                    .isRead(false)
                    .sentTime(LocalDateTime.now())
                    .build();
            entityManager.persist(inbound);

            FacebookInboundDedup dedup = FacebookInboundDedup.builder()
                    .id(UUID.randomUUID())
                    .tenantId(TENANT_ID)
                    .pageId("page-persistence-test")
                    .mid("mid-persistence-test")
                    .status(FacebookInboundDedup.Status.PROCESSED)
                    .build();
            entityManager.persist(dedup);

            FacebookOutboundMessage outbound = FacebookOutboundMessage.builder()
                    .id(UUID.randomUUID())
                    .tenantId(TENANT_ID)
                    .connectionId(CONNECTION_ID)
                    .pageId("page-persistence-test")
                    .recipientPsid("psid-persistence-test")
                    .idempotencyKey("facebook:outbound:persistence-test")
                    .providerMessageId("provider-message-persistence-test")
                    .messageType("TEXT")
                    .payload("{\"text\":\"Hello from bot\"}")
                    .status(FacebookOutboundMessage.Status.SENT)
                    .attempts(1)
                    .sentAt(LocalDateTime.now())
                    .build();
            entityManager.persist(outbound);
            entityManager.getTransaction().commit();

            entityManager.clear();
            Conversation restoredConversation =
                    entityManager.find(Conversation.class, conversation.getId());
            Message restoredInbound =
                    entityManager.createQuery(
                                    "select m from Message m where m.externalMessageId = :mid",
                                    Message.class)
                            .setParameter("mid", "mid-persistence-test")
                            .getSingleResult();
            FacebookInboundDedup restoredDedup =
                    entityManager.find(FacebookInboundDedup.class, dedup.getId());
            FacebookOutboundMessage restoredOutbound =
                    entityManager.find(FacebookOutboundMessage.class, outbound.getId());

            assertNotNull(restoredConversation);
            assertEquals(TENANT_ID, restoredConversation.getTenantId());
            assertEquals(Channel.FACEBOOK, restoredConversation.getChannel());
            assertEquals(TENANT_ID, restoredInbound.getTenantId());
            assertEquals("user", restoredInbound.getSender());
            assertEquals(FacebookInboundDedup.Status.PROCESSED, restoredDedup.getStatus());
            assertEquals(FacebookOutboundMessage.Status.SENT, restoredOutbound.getStatus());
            assertEquals("provider-message-persistence-test",
                    restoredOutbound.getProviderMessageId());
        } finally {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            entityManager.close();
            factory.destroy();
        }
    }

    @Test
    void persistsDeliveryAndReadStateOnTenantMessages() {
        LocalContainerEntityManagerFactoryBean factory = entityManagerFactory();
        var entityManager = factory.getObject().createEntityManager();
        try {
            TenantContext.setTenantId(TENANT_ID);
            entityManager.getTransaction().begin();

            Conversation conversation = Conversation.builder()
                    .tenantId(TENANT_ID)
                    .connectionId(CONNECTION_ID)
                    .externalUserId("psid-read-delivery-test")
                    .ownerId("owner-read-delivery-test")
                    .status(ConversationStatus.OPEN)
                    .channel(Channel.FACEBOOK)
                    .isClosedByAgent(false)
                    .isTakenOverByAgent(false)
                    .build();
            entityManager.persist(conversation);
            entityManager.flush();

            LocalDateTime deliveredAt = LocalDateTime.ofInstant(
                    Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC);
            LocalDateTime readAt = deliveredAt.plusMinutes(1);
            Message outbound = Message.builder()
                    .tenantId(TENANT_ID)
                    .conversationId(conversation.getId())
                    .sender("bot")
                    .content("Hello")
                    .messageType("TEXT")
                    .externalMessageId("provider-read-delivery-test")
                    .isRead(false)
                    .sentTime(deliveredAt.minusMinutes(1))
                    .deliveredAt(deliveredAt)
                    .readAt(readAt)
                    .build();
            entityManager.persist(outbound);
            entityManager.getTransaction().commit();

            entityManager.clear();
            Message restored = entityManager.find(Message.class, outbound.getId());

            assertEquals(deliveredAt, restored.getDeliveredAt());
            assertEquals(readAt, restored.getReadAt());
            assertEquals("bot", restored.getSender());
            assertEquals(TENANT_ID, restored.getTenantId());
        } finally {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            entityManager.close();
            factory.destroy();
        }
    }

    @Test
    void persistsTakeoverAndReleaseStateAndKeepsDedupScopedByTenant() {
        LocalContainerEntityManagerFactoryBean factory = entityManagerFactory();
        var entityManager = factory.getObject().createEntityManager();
        try {
            entityManager.getTransaction().begin();

            Conversation conversation = Conversation.builder()
                    .tenantId(TENANT_ID)
                    .connectionId(CONNECTION_ID)
                    .externalUserId("psid-takeover-test")
                    .ownerId("owner-takeover-test")
                    .status(ConversationStatus.ACTIVE_AGENT)
                    .channel(Channel.FACEBOOK)
                    .isClosedByAgent(false)
                    .isTakenOverByAgent(true)
                    .agentAssignedId(100L)
                    .build();
            entityManager.persist(conversation);
            entityManager.flush();

            FacebookInboundDedup tenantOneDedup = FacebookInboundDedup.builder()
                    .id(UUID.randomUUID())
                    .tenantId(TENANT_ID)
                    .pageId("shared-page")
                    .mid("shared-mid")
                    .status(FacebookInboundDedup.Status.PROCESSED)
                    .build();
            entityManager.persist(tenantOneDedup);

            FacebookInboundDedup tenantTwoDedup = FacebookInboundDedup.builder()
                    .id(UUID.randomUUID())
                    .tenantId(TENANT_ID + 1)
                    .pageId("shared-page")
                    .mid("shared-mid")
                    .status(FacebookInboundDedup.Status.PROCESSED)
                    .build();
            entityManager.persist(tenantTwoDedup);
            entityManager.flush();

            conversation.setIsTakenOverByAgent(false);
            conversation.setAgentAssignedId(null);
            conversation.setStatus(ConversationStatus.OPEN);
            entityManager.merge(conversation);
            entityManager.getTransaction().commit();

            entityManager.clear();
            Conversation restored =
                    entityManager.find(Conversation.class, conversation.getId());

            assertEquals(Boolean.FALSE, restored.getIsTakenOverByAgent());
            assertEquals(null, restored.getAgentAssignedId());
            assertEquals(ConversationStatus.OPEN, restored.getStatus());
            assertEquals(2L,
                    entityManager.createQuery(
                                    "select count(d) from FacebookInboundDedup d "
                                            + "where d.pageId = :pageId and d.mid = :mid",
                                    Long.class)
                            .setParameter("pageId", "shared-page")
                            .setParameter("mid", "shared-mid")
                            .getSingleResult());
        } finally {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            entityManager.close();
            factory.destroy();
        }
    }

    private LocalContainerEntityManagerFactoryBean entityManagerFactory() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:facebook-persistence-" + UUID.randomUUID()
                + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        dataSource.setUser("sa");
        dataSource.setPassword("");
        return entityManagerFactory(dataSource);
    }

    private LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
        LocalContainerEntityManagerFactoryBean factory =
                new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(dataSource);
        factory.setPackagesToScan(
                "com.chatbot.core.message.store.model",
                "com.chatbot.spokes.facebook.webhook.model",
                "com.chatbot.spokes.facebook.outbound.model");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        Properties properties = new Properties();
        properties.put("hibernate.hbm2ddl.auto", "create-drop");
        properties.put("hibernate.dialect", "org.hibernate.dialect.H2Dialect");
        factory.setJpaProperties(properties);
        factory.afterPropertiesSet();
        return factory;
    }
}
