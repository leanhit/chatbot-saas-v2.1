package com.chatbot.spokes.marketplace.service;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.security.ChannelCredentialEncryptionService;
import com.chatbot.core.tenant.service.PackageLimitValidationService;
import com.chatbot.spokes.marketplace.dto.MarketplaceChannelAccountDtos.CreateRequest;
import com.chatbot.spokes.marketplace.dto.MarketplaceChannelAccountDtos.Response;
import com.chatbot.spokes.marketplace.dto.MarketplaceChannelAccountDtos.RotateRequest;
import com.chatbot.spokes.marketplace.model.MarketplaceChannelAccount;
import com.chatbot.spokes.marketplace.repository.MarketplaceChannelAccountRepository;
import com.chatbot.shared.utils.DateUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MarketplaceChannelAccountService {

    private final MarketplaceChannelAccountRepository repository;
    private final ChannelCredentialEncryptionService encryptionService;
    private final PackageLimitValidationService limitValidationService;

    @Transactional("spokesTransactionManager")
    public Response create(CreateRequest request) {
        Long tenantId = requireTenant();
        limitValidationService.validateChannelConnection(tenantId, request.provider().name());
        repository.findByTenantIdAndProviderAndShopIdAndChannelAccountId(
                        tenantId, request.provider(), request.shopId(), request.channelAccountId())
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("Marketplace channel account already exists");
                });

        MarketplaceChannelAccount account = MarketplaceChannelAccount.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .provider(request.provider())
                .shopId(request.shopId())
                .channelAccountId(request.channelAccountId())
                .accessTokenEncrypted(encryptionService.encrypt(request.accessToken()))
                .refreshTokenEncrypted(encryptionService.encrypt(request.refreshToken()))
                .webhookSecretEncrypted(encryptionService.encrypt(request.webhookSecret()))
                .tokenExpiresAt(request.tokenExpiresAt())
                .active(true)
                .build();
        return toResponse(repository.save(account));
    }

    @Transactional(value = "spokesTransactionManager", readOnly = true)
    public List<Response> list() {
        Long tenantId = requireTenant();
        return repository.findByTenantIdAndActiveTrueOrderByUpdatedAtDesc(tenantId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional("spokesTransactionManager")
    public Response rotate(UUID id, RotateRequest request) {
        Long tenantId = requireTenant();
        MarketplaceChannelAccount account = repository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Marketplace channel account not found"));
        if (request.accessToken() != null) {
            account.setAccessTokenEncrypted(encryptionService.encrypt(request.accessToken()));
        }
        if (request.refreshToken() != null) {
            account.setRefreshTokenEncrypted(encryptionService.encrypt(request.refreshToken()));
        }
        if (request.webhookSecret() != null) {
            account.setWebhookSecretEncrypted(encryptionService.encrypt(request.webhookSecret()));
        }
        account.setTokenExpiresAt(request.tokenExpiresAt());
        account.setRevokedAt(null);
        account.setActive(true);
        account.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
        return toResponse(repository.save(account));
    }

    @Transactional("spokesTransactionManager")
    public boolean revoke(UUID id) {
        Long tenantId = requireTenant();
        return repository.findByIdAndTenantId(id, tenantId)
                .map(account -> {
                    account.setActive(false);
                    account.setRevokedAt(DateUtils.nowUtcLocalDateTime());
                    account.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
                    repository.save(account);
                    return true;
                })
                .orElse(false);
    }

    private Response toResponse(MarketplaceChannelAccount account) {
        return new Response(
                account.getId(),
                account.getProvider(),
                account.getShopId(),
                account.getChannelAccountId(),
                account.getTokenExpiresAt(),
                account.getActive(),
                account.getRevokedAt(),
                account.getCreatedAt(),
                account.getUpdatedAt(),
                account.getAccessTokenEncrypted() != null,
                account.getRefreshTokenEncrypted() != null,
                account.getWebhookSecretEncrypted() != null
        );
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) throw new IllegalStateException("Tenant context not found");
        return tenantId;
    }
}
