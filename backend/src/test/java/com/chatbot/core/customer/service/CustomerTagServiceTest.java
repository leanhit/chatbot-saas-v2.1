package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.AssignCustomerTagsRequest;
import com.chatbot.core.customer.mapper.CustomerTagMapper;
import com.chatbot.core.customer.model.CustomerProfile;
import com.chatbot.core.customer.model.CustomerTag;
import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.customer.repository.CustomerTagRepository;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerTagServiceTest {

    @Mock private CustomerTagRepository tagRepository;
    @Mock private CustomerProfileRepository profileRepository;
    @Mock private CustomerTagMapper tagMapper;

    @InjectMocks private CustomerTagService service;

    private CustomerTag tag(Long id, Long tenantId) {
        CustomerTag t = new CustomerTag();
        t.setId(id);
        t.setTenantId(tenantId);
        t.setName("vip");
        return t;
    }

    private CustomerProfile profile(Long id, Long tenantId) {
        CustomerProfile p = new CustomerProfile();
        p.setId(id);
        p.setTenantId(tenantId);
        return p;
    }

    @Test
    void assignTagsAddsTagsToProfile() {
        CustomerProfile p = profile(1L, 7L);
        CustomerTag t = tag(10L, 7L);
        when(profileRepository.findByIdAndTenantId(1L, 7L)).thenReturn(Optional.of(p));
        when(tagRepository.findByIdAndTenantId(10L, 7L)).thenReturn(Optional.of(t));

        service.assignTags(new AssignCustomerTagsRequest(1L, Set.of(10L)), 7L);

        assertTrue(p.getCustomerTags().contains(t));
        verify(profileRepository).save(p);
    }

    @Test
    void assignTagsRejectsTagFromOtherTenant() {
        CustomerProfile p = profile(1L, 7L);
        when(profileRepository.findByIdAndTenantId(1L, 7L)).thenReturn(Optional.of(p));
        when(tagRepository.findByIdAndTenantId(10L, 7L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.assignTags(new AssignCustomerTagsRequest(1L, Set.of(10L)), 7L));
    }

    @Test
    void assignTagsRejectsProfileFromOtherTenant() {
        when(profileRepository.findByIdAndTenantId(1L, 7L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.assignTags(new AssignCustomerTagsRequest(1L, Set.of(10L)), 7L));
    }

    @Test
    void unassignTagsRemovesTagsFromProfile() {
        CustomerProfile p = profile(1L, 7L);
        CustomerTag t = tag(10L, 7L);
        p.getCustomerTags().add(t);
        when(profileRepository.findByIdAndTenantId(1L, 7L)).thenReturn(Optional.of(p));
        when(tagRepository.findByIdAndTenantId(10L, 7L)).thenReturn(Optional.of(t));

        service.unassignTags(new AssignCustomerTagsRequest(1L, Set.of(10L)), 7L);

        assertFalse(p.getCustomerTags().contains(t));
    }

    @Test
    void deleteTagSoftDeletes() {
        CustomerTag t = tag(10L, 7L);
        when(tagRepository.findByIdAndTenantId(10L, 7L)).thenReturn(Optional.of(t));

        service.deleteTag(10L, 7L);

        assertTrue(t.isDeleted());
        verify(tagRepository).save(t);
    }
}
