package com.chatbot.core.penny.kb;

import com.chatbot.core.penny.model.PennyKnowledgeChunk;
import com.chatbot.core.penny.model.PennyKnowledgeDocument;
import com.chatbot.core.penny.repository.PennyKnowledgeChunkRepository;
import com.chatbot.core.penny.repository.PennyKnowledgeDocumentRepository;
import com.chatbot.core.penny.port.KnowledgeContextPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * KnowledgeChunkSearchService — RAG search service for retrieving relevant document chunks
 *
 * Performs vector similarity search using pgvector HNSW index for document chunks.
 * Formats retrieved chunks as context snippets for LLM prompt injection.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KnowledgeChunkSearchService implements KnowledgeContextPort {

    @Value("${penny.rag.top-k:3}")
    private int topK;

    @Value("${penny.rag.similarity-threshold:0.72}")
    private double similarityThreshold;

    @Value("${penny.rag.max-context-tokens:1500}")
    private int maxContextTokens;

    private final PennyKnowledgeChunkRepository chunkRepository;
    private final PennyKnowledgeDocumentRepository documentRepository;
    private final EmbeddingService embeddingService;
    private final ObjectProvider<MeterRegistry> meterRegistryProvider;

    /**
     * Search for relevant document chunks based on query text
     * 
     * @param botId UUID of the bot
     * @param tenantId Tenant ID for multi-tenant isolation
     * @param queryText User query to search for
     * @return List of relevant chunks sorted by similarity
     */
    public List<PennyKnowledgeChunk> search(UUID botId, Long tenantId, String queryText) {
        if (!embeddingService.isEnabled()) {
            log.warn("⚠️ EmbeddingService is disabled, cannot perform vector search on chunks");
            return List.of();
        }

        try {
            // Generate embedding for query
            float[] queryEmbedding = embeddingService.generateEmbedding(queryText);
            if (queryEmbedding == null) {
                log.warn("⚠️ Failed to generate embedding for query");
                return List.of();
            }

            // Convert float[] to string format for pgvector
            String embeddingString = floatArrayToString(queryEmbedding);

            // Perform vector similarity search with threshold
            List<PennyKnowledgeChunk> chunks = chunkRepository.findSimilarByVectorWithThreshold(
                botId, tenantId, embeddingString, similarityThreshold, topK);

            log.info("🔍 Vector search returned {} chunks for bot {} (threshold: {})", 
                chunks.size(), botId, similarityThreshold);
            if (chunks.isEmpty()) {
                safeIncrement("penny.rag.no_result");
            }
            return chunks;

        } catch (Exception e) {
            log.error("❌ Error in vector search for chunks: {}", e.getMessage(), e);
            return List.of();
        }
    }

    /**
     * Search without similarity threshold (returns top-K regardless of score)
     */
    public List<PennyKnowledgeChunk> searchWithoutThreshold(UUID botId, Long tenantId, String queryText) {
        if (!embeddingService.isEnabled()) {
            log.warn("⚠️ EmbeddingService is disabled");
            return List.of();
        }

        try {
            float[] queryEmbedding = embeddingService.generateEmbedding(queryText);
            if (queryEmbedding == null) {
                return List.of();
            }

            String embeddingString = floatArrayToString(queryEmbedding);
            List<PennyKnowledgeChunk> chunks = chunkRepository.findSimilarByVector(
                botId, tenantId, embeddingString, topK);

            log.info("🔍 Vector search (no threshold) returned {} chunks for bot {}", chunks.size(), botId);
            return chunks;

        } catch (Exception e) {
            log.error("❌ Error in vector search: {}", e.getMessage(), e);
            return List.of();
        }
    }

    /**
     * Search và trả về chunks kèm source (document name, page, chunk index)
     * để UI hiển thị citation. Tenant-scoped qua botId+tenantId trong query.
     */
    public List<ChunkSource> searchWithSources(UUID botId, Long tenantId, String queryText) {
        List<PennyKnowledgeChunk> chunks = search(botId, tenantId, queryText);
        Map<UUID, String> docNames = documentNames(chunks);
        return chunks.stream()
                .map(c -> new ChunkSource(
                        c.getDocumentId(),
                        docNames.getOrDefault(c.getDocumentId(), "document"),
                        c.getChunkIndex(),
                        c.getPageNumber(),
                        c.getSheetName(),
                        preview(c.getChunkText())))
                .collect(Collectors.toList());
    }

    /** Source/citation info cho một chunk được retrieve. */
    public record ChunkSource(UUID documentId, String documentName, Integer chunkIndex,
                              Integer pageNumber, String sheetName, String textPreview) {}

    private String preview(String text) {
        if (text == null) return "";
        String t = text.replaceAll("\\s+", " ").trim();
        return t.length() > 300 ? t.substring(0, 300) + "…" : t;
    }

    private Map<UUID, String> documentNames(List<PennyKnowledgeChunk> chunks) {
        List<UUID> ids = chunks.stream().map(PennyKnowledgeChunk::getDocumentId).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        return documentRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(PennyKnowledgeDocument::getId, PennyKnowledgeDocument::getDocumentName, (a, b) -> a));
    }

    /**
     * Format retrieved chunks as context snippets for LLM prompt
     * 
     * @param chunks List of chunks to format
     * @return Formatted context string
     */
    public String formatContextForPrompt(List<PennyKnowledgeChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return "";
        }

        Map<UUID, String> docNames = documentNames(chunks);
        StringBuilder context = new StringBuilder();
        int totalTokens = 0;

        for (PennyKnowledgeChunk chunk : chunks) {
            String snippet = chunkToContextSnippet(chunk, docNames.get(chunk.getDocumentId()));
            // Prefer the token count recorded at chunk time; fall back to a
            // conservative estimate (~3.5 chars/token for mixed vi/en text).
            int chunkTokens = chunk.getChunkTokens() != null && chunk.getChunkTokens() > 0
                ? chunk.getChunkTokens()
                : (int) Math.ceil(snippet.length() / 3.5);
            if (totalTokens + chunkTokens > maxContextTokens) {
                log.debug("Context truncated at {} tokens to stay within limit {}", totalTokens, maxContextTokens);
                break;
            }
            context.append(snippet).append("\n\n---\n\n");
            totalTokens += chunkTokens;
        }

        return context.toString();
    }

    /**
     * Search and format context in one call
     * 
     * @param botId UUID of the bot
     * @param tenantId Tenant ID
     * @param queryText User query
     * @return Formatted context string ready for LLM prompt
     */
    public String searchAndFormatContext(UUID botId, Long tenantId, String queryText) {
        List<PennyKnowledgeChunk> chunks = search(botId, tenantId, queryText);
        return formatContextForPrompt(chunks);
    }

    /**
     * Convert chunk to context snippet format
     */
    private String chunkToContextSnippet(PennyKnowledgeChunk chunk, String documentName) {
        StringBuilder sb = new StringBuilder();
        sb.append("[Document: ").append(documentName != null ? documentName : "unknown")
          .append(" — Chunk #").append(chunk.getChunkIndex()).append("]");
        
        if (chunk.getPageNumber() != null) {
            sb.append(" (Page ").append(chunk.getPageNumber()).append(")");
        }
        if (chunk.getSheetName() != null) {
            sb.append(" (Sheet: ").append(chunk.getSheetName()).append(")");
        }
        
        sb.append("\n").append(chunk.getChunkText());
        return sb.toString();
    }

    /**
     * Convert float array to string format for pgvector
     * Format: "[0.1,0.2,0.3,...]"
     */
    private String floatArrayToString(float[] array) {
        if (array == null || array.length == 0) {
            return "[]";
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < array.length; i++) {
            sb.append(array[i]);
            if (i < array.length - 1) {
                sb.append(",");
            }
        }
        sb.append("]");
        return sb.toString();
    }

    /**
     * Check if RAG search is enabled
     */
    public boolean isEnabled() {
        return embeddingService.isEnabled();
    }

    private void safeIncrement(String name, String... tags) {
        try {
            MeterRegistry registry = meterRegistryProvider != null ? meterRegistryProvider.getIfAvailable() : null;
            if (registry != null) {
                registry.counter(name, tags).increment();
            }
        } catch (Exception ignored) {
            // metrics must never break search
        }
    }

    /**
     * Get current top-K setting
     */
    public int getTopK() {
        return topK;
    }

    /**
     * Get current similarity threshold
     */
    public double getSimilarityThreshold() {
        return similarityThreshold;
    }
}
