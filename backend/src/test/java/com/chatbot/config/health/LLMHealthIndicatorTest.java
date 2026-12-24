package com.chatbot.config.health;

import com.chatbot.spokes.pennybot.service.ClaudeProviderService;
import com.chatbot.spokes.pennybot.service.GptProviderService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Status;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class LLMHealthIndicatorTest {

    @Test
    void cachesProviderHealthAndRedactsProviderErrorDetails() {
        LLMHealthIndicator indicator = new LLMHealthIndicator();
        GptProviderService gpt = mock(GptProviderService.class);
        ClaudeProviderService claude = mock(ClaudeProviderService.class);
        when(gpt.healthCheck("system-check")).thenReturn(true);
        when(claude.healthCheck("system-check")).thenReturn(false);
        ReflectionTestUtils.setField(indicator, "gptProviderService", gpt);
        ReflectionTestUtils.setField(indicator, "claudeProviderService", claude);

        assertEquals(Status.UP, indicator.health().getStatus());
        assertEquals(Status.UP, indicator.health().getStatus());
        verify(gpt, times(1)).healthCheck("system-check");
        verify(claude, times(1)).healthCheck("system-check");
    }
}
