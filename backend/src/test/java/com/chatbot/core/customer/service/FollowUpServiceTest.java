package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.CreateFollowUpRequest;
import com.chatbot.core.customer.dto.UpdateFollowUpRequest;
import com.chatbot.core.customer.mapper.FollowUpMapper;
import com.chatbot.core.customer.model.CustomerProfile;
import com.chatbot.core.customer.model.FollowUp;
import com.chatbot.core.customer.model.FollowUpStatus;
import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.customer.repository.FollowUpRepository;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FollowUpServiceTest {

    @Mock FollowUpRepository followUpRepository;
    @Mock CustomerProfileRepository profileRepository;
    @Mock AgentRepository agentRepository;
    @Mock TenantAuditLogService auditLogService;
    @Mock TenantPermissionValidator permissionValidator;

    private FollowUpService service;
    private final FollowUpMapper mapper = new FollowUpMapper();

    @BeforeEach
    void setUp() {
        service = new FollowUpService(followUpRepository, profileRepository, agentRepository,
                mapper, auditLogService, permissionValidator);
        lenient().when(permissionValidator.getCurrentUserEmail()).thenReturn("agent@x.com");
    }

    private CustomerProfile profile(Long id, Long tenantId) {
        CustomerProfile p = new CustomerProfile();
        p.setId(id);
        p.setTenantId(tenantId);
        p.setName("Customer " + id);
        return p;
    }

    private FollowUp followUp(Long id, Long tenantId, Long profileId) {
        FollowUp f = FollowUp.builder()
                .id(id)
                .customerProfileId(profileId)
                .title("Call back")
                .dueAt(LocalDateTime.now().plusDays(1))
                .status(FollowUpStatus.OPEN)
                .build();
        f.setTenantId(tenantId);
        return f;
    }

    @Test
    void createPersistsTenantScopedFollowUp() {
        CustomerProfile p = profile(10L, 1L);
        when(profileRepository.findByIdAndTenantId(10L, 1L)).thenReturn(Optional.of(p));
        when(followUpRepository.save(any(FollowUp.class))).thenAnswer(inv -> {
            FollowUp f = inv.getArgument(0);
            f.setId(99L);
            return f;
        });
        when(profileRepository.findAllById(anyList())).thenReturn(List.of(p));

        var dto = service.create(new CreateFollowUpRequest(10L, LocalDateTime.now().plusDays(1),
                "Gọi lại khách", "note", null), 1L);

        assertEquals(99L, dto.id());
        assertEquals("OPEN", dto.status());
        assertEquals("Customer 10", dto.customerName());
        verify(followUpRepository).save(argThat(f -> Long.valueOf(1L).equals(f.getTenantId())));
        verify(auditLogService).logActionAsync(eq(1L), anyString(), eq("FOLLOW_UP_CREATED"), anyString());
    }

    @Test
    void createRejectsProfileFromOtherTenant() {
        when(profileRepository.findByIdAndTenantId(10L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                service.create(new CreateFollowUpRequest(10L, LocalDateTime.now(), "t", null, null), 1L));
        verify(followUpRepository, never()).save(any());
    }

    @Test
    void createRejectsAgentFromOtherTenant() {
        CustomerProfile p = profile(10L, 1L);
        when(profileRepository.findByIdAndTenantId(10L, 1L)).thenReturn(Optional.of(p));
        when(agentRepository.findByIdAndTenantId(5L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                service.create(new CreateFollowUpRequest(10L, LocalDateTime.now(), "t", null, 5L), 1L));
        verify(followUpRepository, never()).save(any());
    }

    @Test
    void completeSetsStatusAndTimestamp() {
        FollowUp f = followUp(1L, 1L, 10L);
        when(followUpRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(f));
        when(followUpRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(profileRepository.findAllById(anyList())).thenReturn(List.of(profile(10L, 1L)));

        var dto = service.complete(1L, 1L);

        assertEquals("COMPLETED", dto.status());
        assertNotNull(dto.completedAt());
        assertEquals("agent@x.com", dto.completedBy());
    }

    @Test
    void completeRejectsNonOpenFollowUp() {
        FollowUp f = followUp(1L, 1L, 10L);
        f.setStatus(FollowUpStatus.COMPLETED);
        when(followUpRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(f));

        assertThrows(IllegalStateException.class, () -> service.complete(1L, 1L));
        verify(followUpRepository, never()).save(any());
    }

    @Test
    void updateRejectsCrossTenantAccess() {
        when(followUpRepository.findByIdAndTenantId(1L, 2L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                service.update(1L, new UpdateFollowUpRequest("x", null, null, null, null), 2L));
    }

    @Test
    void claimReminderReturnsTrueOnlyOnce() {
        when(followUpRepository.claimReminder(eq(1L), any())).thenReturn(1, 0);

        assertTrue(service.claimReminder(1L));
        assertFalse(service.claimReminder(1L));
        verify(followUpRepository, times(2)).claimReminder(eq(1L), any());
    }
}
