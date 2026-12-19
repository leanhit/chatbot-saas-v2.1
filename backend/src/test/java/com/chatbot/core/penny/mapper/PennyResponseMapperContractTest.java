package com.chatbot.core.penny.mapper;

import com.chatbot.core.penny.escalation.EscalationTicket;
import com.chatbot.core.penny.escalation.dto.EscalationTicketResponse;
import com.chatbot.core.penny.escalation.mapper.EscalationTicketMapper;
import com.chatbot.core.penny.kb.KnowledgeArticle;
import com.chatbot.core.penny.kb.dto.KnowledgeArticleResponse;
import com.chatbot.core.penny.kb.mapper.KnowledgeArticleMapper;
import com.chatbot.core.penny.model.PennyKnowledgeDocument;
import com.chatbot.core.penny.dto.KnowledgeDocumentResponse;
import com.chatbot.core.penny.dto.response.MiddlewareResponse;
import com.chatbot.core.penny.providers.llm.LlmResponse;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PennyResponseMapperContractTest {

    @Test
    void mapsEscalationArticleAndDocumentResponses() {
        LocalDateTime timestamp = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        EscalationTicket ticket = EscalationTicket.builder()
                .id(UUID.fromString("13814000-1dd2-11b2-8000-000000000010"))
                .botId(UUID.fromString("13814000-1dd2-11b2-8000-000000000011"))
                .tenantId(7L)
                .userId("20")
                .conversationId("30")
                .reason("Angry customer")
                .status("OPEN")
                .assignedAgentId("40")
                .priority("HIGH")
                .confidenceScore(0.88)
                .metadata("{\"source\":\"test\"}")
                .resolutionNotes("Resolved")
                .resolvedAt(timestamp)
                .build();

        EscalationTicketResponse ticketResponse = new EscalationTicketMapper().toResponse(ticket);
        assertEquals(UUID.fromString("13814000-1dd2-11b2-8000-000000000010"), ticketResponse.id());
        assertEquals(UUID.fromString("13814000-1dd2-11b2-8000-000000000011"), ticketResponse.botId());
        assertEquals(7L, ticketResponse.tenantId());
        assertEquals("OPEN", ticketResponse.status());
        assertEquals("HIGH", ticketResponse.priority());
        assertEquals(0.88, ticketResponse.confidenceScore());
        assertNull(new EscalationTicketMapper().toResponse(null));

        KnowledgeArticle article = KnowledgeArticle.builder()
                .id(UUID.fromString("13814000-1dd2-11b2-8000-000000000012"))
                .botId(UUID.fromString("13814000-1dd2-11b2-8000-000000000011"))
                .tenantId(7L)
                .title("Refund policy")
                .content("Refund details")
                .category("billing")
                .tags("refund,payment")
                .embeddingModel("text-embedding")
                .sourceUrl("https://example.test/refund")
                .isActive(true)
                .priority(5)
                .createdBy("admin")
                .build();

        KnowledgeArticleResponse articleResponse = new KnowledgeArticleMapper().toResponse(article);
        assertEquals(UUID.fromString("13814000-1dd2-11b2-8000-000000000012"), articleResponse.id());
        assertEquals(7L, articleResponse.tenantId());
        assertEquals("Refund policy", articleResponse.title());
        assertEquals("refund,payment", articleResponse.tags());
        assertTrue(articleResponse.isActive());
        assertNull(new KnowledgeArticleMapper().toResponse(null));

        PennyKnowledgeDocument document = PennyKnowledgeDocument.builder()
                .id(UUID.fromString("13814000-1dd2-11b2-8000-000000000013"))
                .botId(UUID.fromString("13814000-1dd2-11b2-8000-000000000011"))
                .tenantId(7L)
                .documentName("policy.pdf")
                .fileName("policy.pdf")
                .fileType("application/pdf")
                .fileSize(1024L)
                .fileUrl("https://example.test/policy.pdf")
                .status("COMPLETED")
                .totalPages(4)
                .totalChunks(20)
                .metadata("{\"source\":\"upload\"}")
                .uploadedBy("admin")
                .build();
        document.setCreatedAt(LocalDateTime.of(2025, 1, 1, 3, 4, 5));
        document.setUpdatedAt(LocalDateTime.of(2025, 1, 2, 3, 4, 5));
        document.setProcessedAt(LocalDateTime.of(2025, 1, 2, 4, 4, 5));

        KnowledgeDocumentResponse documentResponse = new KnowledgeDocumentMapper().toResponse(document);
        assertEquals(UUID.fromString("13814000-1dd2-11b2-8000-000000000013"), documentResponse.id());
        assertEquals(7L, documentResponse.tenantId());
        assertEquals("policy.pdf", documentResponse.documentName());
        assertEquals("COMPLETED", documentResponse.status());
        assertEquals(Instant.parse("2025-01-01T03:04:05Z"), documentResponse.createdAt());
        assertEquals(Instant.parse("2025-01-02T04:04:05Z"), documentResponse.processedAt());
        assertNull(new KnowledgeDocumentMapper().toResponse(null));
    }

    @Test
    void preservesLlmAndMiddlewareSuccessFailureFactories() {
        LlmResponse success = LlmResponse.success("Hello");
        assertTrue(success.isSuccess());
        assertEquals("Hello", success.getText());
        assertNull(success.getErrorMessage());

        LlmResponse failure = LlmResponse.failure("Provider unavailable");
        assertFalse(failure.isSuccess());
        assertEquals("Provider unavailable", failure.getErrorMessage());
        assertNull(failure.getText());

        MiddlewareResponse middlewareSuccess = MiddlewareResponse.success("req-1", "Reply", "openai");
        assertEquals("req-1", middlewareSuccess.getRequestId());
        assertEquals("success", middlewareSuccess.getStatus());
        assertEquals("Reply", middlewareSuccess.getResponse());
        assertEquals("openai", middlewareSuccess.getProviderUsed());
        assertTrue(middlewareSuccess.isShouldSendResponse());

        MiddlewareResponse middlewareError = MiddlewareResponse.error("req-2", "Timeout", "LLM_TIMEOUT");
        assertEquals("req-2", middlewareError.getRequestId());
        assertEquals("error", middlewareError.getStatus());
        assertEquals("Timeout", middlewareError.getErrorMessage());
        assertEquals("LLM_TIMEOUT", middlewareError.getErrorCode());
        assertTrue(middlewareError.isShouldSendResponse());
    }
}
