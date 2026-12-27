package com.chatbot.spokes.social.service;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.service.PackageLimitValidationService;
import com.chatbot.spokes.marketplace.service.MarketplaceCredentialEncryptionService;
import com.chatbot.spokes.social.dto.SocialChannelAccountDtos;
import com.chatbot.spokes.social.model.SocialChannelAccount;
import com.chatbot.spokes.social.repository.SocialChannelAccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SocialChannelAccountServiceTest {

    @Mock private SocialChannelAccountRepository repository;
    @Mock private MarketplaceCredentialEncryptionService encryptionService;
    @Mock private PackageLimitValidationService limitValidationService;

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void createEncryptsCredentialsAndScopesTenant() {
        when(encryptionService.encrypt(anyString())).thenReturn("encrypted");
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        SocialChannelAccountService service =
                new SocialChannelAccountService(repository, encryptionService, limitValidationService);

        SocialChannelAccountDtos.Response response =
                TenantContext.executeWithTenantId(7L, () ->
                        service.create(new SocialChannelAccountDtos.CreateRequest(
                                SocialChannelAccount.Channel.INSTAGRAM,
                                "ig-account", null, "access", "refresh", "secret", null)));

        assertEquals(SocialChannelAccount.Channel.INSTAGRAM, response.channel());
        assertTrue(response.accessTokenConfigured());
        verify(encryptionService).encrypt("access");
        verify(encryptionService).encrypt("refresh");
        verify(encryptionService).encrypt("secret");
    }

    @Test
    void duplicateAccountIsRejectedWithinTenant() {
        SocialChannelAccount existing = SocialChannelAccount.builder()
                .id(UUID.randomUUID()).tenantId(7L)
                .channel(SocialChannelAccount.Channel.ZALO)
                .externalAccountId("oa-1").build();
        when(repository.findByTenantIdAndChannelAndExternalAccountId(
                7L, SocialChannelAccount.Channel.ZALO, "oa-1"))
                .thenReturn(Optional.of(existing));
        SocialChannelAccountService service =
                new SocialChannelAccountService(repository, encryptionService, limitValidationService);

        assertThrows(IllegalArgumentException.class,
                () -> TenantContext.executeWithTenantId(7L, () ->
                        service.create(new SocialChannelAccountDtos.CreateRequest(
                                SocialChannelAccount.Channel.ZALO,
                                "oa-1", null, "access", null, null, null))));
        verify(repository, never()).save(any());
    }

    @Test
    void revokeUsesTenantScopedLookup() {
        when(repository.findByIdAndTenantId(UUID.fromString("11111111-1111-1111-1111-111111111111"), 7L))
                .thenReturn(Optional.empty());
        SocialChannelAccountService service =
                new SocialChannelAccountService(repository, encryptionService, limitValidationService);

        UUID id = UUID.fromString("11111111-1111-1111-1111-111111111111");
        assertFalse(TenantContext.executeWithTenantId(7L, () -> service.revoke(id)));
    }
}
