package com.chatbot.core.penny.rules;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for ResponseTemplate entities
 */
@Repository
public interface ResponseTemplateRepository extends JpaRepository<ResponseTemplate, UUID> {

    Optional<ResponseTemplate> findByIdAndBotId(UUID id, UUID botId);

    /**
     * Find active templates by bot ID
     */
    List<ResponseTemplate> findByBotIdAndIsActiveTrueOrderByPriorityDesc(UUID botId);

    /**
     * Find templates by bot ID and intent
     */
    List<ResponseTemplate> findByBotIdAndIntentAndIsActiveTrueOrderByPriorityDesc(
            UUID botId, String intent);

    /**
     * Find templates by bot ID and language
     */
    List<ResponseTemplate> findByBotIdAndLanguageAndIsActiveTrueOrderByPriorityDesc(
            UUID botId, String language);

    /**
     * Find templates by bot ID, intent, and language
     */
    List<ResponseTemplate> findByBotIdAndIntentAndLanguageAndIsActiveTrueOrderByPriorityDesc(
            UUID botId, String intent, String language);

    /**
     * Find templates by creator
     */
    List<ResponseTemplate> findByCreatedByOrderByCreatedAtDesc(String createdBy);

    /**
     * Count active templates by bot ID
     */
    long countByBotIdAndIsActiveTrue(UUID botId);

    /**
     * Check if template name exists for bot
     */
    boolean existsByBotIdAndNameAndIsActiveTrue(UUID botId, String name);

    /**
     * Find most used templates
     */
    @Query("SELECT t FROM ResponseTemplate t WHERE t.botId = :botId AND t.isActive = true ORDER BY t.usageCount DESC")
    List<ResponseTemplate> findMostUsedTemplates(@Param("botId") UUID botId);

    /**
     * Soft delete template by setting isActive to false
     */
    @Query("UPDATE ResponseTemplate t SET t.isActive = false, t.updatedAt = CURRENT_TIMESTAMP WHERE t.id = :templateId")
    void softDeleteTemplate(@Param("templateId") UUID templateId);

    @Modifying
    @Query("UPDATE ResponseTemplate t SET t.isActive = false, t.updatedAt = CURRENT_TIMESTAMP " +
           "WHERE t.id = :templateId AND t.botId = :botId")
    int softDeleteTemplateForBot(@Param("templateId") UUID templateId, @Param("botId") UUID botId);

    /**
     * Search quick replies cho composer: filter theo category/language/scope,
     * match name/shortcut/templateText (case-insensitive).
     */
    @Query("SELECT t FROM ResponseTemplate t WHERE t.botId = :botId AND t.isActive = true " +
           "AND (:category IS NULL OR t.category = :category) " +
           "AND (:language IS NULL OR t.language = :language) " +
           "AND (:scope IS NULL OR t.scope = :scope) " +
           "AND (:query IS NULL OR LOWER(t.name) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "     OR LOWER(t.shortcut) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "     OR LOWER(t.templateText) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY t.priority DESC, t.usageCount DESC")
    List<ResponseTemplate> searchQuickReplies(@Param("botId") UUID botId,
                                              @Param("category") String category,
                                              @Param("language") String language,
                                              @Param("scope") String scope,
                                              @Param("query") String query);
}
