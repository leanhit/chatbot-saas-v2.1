package com.chatbot.core.penny.controller;

import com.chatbot.core.penny.dto.KnowledgeDocumentResponse;
import com.chatbot.core.penny.kb.KnowledgeChunkSearchService;
import com.chatbot.core.penny.model.PennyKnowledgeDocument;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.penny.service.DocumentProcessingService;
import com.chatbot.core.penny.service.KnowledgeIndexRebuildService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.shared.storage.UploadSafetyValidator;

/**
 * KnowledgeDocumentController — REST API for knowledge document management
 *
 * Provides endpoints for uploading, managing, and deleting knowledge documents
 * for RAG (Retrieval Augmented Generation).
 */
@RestController
@RequestMapping({"/api/penny/knowledge-base", "/api/v1/penny/knowledge-base"})
@RequiredArgsConstructor
@Slf4j
public class KnowledgeDocumentController {

    private final DocumentProcessingService documentProcessingService;
    private final KnowledgeChunkSearchService knowledgeChunkSearchService;
    private final KnowledgeIndexRebuildService knowledgeIndexRebuildService;
    private final com.chatbot.core.penny.mapper.KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final UploadSafetyValidator uploadSafetyValidator;
    private final PennyBotRepository pennyBotRepository;
    private final TenantPermissionValidator permissionValidator;

