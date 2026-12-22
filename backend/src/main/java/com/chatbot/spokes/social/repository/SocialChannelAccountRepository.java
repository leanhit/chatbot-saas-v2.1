package com.chatbot.spokes.social.repository;

import com.chatbot.spokes.social.model.SocialChannelAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SocialChannelAccountRepository
        extends JpaRepository<SocialChannelAccount, UUID> {

    Optional<SocialChannelAccount> findByIdAndTenantId(UUID id, Long tenantId);

    Optional<SocialChannelAccount> findByTenantIdAndChannelAndExternalAccountId(
            Long tenantId,
            SocialChannelAccount.Channel channel,
            String externalAccountId);

    List<SocialChannelAccount> findByTenantIdAndActiveTrueOrderByUpdatedAtDesc(Long tenantId);

    long countByTenantIdAndActiveTrue(Long tenantId);

    long countByTenantIdAndChannelAndActiveTrue(Long tenantId, SocialChannelAccount.Channel channel);
}
