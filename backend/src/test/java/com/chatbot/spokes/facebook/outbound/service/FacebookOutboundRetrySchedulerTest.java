package com.chatbot.spokes.facebook.outbound.service;

import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FacebookOutboundRetrySchedulerTest {

    @Test
    void processesDueMessagesAndReconcilesStaleClaims() {
        FacebookOutboundService outboundService = mock(FacebookOutboundService.class);
        FacebookOutboundMessage due = FacebookOutboundMessage.builder()
                .id(java.util.UUID.randomUUID())
                .status(FacebookOutboundMessage.Status.PENDING)
                .build();
        when(outboundService.dueMessages(any())).thenReturn(List.of(due));
        when(outboundService.moveStaleProcessingToDlq(any())).thenReturn(1);
        when(outboundService.sendNow(due)).thenReturn(due);

        new FacebookOutboundRetryScheduler(outboundService).processDueMessages();

        verify(outboundService).moveStaleProcessingToDlq(any());
        verify(outboundService).dueMessages(any());
        verify(outboundService).sendNow(due);
    }
}
