package com.chatbot.core.tenant.service;

import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.customer.repository.FeedbackRepository;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.model.TenantStatus;
import com.chatbot.core.tenant.port.TenantMessageDataPort;
import com.chatbot.core.tenant.port.TenantMessageDataPort.ConversationExportData;
import com.chatbot.core.tenant.port.TenantMessageDataPort.MessageExportData;
import com.chatbot.core.tenant.repository.TenantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for GDPR data export (no Spring context).
 */
@ExtendWith(MockitoExtension.class)
class DataExportServiceTest {

    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private TenantMessageDataPort tenantMessageDataPort;
    @Mock
    private CustomerProfileRepository customerProfileRepository;
    @Mock
    private FeedbackRepository feedbackRepository;

    @InjectMocks
    private DataExportService service;

    private Tenant activeTenant(Long id) {
        Tenant tenant = new Tenant();
        tenant.setId(id);
        tenant.setTenantKey("key-" + id);
        tenant.setName("Test Tenant");
        tenant.setStatus(TenantStatus.ACTIVE);
        return tenant;
    }

    @Test
    void exportTenantDataThrowsWhenTenantNotFound() {
        when(tenantRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.exportTenantData(99L));
    }

    @Test
    void exportTenantDataProducesValidJson() {
        Tenant tenant = activeTenant(1L);
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenant));
        when(tenantMessageDataPort.findConversationsByTenantId(1L)).thenReturn(List.of());
        when(customerProfileRepository.findByTenantId(1L)).thenReturn(List.of());
        when(feedbackRepository.findByTenantId(1L)).thenReturn(List.of());

        String json = service.exportTenantData(1L);

        assertNotNull(json);
        assertTrue(json.contains("\"exportVersion\""));
        assertTrue(json.contains("\"tenant\""));
        assertTrue(json.contains("\"conversations\""));
        assertTrue(json.contains("\"customerProfiles\""));
        assertTrue(json.contains("\"feedback\""));
        assertTrue(json.contains("Test Tenant"));
    }

    @Test
    void exportTenantDataIncludesConversationsWithMessages() {
        Tenant tenant = activeTenant(2L);
        when(tenantRepository.findById(2L)).thenReturn(Optional.of(tenant));

        when(tenantMessageDataPort.findConversationsByTenantId(2L)).thenReturn(List.of(
                new ConversationExportData(10L, "user-1", "Alice", null, null, null, null, null, null)));
        when(tenantMessageDataPort.findMessagesByConversationIdsAndTenantId(List.of(10L), 2L))
                .thenReturn(List.of(new MessageExportData(100L, 10L, "user", "Hello", "TEXT", null)));

        when(customerProfileRepository.findByTenantId(2L)).thenReturn(List.of());
        when(feedbackRepository.findByTenantId(2L)).thenReturn(List.of());

        String json = service.exportTenantData(2L);

        assertTrue(json.contains("Alice"));
        assertTrue(json.contains("Hello"));
        assertTrue(json.contains("user-1"));
    }

    @Test
    void exportTenantDataTruncatesLargeConversationList() {
        Tenant tenant = activeTenant(3L);
        when(tenantRepository.findById(3L)).thenReturn(Optional.of(tenant));

        List<ConversationExportData> many = new java.util.ArrayList<>();
        for (int i = 0; i < 6000; i++) {
            many.add(new ConversationExportData((long) i, null, null, null, null, null,
                    null, null, null));
        }
        when(tenantMessageDataPort.findConversationsByTenantId(3L)).thenReturn(many);
        when(customerProfileRepository.findByTenantId(3L)).thenReturn(List.of());
        when(feedbackRepository.findByTenantId(3L)).thenReturn(List.of());

        String json = service.exportTenantData(3L);

        assertNotNull(json);
        // Should not throw OOM; truncation logged
        verify(tenantMessageDataPort).findConversationsByTenantId(3L);
        assertTrue(json.contains("\"truncated\" : true"));
    }
}
