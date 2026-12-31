package com.chatbot.core.message.store.repository;

import com.chatbot.config.AbstractTestcontainersIntegrationTest;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.ConversationStatus;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.kernel.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConversationInboxRepositoryIntegrationTest extends AbstractTestcontainersIntegrationTest {

    private static final Long TENANT_ID = 812345L;
    private static final Long OTHER_TENANT_ID = 812346L;
    private static final String OWNER_ID = "inbox-filter-owner";
    private static final UUID CONNECTION_ID = UUID.fromString("36e7c743-6652-4c10-ae1d-c6c3e147c9ac");

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private MessageRepository messageRepository;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(TENANT_ID);
    }

    @AfterEach
    void tearDown() {
        messageRepository.deleteByTenantId(TENANT_ID);
        messageRepository.deleteByTenantId(OTHER_TENANT_ID);
        conversationRepository.deleteByTenantId(TENANT_ID);
        conversationRepository.deleteByTenantId(OTHER_TENANT_ID);
        TenantContext.clear();
    }

    @Test
    void searchInbox_appliesTenantHandlingAssigneeUnreadAndSlaFilters() {
        Conversation matching = saveConversation(TENANT_ID, false, null, 2);
        Conversation handledByAgent = saveConversation(TENANT_ID, true, null, 2);
        Conversation assigned = saveConversation(TENANT_ID, false, 100L, 2);
        Conversation otherTenant = saveConversation(OTHER_TENANT_ID, false, null, 2);

        saveUnreadMessage(matching);
        saveUnreadMessage(handledByAgent);
        saveUnreadMessage(assigned);
        saveUnreadMessage(otherTenant);

        var result = conversationRepository.searchInbox(
                TENANT_ID, false, OWNER_ID, CONNECTION_ID, null, ConversationStatus.OPEN,
                null, true, true, true, PageRequest.of(0, 20));

        assertEquals(1, result.getTotalElements());
        assertEquals(matching.getId(), result.getContent().get(0).getId());
    }

    @Test
    void searchInbox_canSelectReadAndSlaCompliantConversations() {
        Conversation unreadAndBreached = saveConversation(TENANT_ID, false, null, 1);
        Conversation readAndCompliant = saveConversation(TENANT_ID, false, null, 0);
        saveUnreadMessage(unreadAndBreached);
        saveMessage(readAndCompliant, true);

        var result = conversationRepository.searchInbox(
                TENANT_ID, false, OWNER_ID, CONNECTION_ID, null, ConversationStatus.OPEN,
                null, true, false, false, PageRequest.of(0, 20));

        assertEquals(1, result.getTotalElements());
        assertEquals(readAndCompliant.getId(), result.getContent().get(0).getId());
    }

    private Conversation saveConversation(Long tenantId, boolean takenOver, Long assigneeId, int slaBreaches) {
        Conversation conversation = Conversation.builder()
                .tenantId(tenantId)
                .ownerId(OWNER_ID)
                .connectionId(CONNECTION_ID)
                .externalUserId(UUID.randomUUID().toString())
                .status(ConversationStatus.OPEN)
                .isTakenOverByAgent(takenOver)
                .isClosedByAgent(false)
                .agentAssignedId(assigneeId)
                .slaBreachCount(slaBreaches)
                .build();
        return conversationRepository.saveAndFlush(conversation);
    }

    private void saveUnreadMessage(Conversation conversation) {
        saveMessage(conversation, false);
    }

    private void saveMessage(Conversation conversation, boolean read) {
        Message message = Message.builder()
                .conversationId(conversation.getId())
                .tenantId(conversation.getTenantId())
                .sender("user")
                .messageType("text")
                .isRead(read)
                .content("test")
                .build();
        messageRepository.saveAndFlush(message);
    }
}
