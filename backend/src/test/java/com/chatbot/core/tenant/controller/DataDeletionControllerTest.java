package com.chatbot.core.tenant.controller;

import com.chatbot.core.tenant.dto.DataDeletionRequestResponse;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.mapper.DataDeletionRequestMapper;
import com.chatbot.core.tenant.model.DataDeletionRequest;
import com.chatbot.core.tenant.service.DataDeletionService;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataDeletionControllerTest {

    @Test
    void processUsesCurrentTenantId() {
        DataDeletionService service = mock(DataDeletionService.class);
        DataDeletionRequestMapper mapper = mock(DataDeletionRequestMapper.class);
        DataDeletionController controller = new DataDeletionController(
                service, mapper, mock(TenantAccessGuard.class),
                mock(TenantPermissionValidator.class));
        DataDeletionRequest request = DataDeletionRequest.builder()
                .id(55L)
                .status(DataDeletionRequest.Status.COMPLETED)
                .build();
        DataDeletionRequestResponse response = DataDeletionRequestResponse.builder()
                .id(55L)
                .build();
        when(service.processRequest(55L, 7L, "admin@example.test")).thenReturn(request);
        when(mapper.toResponse(request)).thenReturn(response);

        TenantContext.setTenantId(7L);
        try {
            controller.process(55L, User.withUsername("admin@example.test")
                    .password("unused")
                    .roles("ADMIN")
                    .build());

            verify(service).processRequest(55L, 7L, "admin@example.test");
        } finally {
            TenantContext.clear();
        }
    }
}
