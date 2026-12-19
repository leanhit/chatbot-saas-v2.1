package com.chatbot.core.penny.controller;

import com.chatbot.core.penny.dto.KnowledgeDocumentResponse;
import com.chatbot.core.penny.kb.KnowledgeChunkSearchService;
import com.chatbot.core.penny.model.PennyKnowledgeDocument;
import com.chatbot.core.penny.service.DocumentProcessingService;
import com.chatbot.core.penny.service.KnowledgeIndexRebuildService;
import com.chatbot.core.tenant.infra.TenantContext;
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

    private Long getTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not found. Please provide X-Tenant-Key header");
        }
        return tenantId;
    }

    /**
     * Upload and process a knowledge document
     * POST /api/v1/penny/knowledge-base/upload
     */
    @PostMapping("/upload")
    @PreAuthorize("hasAuthority('TENANT_ADMIN') or hasAuthority('BOT_OWNER')")
    public ResponseEntity<ApiResponse<UploadResponse>> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam("botId") UUID botId,
            @RequestParam("documentName") String documentName,
            @RequestParam(value = "uploadedBy", required = false) String uploadedBy) {

        Long tenantId = getTenantId();
        try {
            log.info("Upload request: document={}, bot={}, tenant={}", documentName, botId, tenantId);

            // Validate file type
            String fileName = file.getOriginalFilename();
            if (fileName == null || (!fileName.toLowerCase().endsWith(".pdf") 
                    && !fileName.toLowerCase().endsWith(".docx") 
                    && !fileName.toLowerCase().endsWith(".xlsx"))) {
                return ResponseEntity.badRequest().body(ApiResponse.error("Invalid file type. Only PDF, DOCX, and XLSX are supported."));
            }

            // Validate file size (max 50MB)
            if (file.getSize() > 50 * 1024 * 1024) {
                return ResponseEntity.badRequest().body(ApiResponse.error("File size exceeds 50MB limit."));
            }

            PennyKnowledgeDocument document = documentProcessingService.processDocument(
                file, botId, tenantId, documentName, uploadedBy);

            return ResponseEntity.ok(ApiResponse.success(new UploadResponse(
                document.getId(),
                document.getDocumentName(),
                document.getStatus(),
                document.getTotalPages(),
                document.getTotalChunks(),
                "Document uploaded and processed successfully"
            )));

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
    @PreAuthorize("hasAuthority('TENANT_ADMIN') or hasAuthority('BOT_OWNER')")
    public ResponseEntity<ApiResponse<List<KnowledgeDocumentResponse>>> getDocuments(
            @RequestParam UUID botId) {

        Long tenantId = getTenantId();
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
    @PreAuthorize("hasAuthority('TENANT_ADMIN') or hasAuthority('BOT_OWNER')")
    public ResponseEntity<ApiResponse<KnowledgeDocumentResponse>> getDocument(@PathVariable UUID documentId) {
        Long tenantId = getTenantId();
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
    @PreAuthorize("hasAuthority('TENANT_ADMIN') or hasAuthority('BOT_OWNER')")
    public ResponseEntity<ApiResponse<SuccessResponse>> deleteDocument(@PathVariable UUID documentId) {
        Long tenantId = getTenantId();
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
    @PreAuthorize("hasAuthority('TENANT_ADMIN') or hasAuthority('BOT_OWNER')")
    public ResponseEntity<ApiResponse<SuccessResponse>> deleteDocumentsByBot(@PathVariable UUID botId) {
        Long tenantId = getTenantId();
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
    @PreAuthorize("hasAuthority('TENANT_ADMIN') or hasAuthority('BOT_OWNER')")
    public ResponseEntity<ApiResponse<UploadResponse>> reprocessDocument(
            @PathVariable UUID documentId,
            @RequestParam("file") MultipartFile file) {

        Long tenantId = getTenantId();
        try {
            PennyKnowledgeDocument document = documentProcessingService.reprocessDocument(documentId, file, tenantId);
            return ResponseEntity.ok(ApiResponse.success(new UploadResponse(
                document.getId(),
                document.getDocumentName(),
                document.getStatus(),
                document.getTotalPages(),
                document.getTotalChunks(),
                "Document reprocessed successfully"
            )));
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
    @PreAuthorize("hasAuthority('TENANT_ADMIN') or hasAuthority('BOT_OWNER')")
    public ResponseEntity<ApiResponse<List<KnowledgeChunkSearchService.ChunkSource>>> searchChunks(
            @RequestParam UUID botId,
            @RequestParam String q) {
        Long tenantId = getTenantId();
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
    @PreAuthorize("hasAuthority('TENANT_ADMIN') or hasAuthority('BOT_OWNER')")
    public ResponseEntity<ApiResponse<KnowledgeIndexRebuildService.RebuildResult>> rebuildEmbeddings(
            @RequestParam UUID botId) {
        Long tenantId = getTenantId();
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
    @PreAuthorize("hasAuthority('TENANT_ADMIN') or hasAuthority('BOT_OWNER')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> missingEmbeddings(
            @RequestParam UUID botId) {
        Long tenantId = getTenantId();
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
