package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.AssignCustomerTagsRequest;
import com.chatbot.core.customer.dto.CreateCustomerTagRequest;
import com.chatbot.core.customer.dto.CustomerTagResponse;
import com.chatbot.core.customer.dto.UpdateCustomerTagRequest;
import com.chatbot.core.customer.mapper.CustomerTagMapper;
import com.chatbot.core.customer.model.CustomerProfile;
import com.chatbot.core.customer.model.CustomerTag;
import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.customer.repository.CustomerTagRepository;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CRUD + assign/unassign customer tags, tenant-scoped.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerTagService {

    private final CustomerTagRepository tagRepository;
    private final CustomerProfileRepository profileRepository;
    private final CustomerTagMapper tagMapper;

    public List<CustomerTagResponse> listTags(Long tenantId) {
        return tagRepository.findByTenantIdOrderByNameAsc(tenantId).stream()
                .map(tagMapper::toResponse)
                .toList();
    }

    @Transactional("appTransactionManager")
    public CustomerTagResponse createTag(CreateCustomerTagRequest request, Long tenantId) {
        if (tagRepository.existsByTenantIdAndNameIgnoreCase(tenantId, request.name())) {
            throw new IllegalArgumentException("Tag name already exists: " + request.name());
        }
        CustomerTag tag = CustomerTag.builder()
                .name(request.name().trim())
                .color(request.color())
                .description(request.description())
                .isActive(true)
                .build();
        tag.setTenantId(tenantId);
        return tagMapper.toResponse(tagRepository.save(tag));
    }

    @Transactional("appTransactionManager")
    public CustomerTagResponse updateTag(Long id, UpdateCustomerTagRequest request, Long tenantId) {
        CustomerTag tag = findTagForTenant(id, tenantId);
        if (request.name() != null && !request.name().isBlank()) {
            if (tagRepository.existsByTenantIdAndNameIgnoreCaseAndIdNot(tenantId, request.name(), id)) {
                throw new IllegalArgumentException("Tag name already exists: " + request.name());
            }
            tag.setName(request.name().trim());
        }
        if (request.color() != null) tag.setColor(request.color());
        if (request.description() != null) tag.setDescription(request.description());
        if (request.isActive() != null) tag.setIsActive(request.isActive());
        return tagMapper.toResponse(tagRepository.save(tag));
    }

    @Transactional("appTransactionManager")
    public void deleteTag(Long id, Long tenantId) {
        CustomerTag tag = findTagForTenant(id, tenantId);
        tag.softDelete();
        tagRepository.save(tag);
    }

    /** Gán nhiều tag cho một customer profile (idempotent — tag đã có thì bỏ qua). */
    @Transactional("appTransactionManager")
    public void assignTags(AssignCustomerTagsRequest request, Long tenantId) {
        CustomerProfile profile = profileRepository.findByIdAndTenantId(request.customerProfileId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
        Set<CustomerTag> tags = findTagsForTenant(request.tagIds(), tenantId);
        profile.getCustomerTags().addAll(tags);
        profileRepository.save(profile);
        log.info("🏷️ Assigned {} tags to customer profile {}", tags.size(), profile.getId());
    }

    /** Gỡ nhiều tag khỏi customer profile. */
    @Transactional("appTransactionManager")
    public void unassignTags(AssignCustomerTagsRequest request, Long tenantId) {
        CustomerProfile profile = profileRepository.findByIdAndTenantId(request.customerProfileId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
        Set<CustomerTag> tags = findTagsForTenant(request.tagIds(), tenantId);
        profile.getCustomerTags().removeAll(tags);
        profileRepository.save(profile);
    }

    /** Danh sách customer profiles thuộc một tag (filter theo tag). */
    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<CustomerProfile> getProfilesByTag(Long tagId, Long tenantId) {
        findTagForTenant(tagId, tenantId); // 404 nếu tag không thuộc tenant
        return profileRepository.findByCustomerTagsIdAndTenantId(tagId, tenantId);
    }

    private CustomerTag findTagForTenant(Long id, Long tenantId) {
        return tagRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer tag not found"));
    }

    private Set<CustomerTag> findTagsForTenant(Set<Long> tagIds, Long tenantId) {
        Set<CustomerTag> tags = tagIds.stream()
                .map(id -> findTagForTenant(id, tenantId))
                .collect(Collectors.toSet());
        return tags;
    }
}
