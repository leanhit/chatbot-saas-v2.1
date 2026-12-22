package com.chatbot.core.payment.controller;

import com.chatbot.core.payment.transaction.controller.PaymentAnalyticsController;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.security.TenantSecurityEvaluator;
import com.chatbot.core.user.repository.UserRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = PaymentAnalyticsAuthorizationTest.MethodSecurityTestConfig.class)
class PaymentAnalyticsAuthorizationTest {

    @Autowired
    private PaymentAnalyticsController controller;

    @Autowired
    private TenantSecurityEvaluator tenantSecurity;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(9L);
        reset(tenantSecurity);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void tenantOwnerCanReadTenantAnalytics() {
        authenticate("ROLE_USER");
        when(tenantSecurity.isTenantOwner(9L)).thenReturn(true);

        assertEquals(HttpStatus.OK, controller.getPaymentTrends(30).getStatusCode());
    }

    @Test
    void unrelatedUserCannotReadTenantAnalytics() {
        authenticate("ROLE_USER");
        when(tenantSecurity.isTenantOwner(9L)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> controller.getPaymentTrends(30));
    }

    @Test
    void platformAdminWithoutTenantMembershipCannotReadTenantAnalytics() {
        authenticate("ROLE_ADMIN");
        when(tenantSecurity.isTenantOwner(9L)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> controller.getPaymentTrends(30));
    }

    @Test
    void systemAdminCanReadAnalyticsWithoutTenantMembership() {
        authenticate("ROLE_SYSTEM_ADMIN");

        assertEquals(HttpStatus.OK, controller.getPaymentTrends(30).getStatusCode());
        verifyNoInteractions(tenantSecurity);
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

        @Bean(name = "tenantSecurity")
        TenantSecurityEvaluator tenantSecurityEvaluator() {
            return mock(TenantSecurityEvaluator.class);
        }

        @Bean
        SimplePaymentRepository simplePaymentRepository() {
            return mock(SimplePaymentRepository.class);
        }

        @Bean
        UserRepository userRepository() {
            return mock(UserRepository.class);
        }

        @Bean
        PaymentAnalyticsController paymentAnalyticsController(
                SimplePaymentRepository paymentRepository,
                UserRepository userRepository) {
            return new PaymentAnalyticsController(paymentRepository, userRepository);
        }
    }
}
