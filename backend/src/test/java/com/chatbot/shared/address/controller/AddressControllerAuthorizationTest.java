package com.chatbot.shared.address.controller;

import com.chatbot.core.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.user.model.User;
import com.chatbot.shared.address.dto.AddressDetailResponse;
import com.chatbot.shared.address.model.OwnerType;
import com.chatbot.shared.address.service.AddressService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AddressControllerAuthorizationTest {

    private final AddressService addressService = mock(AddressService.class);
    private final TenantRepository tenantRepository = mock(TenantRepository.class);
    private final TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
    private final TenantAccessGuard tenantAccessGuard = mock(TenantAccessGuard.class);
    private final AddressController controller = new AddressController(
            addressService, tenantRepository, permissionValidator, tenantAccessGuard);

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void userAddressRoutesRejectAnotherUsersAddress() {
        when(permissionValidator.getCurrentUser()).thenReturn(
                User.builder().id(10L).email("member@example.com").build());

        assertThrows(InsufficientPermissionException.class,
                () -> controller.getUserAddress(OwnerType.USER, 11L));
        verifyNoInteractions(addressService);
    }

    @Test
    void systemAdminCannotUseUserAddressRouteToBypassOwnership() {
        when(permissionValidator.getCurrentUser()).thenReturn(
                User.builder().id(10L).email("admin@example.com").build());

        assertThrows(InsufficientPermissionException.class,
                () -> controller.getUserAddress(OwnerType.USER, 11L));
        verifyNoInteractions(addressService);
        verify(permissionValidator, never()).isAdmin(anyString());
    }

    @Test
    void tenantAddressUpdateRejectsTenantOutsideCurrentContext() {
        TenantContext.setTenantId(1L);
        when(tenantRepository.findByTenantKey("tenant-two"))
                .thenReturn(Optional.of(Tenant.builder().id(2L).tenantKey("tenant-two").build()));

        assertThrows(InsufficientPermissionException.class,
                () -> controller.updateTenantAddress("tenant-two", null));
        verifyNoInteractions(tenantAccessGuard, addressService);
    }

    @Test
    void tenantAddressReadRequiresActiveMembership() {
        TenantContext.setTenantId(22L);
        when(permissionValidator.getCurrentUserEmail()).thenReturn("member@example.com");
        when(addressService.getAddressDetail(22L, 3L)).thenReturn(AddressDetailResponse.builder().id(3L).build());

        controller.getById(3L);

        verify(tenantAccessGuard).requireActiveMember(22L, "member@example.com", "ADDRESS_READ");
    }
}
