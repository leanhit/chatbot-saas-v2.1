package com.chatbot.core.penny.controller;

import com.chatbot.core.penny.escalation.EscalationTicketController;
import com.chatbot.core.penny.escalation.EscalationTicketRepository;
import com.chatbot.core.penny.escalation.mapper.EscalationTicketMapper;
import com.chatbot.core.penny.flow.controller.BotFlowController;
import com.chatbot.core.penny.flow.service.BotFlowService;
import com.chatbot.core.penny.kb.EmbeddingService;
import com.chatbot.core.penny.kb.KnowledgeArticleRepository;
import com.chatbot.core.penny.kb.KnowledgeBaseSearchService;
import com.chatbot.core.penny.kb.mapper.KnowledgeArticleMapper;
import com.chatbot.core.penny.mapper.KnowledgeDocumentMapper;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.penny.service.DocumentProcessingService;
import com.chatbot.core.penny.service.KnowledgeIndexRebuildService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.security.SecurityUtils;
import com.chatbot.shared.storage.UploadSafetyValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class PennyTenantRoleSecurityTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void kbDocsFlowsAndEscalationRejectNonActiveMembers() {
        Long tenantId = 1L;
        UUID botId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        when(permissionValidator.getCurrentUserEmail()).thenReturn("outsider@test");
        when(permissionValidator.isActiveMember(tenantId, "outsider@test")).thenReturn(false);

        KnowledgeArticleRepository articleRepo = mock(KnowledgeArticleRepository.class);
        PennyBotRepository botRepo = mock(PennyBotRepository.class);
        KnowledgeBaseController kbController = new KnowledgeBaseController(
                articleRepo, botRepo, mock(EmbeddingService.class),
                mock(KnowledgeBaseSearchService.class), mock(KnowledgeArticleMapper.class), permissionValidator);

        DocumentProcessingService docService = mock(DocumentProcessingService.class);
        KnowledgeDocumentController docController = new KnowledgeDocumentController(
                docService, mock(com.chatbot.core.penny.kb.KnowledgeChunkSearchService.class),
                mock(KnowledgeIndexRebuildService.class), mock(KnowledgeDocumentMapper.class),
                mock(UploadSafetyValidator.class), botRepo, permissionValidator);

        BotFlowService flowService = mock(BotFlowService.class);
        BotFlowController flowController = new BotFlowController(flowService, permissionValidator);

        EscalationTicketRepository ticketRepo = mock(EscalationTicketRepository.class);
        EscalationTicketController ticketController = new EscalationTicketController(
                ticketRepo, new EscalationTicketMapper(), botRepo, permissionValidator);

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentTenantId).thenReturn(Optional.of(tenantId));

            assertThrows(InsufficientPermissionException.class, () -> kbController.getStats(botId));
            assertThrows(InsufficientPermissionException.class, () -> docController.getDocuments(botId));
            assertThrows(InsufficientPermissionException.class, () -> flowController.listFlows(botId));
            assertThrows(InsufficientPermissionException.class, () -> ticketController.getPendingTickets(botId));
        }

        verifyNoInteractions(articleRepo, docService, flowService, ticketRepo, botRepo);
    }

    @Test
    void escalationTicketLookupRejectsForeignTenantBotOrTicket() {
        Long tenantId = 1L;
        UUID foreignBotId = UUID.randomUUID();
        UUID ticketId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        PennyBotRepository botRepo = mock(PennyBotRepository.class);
        EscalationTicketRepository ticketRepo = mock(EscalationTicketRepository.class);

        when(permissionValidator.getCurrentUserEmail()).thenReturn("member@tenant.test");
        when(permissionValidator.isActiveMember(tenantId, "member@tenant.test")).thenReturn(true);
        when(botRepo.findByIdAndTenantId(foreignBotId, tenantId)).thenReturn(Optional.empty());

        EscalationTicketController controller = new EscalationTicketController(
                ticketRepo, new EscalationTicketMapper(), botRepo, permissionValidator);

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentTenantId).thenReturn(Optional.of(tenantId));
            assertThrows(IllegalArgumentException.class, () -> controller.getTicket(foreignBotId, ticketId));
            assertThrows(IllegalArgumentException.class, () -> controller.cancelTicket(foreignBotId, ticketId));
        }
        verifyNoInteractions(ticketRepo);
    }
}
