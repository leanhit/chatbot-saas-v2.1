package com.chatbot.core.penny.controller;

import com.chatbot.core.penny.kb.EmbeddingService;
import com.chatbot.core.penny.kb.KnowledgeArticle;
import com.chatbot.core.penny.kb.KnowledgeArticleRepository;
import com.chatbot.core.penny.kb.dto.KnowledgeArticleRequest;
import com.chatbot.core.penny.kb.dto.KnowledgeArticleResponse;
import com.chatbot.core.penny.kb.KnowledgeBaseSearchService;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ErrorCode;
import com.chatbot.core.kernel.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.chatbot.shared.dto.ApiResponse;

/**
 * KnowledgeBaseController — Admin REST API for managing knowledge base articles
 *
 * Provides CRUD operations for knowledge articles used in RAG pipeline.
 * Reads require active tenant membership; writes require the tenant owner or editor.
 */
@RestController
@RequestMapping("/api/penny/bots/{botId}/kb")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("isAuthenticated()")
public class KnowledgeBaseController {

    private final KnowledgeArticleRepository knowledgeArticleRepository;
    private final PennyBotRepository pennyBotRepository;
    private final EmbeddingService embeddingService;
    private final KnowledgeBaseSearchService knowledgeBaseSearchService;
    private final com.chatbot.core.penny.kb.mapper.KnowledgeArticleMapper knowledgeArticleMapper;
    private final TenantPermissionValidator permissionValidator;

    private Long resolveTenantId(UUID botId) {
        return SecurityUtils.getCurrentTenantId()
            .orElseThrow(() -> new IllegalStateException("Tenant ID not found in security context"));
    }

    private Long requireActiveMember(UUID botId) {
        Long tenantId = resolveTenantId(botId);
        String email = permissionValidator.getCurrentUserEmail();
        if (email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access knowledge base");
        }
        pennyBotRepository.findByIdAndTenantId(botId, tenantId)
            .orElseThrow(() -> new IllegalArgumentException("Bot not found for tenant"));
        return tenantId;
    }

    private Long requireOwnerOrEditor(UUID botId) {
        Long tenantId = resolveTenantId(botId);
        String email = permissionValidator.getCurrentUserEmail();
        if (email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can modify knowledge base");
        }
        pennyBotRepository.findByIdAndTenantId(botId, tenantId)
            .orElseThrow(() -> new IllegalArgumentException("Bot not found for tenant"));
        return tenantId;
    }

