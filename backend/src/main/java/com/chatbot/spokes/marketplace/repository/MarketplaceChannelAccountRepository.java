package com.chatbot.spokes.marketplace.repository;

import com.chatbot.spokes.marketplace.model.MarketplaceChannelAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MarketplaceChannelAccountRepository
        extends JpaRepository<MarketplaceChannelAccount, UUID> {

    Optional<MarketplaceChannelAccount> findByIdAndTenantId(UUID id, Long tenantId);

    Optional<MarketplaceChannelAccount> findByTenantIdAndProviderAndShopIdAndChannelAccountId(
            Long tenantId,
            MarketplaceChannelAccount.Provider provider,
            String shopId,
            String channelAccountId);

    List<MarketplaceChannelAccount> findByTenantIdAndActiveTrueOrderByUpdatedAtDesc(Long tenantId);

    long countByTenantIdAndActiveTrue(Long tenantId);

    long countByTenantIdAndProviderAndActiveTrue(Long tenantId, MarketplaceChannelAccount.Provider provider);
}
