package com.chatbot.core.payment.service;

import com.chatbot.core.payment.transaction.dto.PaymentStatusResponse;
import com.chatbot.core.payment.transaction.service.PaymentSseService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PaymentSseServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void failedBroadcastCompletesAndRemovesTheEmitter() throws IOException {
        PaymentSseService service = new PaymentSseService();
        SseEmitter emitter = mock(SseEmitter.class);
        Map<String, List<SseEmitter>> emitters = (Map<String, List<SseEmitter>>)
            ReflectionTestUtils.getField(service, "emittersMap");
        emitters.put("REF-1", new CopyOnWriteArrayList<>(List.of(emitter)));
        IOException sendFailure = new IOException("client disconnected");
        doThrow(sendFailure).when(emitter).send(any(SseEmitter.SseEventBuilder.class));

        service.emitPaymentCompleted("REF-1", new PaymentStatusResponse());

        verify(emitter).completeWithError(sendFailure);
        assertFalse(emitters.containsKey("REF-1"));
    }
}