    /**
     * Create a new knowledge article
     * POST /api/penny/bots/{botId}/kb/articles
     */
    @PostMapping("/articles")
    public ResponseEntity<ApiResponse<KnowledgeArticleResponse>> createArticle(
            @PathVariable UUID botId,
            @Valid @RequestBody KnowledgeArticleRequest request) {
        
        log.info("📝 Creating knowledge article for bot: {}", botId);
        
        KnowledgeArticle article = toEntity(request);
        Long tenantId = requireOwnerOrEditor(botId);
        article.setBotId(botId);
        article.setTenantId(tenantId);
        article.setId(UUID.randomUUID()); // Generate new ID
        
        // Generate embedding if service is enabled
        if (embeddingService != null && embeddingService.isEnabled()) {
            try {
                String textToEmbed = article.getTitle() + " " + article.getContent();
                float[] embedding = embeddingService.generateEmbedding(textToEmbed);
                if (embedding != null) {
                    article.setEmbedding(embedding);
                    article.setEmbeddingModel(embeddingService.getEmbeddingModel());
                    log.debug("✅ Generated embedding for article");
                }
            } catch (Exception e) {
                log.warn("⚠️ Failed to generate embedding for article: {}", e.getMessage());
            }
        }
        
        KnowledgeArticle saved = knowledgeArticleRepository.save(article);
        log.info("✅ Created knowledge article: {}", saved.getId());
        
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(knowledgeArticleMapper.toResponse(saved)));
    }

    /**
     * Get all knowledge articles for a bot (paginated)
     * GET /api/penny/bots/{botId}/kb/articles?page=0&size=20
     */
    @GetMapping("/articles")
    public ResponseEntity<ApiResponse<Page<KnowledgeArticleResponse>>> getArticles(
            @PathVariable UUID botId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        
        log.debug("📚 Fetching knowledge articles for bot: {} (page: {}, size: {})", botId, page, size);
        
        Sort sort = sortDir.equalsIgnoreCase("asc")
            ? Sort.by(sortBy).ascending()
            : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);

        // Get tenant ID from security context and verify tenant membership + bot ownership
        Long tenantId = requireActiveMember(botId);
        
        Page<KnowledgeArticleResponse> articles = knowledgeArticleRepository
            .findByBotIdAndTenantIdAndIsActiveTrue(botId, tenantId, pageable)
            .map(knowledgeArticleMapper::toResponse);
        
        return ResponseEntity.ok(ApiResponse.success(articles));
    }

    /**
     * Get a specific knowledge article by ID
     * GET /api/penny/bots/{botId}/kb/articles/{id}
     */
    @GetMapping("/articles/{id}")
    public ResponseEntity<ApiResponse<KnowledgeArticleResponse>> getArticle(
            @PathVariable UUID botId,
            @PathVariable UUID id) {
        
        log.debug("📖 Fetching knowledge article: {} for bot: {}", id, botId);
        
        Long tenantId = requireActiveMember(botId);
        return knowledgeArticleRepository.findByIdAndBotIdAndTenantId(id, botId, tenantId)
            .map(article -> ResponseEntity.ok(ApiResponse.success(knowledgeArticleMapper.toResponse(article))))
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Update a knowledge article
     * PUT /api/penny/bots/{botId}/kb/articles/{id}
     */
    @PutMapping("/articles/{id}")
    public ResponseEntity<ApiResponse<KnowledgeArticleResponse>> updateArticle(
            @PathVariable UUID botId,
            @PathVariable UUID id,
            @Valid @RequestBody KnowledgeArticleRequest request) {
        
        log.info("✏️ Updating knowledge article: {} for bot: {}", id, botId);
        
        Long tenantId = requireOwnerOrEditor(botId);
        return knowledgeArticleRepository.findByIdAndBotIdAndTenantId(id, botId, tenantId)
            .map(existingArticle -> {
                // Update fields
                existingArticle.setTitle(request.title());
                existingArticle.setContent(request.content());
                existingArticle.setCategory(request.category());
                existingArticle.setTags(request.tags());
                existingArticle.setSourceUrl(request.sourceUrl());
                if (request.isActive() != null) {
                    existingArticle.setActive(request.isActive());
                }
                existingArticle.setPriority(request.priority());
                
                // Re-generate embedding if content changed
                if (embeddingService != null && embeddingService.isEnabled()) {
                    try {
                        String textToEmbed = existingArticle.getTitle() + " " + existingArticle.getContent();
                        float[] embedding = embeddingService.generateEmbedding(textToEmbed);
                        if (embedding != null) {
                            existingArticle.setEmbedding(embedding);
                            existingArticle.setEmbeddingModel(embeddingService.getEmbeddingModel());
                            log.debug("✅ Re-generated embedding for updated article");
                        }
                    } catch (Exception e) {
                        log.warn("⚠️ Failed to re-generate embedding: {}", e.getMessage());
                    }
                }
                
                KnowledgeArticle saved = knowledgeArticleRepository.save(existingArticle);
                log.info("✅ Updated knowledge article: {}", saved.getId());
                return ResponseEntity.ok(ApiResponse.success(knowledgeArticleMapper.toResponse(saved)));
            })
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Delete a knowledge article
     * DELETE /api/penny/bots/{botId}/kb/articles/{id}
     */
    @DeleteMapping("/articles/{id}")
    public ResponseEntity<Void> deleteArticle(
            @PathVariable UUID botId,
            @PathVariable UUID id) {
        
        log.info("🗑️ Deleting knowledge article: {} for bot: {}", id, botId);
        
        Long tenantId = requireOwnerOrEditor(botId);
        return knowledgeArticleRepository.findByIdAndBotIdAndTenantId(id, botId, tenantId)
            .map(article -> {
                knowledgeArticleRepository.deleteById(id);
                log.info("✅ Deleted knowledge article: {}", id);
                return ResponseEntity.noContent().<Void>build();
            })
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Import multiple knowledge articles in bulk
     * POST /api/penny/bots/{botId}/kb/import
     */
    @PostMapping("/import")
    public ResponseEntity<ApiResponse<Map<String, Object>>> importArticles(
            @PathVariable UUID botId,
            @Valid @RequestBody List<@Valid KnowledgeArticleRequest> articles) {
        
        log.info("📥 Importing {} knowledge articles for bot: {}", articles.size(), botId);

        Long tenantId = requireOwnerOrEditor(botId);
        int successCount = 0;
        int failureCount = 0;
        
        for (KnowledgeArticleRequest request : articles) {
            try {
                KnowledgeArticle article = toEntity(request);
                article.setBotId(botId);
                article.setTenantId(tenantId);
                article.setId(UUID.randomUUID());
                
                // Generate embedding
                if (embeddingService != null && embeddingService.isEnabled()) {
                    String textToEmbed = article.getTitle() + " " + article.getContent();
                    float[] embedding = embeddingService.generateEmbedding(textToEmbed);
                    if (embedding != null) {
                        article.setEmbedding(embedding);
                        article.setEmbeddingModel(embeddingService.getEmbeddingModel());
                    }
                }
                
                knowledgeArticleRepository.save(article);
                successCount++;
            } catch (Exception e) {
                log.error("❌ Failed to import article: {}", e.getMessage());
                failureCount++;
            }
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("total", articles.size());
        result.put("success", successCount);
        result.put("failed", failureCount);
        
        log.info("✅ Import completed: {} success, {} failed", successCount, failureCount);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Re-generate embedding for a specific article
     * POST /api/penny/bots/{botId}/kb/articles/{id}/reembed
     */
    @PostMapping("/articles/{id}/reembed")
    public ResponseEntity<ApiResponse<KnowledgeArticleResponse>> reembedArticle(
            @PathVariable UUID botId,
            @PathVariable UUID id) {
        
        log.info("🔄 Re-generating embedding for article: {} for bot: {}", id, botId);
        
        if (embeddingService == null || !embeddingService.isEnabled()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
        
        Long tenantId = requireOwnerOrEditor(botId);
        return knowledgeArticleRepository.findByIdAndBotIdAndTenantId(id, botId, tenantId)
            .map(article -> {
                try {
                    String textToEmbed = article.getTitle() + " " + article.getContent();
                    float[] embedding = embeddingService.generateEmbedding(textToEmbed);
                    if (embedding != null) {
                        article.setEmbedding(embedding);
                        article.setEmbeddingModel(embeddingService.getEmbeddingModel());
                        KnowledgeArticle saved = knowledgeArticleRepository.save(article);
                        log.info("✅ Re-generated embedding for article: {}", id);
                        return ResponseEntity.ok(ApiResponse.success(knowledgeArticleMapper.toResponse(saved)));
                    }
                    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).<ApiResponse<KnowledgeArticleResponse>>build();
                } catch (Exception e) {
                    log.error("❌ Failed to re-generate embedding: {}", e.getMessage());
                    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).<ApiResponse<KnowledgeArticleResponse>>build();
                }
            })
            .orElse(ResponseEntity.notFound().<ApiResponse<KnowledgeArticleResponse>>build());
    }

    /**
     * Test search endpoint (admin only)
     * GET /api/penny/bots/{botId}/kb/search?q=...
     */
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Map<String, Object>>> testSearch(
            @PathVariable UUID botId,
            @RequestParam String q) {
        
        log.debug("🔍 Testing KB search for bot: {} with query: {}", botId, q);

        if (knowledgeBaseSearchService == null || !knowledgeBaseSearchService.isEnabled()) {
            Map<String, Object> result = new HashMap<>();
            result.put("error", "Knowledge base search is not enabled");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error("Request failed", result));
        }

        Long tenantId = requireActiveMember(botId);
        List<KnowledgeArticle> articles = knowledgeBaseSearchService.search(botId, tenantId, q);
        
        Map<String, Object> result = new HashMap<>();
        result.put("query", q);
        result.put("count", articles.size());
        result.put("articles", articles.stream().map(knowledgeArticleMapper::toResponse).toList());
        
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Get statistics for knowledge base
     * GET /api/penny/bots/{botId}/kb/stats
     */
    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getStats(
            @PathVariable UUID botId) {
        
        log.debug("📊 Fetching KB stats for bot: {}", botId);

        Long tenantId = requireActiveMember(botId);
        long totalArticles = knowledgeArticleRepository.countByBotIdAndTenantIdAndIsActiveTrue(botId, tenantId);
        
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalArticles", totalArticles);
        stats.put("ragEnabled", knowledgeBaseSearchService != null && knowledgeBaseSearchService.isEnabled());
        stats.put("embeddingEnabled", embeddingService != null && embeddingService.isEnabled());
        
        if (embeddingService != null && embeddingService.isEnabled()) {
            stats.put("embeddingModel", embeddingService.getEmbeddingModel());
            stats.put("embeddingDimensions", embeddingService.getEmbeddingDimensions());
        }
        
        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    private KnowledgeArticle toEntity(KnowledgeArticleRequest r) {
        KnowledgeArticle article = new KnowledgeArticle();
        article.setTitle(r.title());
        article.setContent(r.content());
        article.setCategory(r.category());
        article.setTags(r.tags());
        article.setSourceUrl(r.sourceUrl());
        if (r.isActive() != null) {
            article.setActive(r.isActive());
        }
        article.setPriority(r.priority());
        return article;
    }
}
