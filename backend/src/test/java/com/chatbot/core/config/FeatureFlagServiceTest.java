package com.chatbot.core.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FeatureFlagServiceTest {

    @Test
    void flagsDefaultToSafeDisabledValues() {
        FeatureFlagService flags = new FeatureFlagService(false, false, false, false, true);

        assertFalse(flags.isInstagramEnabled());
        assertFalse(flags.isZaloEnabled());
        assertFalse(flags.isAiAutoSendEnabled());
        assertFalse(flags.isMarketplaceEnabled());
        assertTrue(flags.isCrmKanbanEnabled());
    }
}
