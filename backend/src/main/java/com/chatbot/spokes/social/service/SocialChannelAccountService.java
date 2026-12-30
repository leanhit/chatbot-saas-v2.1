package com.chatbot.spokes.social.service;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.security.ChannelCredentialEncryptionService;
import com.chatbot.core.tenant.service.PackageLimitValidationService;
import com.chatbot.spokes.social.dto.SocialChannelAccountDtos.CreateRequest;
import com.chatbot.spokes.social.dto.SocialChannelAccountDtos.Response;
import com.chatbot.spokes.social.dto.SocialChannelAccountDtos.RotateRequest;
import com.chatbot.spokes.social.model.SocialChannelAccount;
import com.chatbot.spokes.social.repository.SocialChannelAccountRepository;
import com.chatbot.shared.utils.DateUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SocialChannelAccountService {

    private final SocialChannelAccountRepository repository;
    private final ChannelCredentialEncryptionService encryptionService;
    private final PackageLimitValidationService limitValidationService;

    @Transactional("spokesTransactionManager")
    public Response create(CreateRequest request) {
        Long tenantId = requireTenant();
        limitValidationService.validateChannelConnection(tenantId, request.channel().name());
        repository.findByTenantIdAndChannelAndExternalAccountId(
                        tenantId, request.channel(), request.externalAccountId())
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("Social channel account already exists");
                });

        SocialChannelAccount account = SocialChannelAccount.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .channel(request.channel())
                .externalAccountId(request.externalAccountId())
                .botId(request.botId())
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
        return repository.findByTenantIdAndActiveTrueOrderByUpdatedAtDesc(requireTenant())
                .stream().map(this::toResponse).toList();
    }

    @Transactional("spokesTransactionManager")
    public Response rotate(UUID id, RotateRequest request) {
        Long tenantId = requireTenant();
        SocialChannelAccount account = repository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Social channel account not found"));
        account.setAccessTokenEncrypted(encryptionService.encrypt(request.accessToken()));
        account.setRefreshTokenEncrypted(encryptionService.encrypt(request.refreshToken()));
        account.setWebhookSecretEncrypted(encryptionService.encrypt(request.webhookSecret()));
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

    private Response toResponse(SocialChannelAccount account) {
        return new Response(
                account.getId(), account.getChannel(), account.getExternalAccountId(),
                account.getBotId(), account.getTokenExpiresAt(), account.getActive(),
                account.getRevokedAt(), account.getCreatedAt(), account.getUpdatedAt(),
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