    private Long getTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not found. Please provide X-Tenant-Key header");
        }
        return tenantId;
    }

    private Long requireActiveMember(UUID botId) {
        Long tenantId = getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access knowledge documents");
        }
        if (botId != null) {
            validateBotBelongsToTenant(botId, tenantId);
        }
        return tenantId;
    }

    private Long requireOwnerOrEditor(UUID botId) {
        Long tenantId = getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can modify knowledge documents");
        }
        if (botId != null) {
            validateBotBelongsToTenant(botId, tenantId);
        }
        return tenantId;
    }

    private void validateBotBelongsToTenant(UUID botId, Long tenantId) {
        pennyBotRepository.findByIdAndTenantId(botId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Bot not found for tenant"));
    }

    /**
     * Upload and process a knowledge document
     * POST /api/v1/penny/knowledge-base/upload
     */
    @PostMapping("/upload")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UploadResponse>> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam("botId") UUID botId,
            @RequestParam("documentName") String documentName,
            @RequestParam(value = "uploadedBy", required = false) String uploadedBy) {

        Long tenantId = requireOwnerOrEditor(botId);
        String authenticatedUploader = permissionValidator.getCurrentUserEmail();
        try {
            log.info("Upload request: document={}, bot={}, tenant={}", documentName, botId, tenantId);

            uploadSafetyValidator.validateDocument(file, 50L * 1024 * 1024);

            PennyKnowledgeDocument document = documentProcessingService.processDocument(
                file, botId, tenantId, documentName, authenticatedUploader);

            return ResponseEntity.ok(ApiResponse.success(new UploadResponse(
                document.getId(),
                document.getDocumentName(),
                document.getStatus(),
                document.getTotalPages(),
                document.getTotalChunks(),
                "Document uploaded and processed successfully"
            )));

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Error uploading document: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to process document"));
        }
    }

    /**
     * Get all documents for a bot
     * GET /api/v1/penny/knowledge-base/documents?botId={botId}&tenantId={tenantId}
     */
    @GetMapping("/documents")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<KnowledgeDocumentResponse>>> getDocuments(
            @RequestParam UUID botId) {

        Long tenantId = requireActiveMember(botId);
        try {
            List<KnowledgeDocumentResponse> documents = documentProcessingService
                .getDocumentsByBotAndTenant(botId, tenantId).stream()
                .map(knowledgeDocumentMapper::toResponse).toList();
            return ResponseEntity.ok(ApiResponse.success(documents));
        } catch (Exception e) {
            log.error("Error fetching documents: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to fetch documents"));
        }
    }

    /**
     * Get a specific document by ID
     * GET /api/v1/penny/knowledge-base/documents/{documentId}
     */
    @GetMapping("/documents/{documentId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<KnowledgeDocumentResponse>> getDocument(@PathVariable UUID documentId) {
        Long tenantId = requireActiveMember(null);
        try {
            PennyKnowledgeDocument document = documentProcessingService.getDocument(documentId, tenantId);
            if (document == null) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok(ApiResponse.success(knowledgeDocumentMapper.toResponse(document)));
        } catch (Exception e) {
            log.error("Error fetching document: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to fetch document"));
        }
    }

    /**
     * Delete a document
     * DELETE /api/v1/penny/knowledge-base/documents/{documentId}
     */
    @DeleteMapping("/documents/{documentId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SuccessResponse>> deleteDocument(@PathVariable UUID documentId) {
        Long tenantId = requireOwnerOrEditor(null);
        try {
            documentProcessingService.deleteDocument(documentId, tenantId);
            return ResponseEntity.ok(ApiResponse.success(new SuccessResponse("Document deleted successfully")));
        } catch (Exception e) {
            log.error("Error deleting document: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to delete document"));
        }
    }

    /**
     * Delete all documents for a bot
     * DELETE /api/v1/penny/knowledge-base/documents/bot/{botId}
     */
    @DeleteMapping("/documents/bot/{botId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SuccessResponse>> deleteDocumentsByBot(@PathVariable UUID botId) {
        Long tenantId = requireOwnerOrEditor(botId);
        try {
            documentProcessingService.deleteDocumentsByBot(botId, tenantId);
            return ResponseEntity.ok(ApiResponse.success(new SuccessResponse("All documents for bot deleted successfully")));
        } catch (Exception e) {
            log.error("Error deleting documents for bot: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to delete documents"));
        }
    }

    /**
     * Re-process a document
     * POST /api/v1/penny/knowledge-base/documents/{documentId}/reprocess
     */
    @PostMapping("/documents/{documentId}/reprocess")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UploadResponse>> reprocessDocument(
            @PathVariable UUID documentId,
            @RequestParam("file") MultipartFile file) {

        Long tenantId = requireOwnerOrEditor(null);
        try {
            uploadSafetyValidator.validateDocument(file, 50L * 1024 * 1024);
            PennyKnowledgeDocument document = documentProcessingService.reprocessDocument(documentId, file, tenantId);
            return ResponseEntity.ok(ApiResponse.success(new UploadResponse(
                document.getId(),
                document.getDocumentName(),
                document.getStatus(),
                document.getTotalPages(),
                document.getTotalChunks(),
                "Document reprocessed successfully"
            )));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Error reprocessing document: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to reprocess document"));
        }
    }

    /**
     * Test RAG search — trả về chunks kèm citation (document name, page, chunk index).
     * GET /api/v1/penny/knowledge-base/search?botId={botId}&q={query}
     */
    @GetMapping("/search")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<KnowledgeChunkSearchService.ChunkSource>>> searchChunks(
            @RequestParam UUID botId,
            @RequestParam String q) {
        Long tenantId = requireActiveMember(botId);
        try {
            List<KnowledgeChunkSearchService.ChunkSource> results =
                    knowledgeChunkSearchService.searchWithSources(botId, tenantId, q);
            return ResponseEntity.ok(ApiResponse.success(results));
        } catch (Exception e) {
            log.error("Error searching chunks: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to search knowledge base"));
        }
    }

    /**
     * Rebuild embedding index — idempotent: chỉ re-embed chunks thiếu embedding.
     * POST /api/v1/penny/knowledge-base/rebuild-embeddings?botId={botId}
     */
    @PostMapping("/rebuild-embeddings")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<KnowledgeIndexRebuildService.RebuildResult>> rebuildEmbeddings(
            @RequestParam UUID botId) {
        Long tenantId = requireOwnerOrEditor(botId);
        try {
            KnowledgeIndexRebuildService.RebuildResult result =
                    knowledgeIndexRebuildService.rebuildMissingEmbeddings(botId, tenantId);
            return ResponseEntity.ok(ApiResponse.success(result));
        } catch (Exception e) {
            log.error("Error rebuilding embeddings: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to rebuild embeddings"));
        }
    }

    /**
     * Số chunks đang thiếu embedding (preview trước khi rebuild).
     * GET /api/v1/penny/knowledge-base/missing-embeddings?botId={botId}
     */
    @GetMapping("/missing-embeddings")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> missingEmbeddings(
            @RequestParam UUID botId) {
        Long tenantId = requireActiveMember(botId);
        long missing = knowledgeIndexRebuildService.countMissingEmbeddings(botId, tenantId);
        return ResponseEntity.ok(ApiResponse.success(Map.of("missingEmbeddings", missing)));
    }

    // Response DTOs

    public record SuccessResponse(String message) {}
    public record UploadResponse(
        UUID documentId,
        String documentName,
        String status,
        Integer totalPages,
        Integer totalChunks,
        String message
    ) {}
}
