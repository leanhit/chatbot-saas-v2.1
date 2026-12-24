package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.CreateCustomerProfileRequest;
import com.chatbot.core.customer.dto.UpdateCustomerProfileRequest;
import com.chatbot.core.customer.dto.UpdateCustomerStageRequest;
import com.chatbot.core.customer.mapper.CustomerProfileMapper;
import com.chatbot.core.customer.mapper.CustomerTagMapper;
import com.chatbot.core.customer.model.CustomerPipelineStage;
import com.chatbot.core.customer.model.CustomerProfile;
import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.customer.repository.CustomerNoteRepository;
import com.chatbot.core.customer.repository.FeedbackRepository;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class CustomerProfileServiceTest {

    @Mock private CustomerProfileRepository customerProfileRepository;
    @Mock private FeedbackRepository feedbackRepository;
    @Mock private CustomerNoteRepository customerNoteRepository;
    @Mock private TenantAuditLogService auditLogService;
    @Mock private TenantPermissionValidator permissionValidator;
    @Mock private ConversationRepository conversationRepository;
    @Mock private MessageRepository messageRepository;
    @Spy private CustomerProfileMapper customerProfileMapper = new CustomerProfileMapper(new CustomerTagMapper());

    @InjectMocks
    private CustomerProfileService service;

    private CustomerProfile profile(Long id, Long tenantId) {
        CustomerProfile p = new CustomerProfile();
        p.setId(id);
        p.setTenantId(tenantId);
        p.setExternalId("ext-" + id);
        p.setName("Customer " + id);
        p.setStatus(CustomerProfile.CustomerStatus.ACTIVE);
        p.setTier(CustomerProfile.CustomerTier.FREE);
        p.setTotalConversations(0);
        p.setTotalMessages(0);
        p.setIsBlocked(false);
        return p;
    }

    private CreateCustomerProfileRequest createRequest(String externalId) {
        CreateCustomerProfileRequest r = CreateCustomerProfileRequest.builder().externalId(externalId).name("New Customer").build();
        return r;
    }

    // ---------- create ----------

    @Test
    void createProfileAppliesDefaults() {
        when(customerProfileRepository.existsByExternalIdAndTenantId("ext-1", 1L)).thenReturn(false);
        when(customerProfileRepository.save(any())).thenAnswer(inv -> {
            CustomerProfile p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });

        var dto = service.createCustomerProfile(createRequest("ext-1"), 1L);

        assertEquals("ext-1", dto.externalId());
        assertEquals("ACTIVE", dto.status());
        assertEquals("FREE", dto.tier());
        assertEquals(0, dto.totalConversations());
        assertEquals(Boolean.FALSE, dto.isBlocked());
    }

    @Test
    void createProfileRejectsDuplicateExternalId() {
        when(customerProfileRepository.existsByExternalIdAndTenantId("ext-1", 1L)).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
            () -> service.createCustomerProfile(createRequest("ext-1"), 1L));
        verify(customerProfileRepository, never()).save(any());
    }

    // ---------- get ----------

    @Test
    void getByIdReturnsDto() {
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(profile(1L, 1L)));
        assertEquals("ext-1", service.getCustomerProfileById(1L, 1L).externalId());
    }

    @Test
    void getByIdRejectsOtherTenant() {
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.getCustomerProfileById(1L, 1L));
    }

    @Test
    void getByIdNotFound() {
        when(customerProfileRepository.findByIdAndTenantId(99L, 1L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.getCustomerProfileById(99L, 1L));
    }

    @Test
    void getByExternalIdDelegates() {
        when(customerProfileRepository.findByExternalIdAndTenantId("ext-1", 1L))
            .thenReturn(Optional.of(profile(1L, 1L)));
        assertEquals(1L, service.getCustomerProfileByExternalId("ext-1", 1L).id());
    }

    @Test
    void getAllAndFiltersDelegate() {
        when(customerProfileRepository.findByTenantId(1L)).thenReturn(List.of(profile(1L, 1L)));
        when(customerProfileRepository.findByTenantIdAndStatus(1L, CustomerProfile.CustomerStatus.ACTIVE))
            .thenReturn(List.of(profile(1L, 1L)));
        when(customerProfileRepository.findByTenantIdAndTier(1L, CustomerProfile.CustomerTier.PREMIUM))
            .thenReturn(List.of());

        assertEquals(1, service.getAllCustomerProfiles(1L).size());
        assertEquals(1, service.getCustomerProfilesByStatus(1L, "ACTIVE").size());
        assertTrue(service.getCustomerProfilesByTier(1L, "PREMIUM").isEmpty());
    }

    // ---------- update ----------

    @Test
    void updateAppliesOnlyProvidedFields() {
        CustomerProfile p = profile(1L, 1L);
        p.setEmail("old@test.com");
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(p));
        when(customerProfileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdateCustomerProfileRequest req = UpdateCustomerProfileRequest.builder().name("Updated Name").build();

        var dto = service.updateCustomerProfile(1L, req, 1L);

        assertEquals("Updated Name", dto.name());
        assertEquals("old@test.com", dto.email()); // untouched fields preserved
        assertEquals("ACTIVE", dto.status()); // status unchanged
    }

    @Test
    void updateBlockSetsBlockedState() {
        CustomerProfile p = profile(1L, 1L);
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(p));
        when(customerProfileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdateCustomerProfileRequest req = UpdateCustomerProfileRequest.builder().isBlocked(true).blockedReason("spam").build();

        var dto = service.updateCustomerProfile(1L, req, 1L);

        assertEquals(Boolean.TRUE, dto.isBlocked());
        assertEquals("spam", dto.blockedReason());
        assertNotNull(dto.blockedAt());
        assertEquals("BLOCKED", dto.status());
    }

    @Test
    void updateUnblockRestoresActive() {
        CustomerProfile p = profile(1L, 1L);
        p.setIsBlocked(true);
        p.setStatus(CustomerProfile.CustomerStatus.BLOCKED);
        p.setBlockedReason("spam");
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(p));
        when(customerProfileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UpdateCustomerProfileRequest req = UpdateCustomerProfileRequest.builder().isBlocked(false).build();

        var dto = service.updateCustomerProfile(1L, req, 1L);

        assertEquals(Boolean.FALSE, dto.isBlocked());
        assertNull(dto.blockedReason());
        assertNull(dto.blockedAt());
        assertEquals("ACTIVE", dto.status());
    }

    @Test
    void updateRejectsOtherTenant() {
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
            () -> service.updateCustomerProfile(1L, UpdateCustomerProfileRequest.builder().build(), 1L));
    }

    @Test
    void updatePipelineStagePersistsAndAuditsChange() {
        CustomerProfile p = profile(1L, 1L);
        p.setVersion(4L);
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(p));
        when(customerProfileRepository.saveAndFlush(p)).thenAnswer(invocation -> {
            p.setVersion(5L);
            return p;
        });

        var dto = service.updatePipelineStage(
                1L,
                new UpdateCustomerStageRequest(CustomerPipelineStage.CONTACTED, 4L, "Initial call"),
                1L,
                "owner@example.com");

        assertEquals("CONTACTED", dto.stage());
        assertEquals(5L, dto.version());
        verify(auditLogService).logActionAsync(
                1L, "owner@example.com", "CUSTOMER_PIPELINE_STAGE_CHANGED",
                "customerProfileId=1, from=NEW, to=CONTACTED, reason=Initial call");
    }

    @Test
    void updatePipelineStageRejectsStaleVersionWithoutSaving() {
        CustomerProfile p = profile(1L, 1L);
        p.setVersion(5L);
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(p));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.updatePipelineStage(
                        1L,
                        new UpdateCustomerStageRequest(CustomerPipelineStage.WON, 4L, null),
                        1L,
                        "owner@example.com"));

        assertEquals(409, exception.getStatusCode().value());
        verify(customerProfileRepository, never()).saveAndFlush(any());
        verify(auditLogService, never()).logActionAsync(anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    void updatePipelineStageScopesLookupToTenant() {
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.updatePipelineStage(
                        1L,
                        new UpdateCustomerStageRequest(CustomerPipelineStage.WON, 0L, null),
                        1L,
                        "owner@example.com"));
        verify(customerProfileRepository, never()).saveAndFlush(any());
    }

    // ---------- delete ----------

    @Test
    void deleteRemovesProfile() {
        CustomerProfile p = profile(1L, 1L);
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(p));

        service.deleteCustomerProfile(1L, 1L);

        verify(customerProfileRepository).delete(p);
    }

    @Test
    void deleteRejectsOtherTenant() {
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
            () -> service.deleteCustomerProfile(1L, 1L));
        verify(customerProfileRepository, never()).delete(any());
    }

    // ---------- updateConversationStats ----------

    @Test
    void statsIncrementCounters() {
        CustomerProfile p = profile(1L, 1L);
        p.setTotalConversations(4);
        p.setTotalMessages(40);
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(p));
        when(customerProfileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.updateConversationStats(1L, 1L, 10, null);

        assertEquals(5, p.getTotalConversations());
        assertEquals(50, p.getTotalMessages());
        assertNotNull(p.getLastContactAt());
    }

    @Test
    void statsComputesRollingAverageResponseTime() {
        CustomerProfile p = profile(1L, 1L);
        p.setTotalConversations(2);
        p.setAvgResponseTimeSeconds(100); // avg of previous 2
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(p));
        when(customerProfileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.updateConversationStats(1L, 1L, null, 400);

        // new totalConversations = 3; avg = (100*2 + 400)/3 = 200
        assertEquals(3, p.getTotalConversations());
        assertEquals(200, p.getAvgResponseTimeSeconds());
    }

    @Test
    void statsNullMessageCountTreatedAsZero() {
        CustomerProfile p = profile(1L, 1L);
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.of(p));
        when(customerProfileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.updateConversationStats(1L, 1L, null, null);

        assertEquals(1, p.getTotalConversations());
        assertEquals(0, p.getTotalMessages());
        assertNull(p.getAvgResponseTimeSeconds());
    }

    @Test
    void statsRejectsOtherTenant() {
        when(customerProfileRepository.findByIdAndTenantId(1L, 1L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
            () -> service.updateConversationStats(1L, 1L, 1, null));
    }
}
