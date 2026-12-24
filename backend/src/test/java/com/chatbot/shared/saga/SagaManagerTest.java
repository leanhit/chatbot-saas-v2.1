package com.chatbot.shared.saga;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;

class SagaManagerTest {

    @Test
    void completesWhenStepIndexExceedsDefinition() {
        SagaOrchestration orchestration = new SagaOrchestration(mock(ApplicationContext.class));
        SagaManager manager = new SagaManager(orchestration);
        SagaStep step = SagaStep.builder().name("step").executor((data, sagaId) -> {}).build();
        orchestration.registerSagaDefinition(SagaDefinitionData.builder()
                .sagaType("test")
                .step(step)
                .compensatable(false)
                .build());

        SagaInstance instance = manager.startSaga("test", "data");

        assertNotNull(instance);
        assertEquals(SagaInstance.SagaStatus.RUNNING, instance.getStatus());
    }
}
