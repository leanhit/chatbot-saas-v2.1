package com.chatbot.core.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class FeatureFlagService {

    private final boolean instagramEnabled;
    private final boolean zaloEnabled;
    private final boolean aiAutoSendEnabled;
    private final boolean marketplaceEnabled;
    private final boolean crmKanbanEnabled;

    public FeatureFlagService(
            @Value("${feature.instagram.enabled:false}") boolean instagramEnabled,
            @Value("${feature.zalo.enabled:false}") boolean zaloEnabled,
            @Value("${feature.ai.auto-send:false}") boolean aiAutoSendEnabled,
            @Value("${feature.marketplace.enabled:false}") boolean marketplaceEnabled,
            @Value("${feature.crm-kanban.enabled:true}") boolean crmKanbanEnabled) {
        this.instagramEnabled = instagramEnabled;
        this.zaloEnabled = zaloEnabled;
        this.aiAutoSendEnabled = aiAutoSendEnabled;
        this.marketplaceEnabled = marketplaceEnabled;
        this.crmKanbanEnabled = crmKanbanEnabled;
    }

    public boolean isInstagramEnabled() { return instagramEnabled; }
    public boolean isZaloEnabled() { return zaloEnabled; }
    public boolean isAiAutoSendEnabled() { return aiAutoSendEnabled; }
    public boolean isMarketplaceEnabled() { return marketplaceEnabled; }
    public boolean isCrmKanbanEnabled() { return crmKanbanEnabled; }
}
