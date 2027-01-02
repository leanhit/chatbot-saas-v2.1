package com.chatbot.core.tenant.adapter;

import com.chatbot.core.penny.repository.PennyBotRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PennyChatbotCountAdapterTest {

    @Test
    void returnsActiveChatbotCountForTenant() {
        PennyBotRepository repository = mock(PennyBotRepository.class);
        PennyChatbotCountAdapter adapter = new PennyChatbotCountAdapter(repository);
        when(repository.countByTenantIdAndIsActiveTrue(4L)).thenReturn(3L);

        assertEquals(3L, adapter.countActiveChatbots(4L));
    }
}
