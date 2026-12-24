package com.chatbot.core.tenant.controller;

import com.chatbot.core.tenant.dto.CreateDataDeletionRequest;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.mapper.DataDeletionRequestMapper;
import com.chatbot.core.tenant.model.DataDeletionRequest;
import com.chatbot.core.tenant.service.DataDeletionService;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class DataDeletionControllerRequestTest {

    @Test
    void createUsesTypedReasonAndDefaultsNullToEmpty() {
        DataDeletionService service = mock(DataDeletionService.class);
        DataDeletionController controller = new DataDeletionController(
                service, mock(DataDeletionRequestMapper.class),
                mock(TenantAccessGuard.class), mock(TenantPermissionValidator.class));
        UserDetails user = User.withUsername("admin@example.test").password("unused").roles("ADMIN").build();

        TenantContext.setTenantId(7L);
        TenantContext.setCurrentTenant("tenant-key");
        try {
            controller.create(user, new CreateDataDeletionRequest("requested by customer"));
            controller.create(user, new CreateDataDeletionRequest(null));

            verify(service).createRequest(7L, "tenant-key", "admin@example.test", "requested by customer");
            verify(service).createRequest(7L, "tenant-key", "admin@example.test", "");
        } finally {
            TenantContext.clear();
        }
    }
}
