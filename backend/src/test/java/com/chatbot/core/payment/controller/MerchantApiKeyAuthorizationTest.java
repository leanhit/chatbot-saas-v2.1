package com.chatbot.core.payment.controller;

import com.chatbot.core.payment.merchant.controller.MerchantApiKeyController;
import com.chatbot.core.payment.merchant.dto.MerchantApiKeyRequest;
import com.chatbot.core.payment.merchant.mapper.MerchantMapper;
import com.chatbot.core.payment.merchant.model.MerchantApiKey;
import com.chatbot.core.payment.merchant.repository.MerchantApiKeyRepository;
import com.chatbot.core.payment.merchant.security.MerchantApiKeySecurityEvaluator;
import com.chatbot.core.payment.common.port.PaymentTenantAccessPort;
import com.chatbot.core.kernel.tenant.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = MerchantApiKeyAuthorizationTest.MethodSecurityTestConfig.class)
class MerchantApiKeyAuthorizationTest {

    @Autowired
    private MerchantApiKeyController controller;

    @Autowired
    private MerchantApiKeyRepository repository;

    @Autowired
    private PaymentTenantAccessPort tenantAccessPort;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(9L);
        reset(repository, tenantAccessPort);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void tenantOwnerCanCreateApiKeyForTheirTenant() {
        authenticate("ROLE_USER");
        when(tenantAccessPort.isCurrentUserTenantOwner(9L)).thenReturn(true);
        when(repository.save(any(MerchantApiKey.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = controller.createApiKey(
            new MerchantApiKeyRequest(9L, "store", null, null, true, 100, null));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(repository).save(any(MerchantApiKey.class));
    }

    @Test
    void userCannotCreateApiKeyForAnotherTenant() {
        authenticate("ROLE_USER");
        when(tenantAccessPort.isCurrentUserTenantOwner(12L)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> controller.createApiKey(
            new MerchantApiKeyRequest(12L, "store", null, null, true, 100, null)));
    }

    @Test
    void tenantOwnerCanRegenerateSecretForTheirApiKey() {
        authenticate("ROLE_USER");
        MerchantApiKey apiKey = new MerchantApiKey();
        apiKey.setTenantId(9L);
        when(repository.findById(4L)).thenReturn(Optional.of(apiKey));
        when(tenantAccessPort.isCurrentUserTenantOwner(9L)).thenReturn(true);
        when(repository.save(apiKey)).thenReturn(apiKey);

        var response = controller.regenerateSecret(4L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(repository).save(apiKey);
    }

    @Test
    void systemAdminCanDeactivateExpiredKeys() {
        authenticate("ROLE_ADMIN");
        when(repository.findActiveApiKeys(any())).thenReturn(List.of());

        assertEquals(HttpStatus.OK, controller.deactivateExpiredKeys().getStatusCode());
    }

    @Test
    void managerWithoutTenantOwnershipCannotRegenerateSecret() {
        authenticate("ROLE_MANAGER");
        MerchantApiKey apiKey = new MerchantApiKey();
        apiKey.setTenantId(9L);
        when(repository.findById(4L)).thenReturn(Optional.of(apiKey));
        when(tenantAccessPort.isCurrentUserTenantOwner(9L)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> controller.regenerateSecret(4L));
    }

    private void authenticate(String role) {
        var authentication = new UsernamePasswordAuthenticationToken(
            "user@example.com", "password", List.of(new SimpleGrantedAuthority(role)));
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .setAuthentication(authentication);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class MethodSecurityTestConfig {

        @Bean(name = "paymentTenantAccess")
        PaymentTenantAccessPort paymentTenantAccessPort() {
            return mock(PaymentTenantAccessPort.class);
        }

        @Bean
        MerchantApiKeyRepository merchantApiKeyRepository() {
            return mock(MerchantApiKeyRepository.class);
        }

        @Bean(name = "merchantApiKeySecurity")
        MerchantApiKeySecurityEvaluator merchantApiKeySecurityEvaluator(
                MerchantApiKeyRepository repository,
                PaymentTenantAccessPort tenantAccessPort) {
            return new MerchantApiKeySecurityEvaluator(repository, tenantAccessPort);
        }

        @Bean
        MerchantMapper merchantMapper() {
            return mock(MerchantMapper.class);
        }

        @Bean
        MerchantApiKeyController merchantApiKeyController(
                MerchantApiKeyRepository repository,
                MerchantMapper merchantMapper) {
            return new MerchantApiKeyController(repository, merchantMapper);
        }
    }
}
