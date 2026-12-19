package com.chatbot.core.penny.service;

import com.chatbot.core.penny.kb.EmbeddingService;
import com.chatbot.core.penny.model.PennyKnowledgeChunk;
import com.chatbot.core.penny.repository.PennyKnowledgeChunkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * KnowledgeIndexRebuildService — rebuild embedding index (Epic 3.1).
 *
 * Idempotent: chỉ xử lý các chunk có embedding IS NULL; chạy lại nhiều lần
 * không tạo duplicate hay ghi đè embedding đã có. Tenant-scoped qua botId+tenantId.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KnowledgeIndexRebuildService {

    private final PennyKnowledgeChunkRepository chunkRepository;
    private final EmbeddingService embeddingService;

    public record RebuildResult(int scanned, int reembedded, int failed, boolean embeddingEnabled) {}

    /**
     * Re-embed tất cả chunk thiếu embedding của bot trong tenant.
     * Trả về số liệu để audit/monitor.
     */
    public RebuildResult rebuildMissingEmbeddings(UUID botId, Long tenantId) {
        if (!embeddingService.isEnabled()) {
            log.warn("⚠️ Rebuild skipped: EmbeddingService disabled (bot={}, tenant={})", botId, tenantId);
            return new RebuildResult(0, 0, 0, false);
        }

        List<PennyKnowledgeChunk> missing = chunkRepository
                .findByBotIdAndTenantIdAndEmbeddingIsNull(botId, tenantId);
        int reembedded = 0;
        int failed = 0;

        for (PennyKnowledgeChunk chunk : missing) {
            try {
                float[] embedding = embeddingService.generateEmbedding(chunk.getChunkText());
                if (embedding != null) {
                    chunk.setEmbedding(floatArrayToString(embedding));
                    chunk.setEmbeddingModel(embeddingService.getEmbeddingModel());
                    chunkRepository.save(chunk);
                    reembedded++;
                } else {
                    failed++;
                }
            } catch (Exception e) {
                failed++;
                log.warn("⚠️ Re-embed failed for chunk {} (doc {}): {}",
                        chunk.getId(), chunk.getDocumentId(), e.getMessage());
            }
        }

        log.info("🔁 Rebuild embeddings bot={} tenant={}: scanned={}, reembedded={}, failed={}",
                botId, tenantId, missing.size(), reembedded, failed);
        return new RebuildResult(missing.size(), reembedded, failed, true);
    }

    /** Số chunk đang thiếu embedding (metric/preview). */
    public long countMissingEmbeddings(UUID botId, Long tenantId) {
        return chunkRepository.countMissingEmbedding(botId, tenantId);
    }

    private String floatArrayToString(float[] array) {
        if (array == null || array.length == 0) return null;
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < array.length; i++) {
            sb.append(array[i]);
            if (i < array.length - 1) sb.append(",");
        }
        return sb.append("]").toString();
    }
}
