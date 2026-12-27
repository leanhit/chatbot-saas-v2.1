package com.chatbot.spokes.facebook.user;

import com.chatbot.core.customer.port.ChannelCustomerProfile;
import com.chatbot.core.customer.port.CustomerChannelGateway;
import com.chatbot.spokes.facebook.user.model.FacebookUser;
import com.chatbot.spokes.facebook.user.repository.FacebookUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class FacebookCustomerChannelGateway implements CustomerChannelGateway {

    private final FacebookUserRepository repository;

    @Override
    public Page<ChannelCustomerProfile> findCustomers(Long tenantId, Pageable pageable) {
        return repository.findByTenantId(tenantId, pageable).map(this::toProfile);
    }

    @Override
    public Optional<ChannelCustomerProfile> findCustomerByExternalId(Long tenantId, String externalId) {
        return repository.findByPsidAndTenantId(externalId, tenantId).map(this::toProfile);
    }

    @Override
    public Page<ChannelCustomerProfile> searchCustomers(Long tenantId, String keyword, Pageable pageable) {
        return repository.searchByTenantIdAndNameContaining(tenantId, keyword, pageable).map(this::toProfile);
    }

    @Override
    public Page<ChannelCustomerProfile> findUnmappedCustomers(Long tenantId, Pageable pageable) {
        Page<FacebookUser> users = repository.findByTenantId(tenantId, pageable);
        var unmapped = users.getContent().stream()
                .filter(user -> user.getOdooPartnerId() == null)
                .map(this::toProfile)
                .toList();
        return new PageImpl<>(unmapped, pageable, unmapped.size());
    }

    @Override
    public long countCustomers(Long tenantId) {
        return repository.countByTenantId(tenantId);
    }

    private ChannelCustomerProfile toProfile(FacebookUser user) {
        LocalDateTime updatedAt = user.getUpdatedAt() != null
                ? user.getUpdatedAt()
                : user.getLastInteraction() != null
                    ? user.getLastInteraction()
                    : user.getCreatedAt();
        return new ChannelCustomerProfile(
                user.getPsid(),
                user.getName(),
                user.getProfilePic(),
                user.getOdooPartnerId() != null,
                updatedAt);
    }
}
