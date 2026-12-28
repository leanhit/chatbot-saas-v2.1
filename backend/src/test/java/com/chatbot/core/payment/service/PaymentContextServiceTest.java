package com.chatbot.core.payment.service;

import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentContextServiceTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void extractsUserIdFromAuthenticatedUsername() {
        UserRepository userRepository = mock(UserRepository.class);
        TenantMemberRepository tenantMemberRepository = mock(TenantMemberRepository.class);
        User user = mock(User.class);
        UserDetails principal = org.springframework.security.core.userdetails.User
            .withUsername("member@example.test")
            .password("password")
            .authorities("ROLE_USER")
            .build();
        when(userRepository.findByEmail("member@example.test")).thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(42L);
        PaymentContextService service =
            new PaymentContextService(userRepository, tenantMemberRepository);

        assertEquals(42L, service.extractUserId(principal));
    }

    @Test
    void tenantAccessRequiresActiveMembership() {
        TenantMemberRepository tenantMemberRepository = mock(TenantMemberRepository.class);
        PaymentContextService service =
            new PaymentContextService(mock(UserRepository.class), tenantMemberRepository);
        when(tenantMemberRepository.existsByTenant_IdAndUserIdAndStatus(
            9L, 42L, MembershipStatus.ACTIVE)).thenReturn(true);

        service.validateTenantAccess(42L, 9L);

        verify(tenantMemberRepository)
            .existsByTenant_IdAndUserIdAndStatus(9L, 42L, MembershipStatus.ACTIVE);
    }

    @Test
    void rejectsTenantAccessWithoutActiveMembershipOrTenantContext() {
        TenantMemberRepository tenantMemberRepository = mock(TenantMemberRepository.class);
        PaymentContextService service =
            new PaymentContextService(mock(UserRepository.class), tenantMemberRepository);
        when(tenantMemberRepository.existsByTenant_IdAndUserIdAndStatus(
            9L, 42L, MembershipStatus.ACTIVE)).thenReturn(false);

        assertThrows(InsufficientPermissionException.class,
            () -> service.validateTenantAccess(42L, 9L));
        assertThrows(InsufficientPermissionException.class,
            () -> service.validateTenantAccess(42L, null));
    }

    @Test
    void extractsTenantIdFromResolvedTenantContext() {
        PaymentContextService service =
            new PaymentContextService(mock(UserRepository.class), mock(TenantMemberRepository.class));
        TenantContext.setTenantId(9L);

        assertEquals(9L, service.extractTenantId(mock(jakarta.servlet.http.HttpServletRequest.class)));
    }
}
