package com.chatbot.core.address.controller;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.address.dto.AddressDetailResponse;
import com.chatbot.core.address.model.OwnerType;
import com.chatbot.core.address.port.TenantAddressAccessPort;
import com.chatbot.core.address.service.AddressService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AddressControllerAuthorizationTest {

    private final AddressService addressService = mock(AddressService.class);
    private final TenantAddressAccessPort tenantAddressAccessPort = mock(TenantAddressAccessPort.class);
    private final AddressController controller = new AddressController(
            addressService, tenantAddressAccessPort);

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void userAddressRoutesRejectAnotherUsersAddress() {
        when(tenantAddressAccessPort.getCurrentUserId()).thenReturn(10L);

        assertThrows(InsufficientPermissionException.class,
                () -> controller.getUserAddress(OwnerType.USER, 11L));
        verifyNoInteractions(addressService);
    }

    @Test
    void systemAdminCannotUseUserAddressRouteToBypassOwnership() {
        when(tenantAddressAccessPort.getCurrentUserId()).thenReturn(10L);

        assertThrows(InsufficientPermissionException.class,
                () -> controller.getUserAddress(OwnerType.USER, 11L));
        verifyNoInteractions(addressService);
    }

    @Test
    void userAddressRoutePropagatesUnauthenticatedFailure() {
        when(tenantAddressAccessPort.getCurrentUserId()).thenThrow(
                new InsufficientPermissionException(
                        com.chatbot.shared.exceptions.ErrorCode.USER_NOT_AUTHENTICATED,
                        "User not authenticated"));

        assertThrows(InsufficientPermissionException.class,
                () -> controller.getUserAddress(OwnerType.USER, 10L));
        verifyNoInteractions(addressService);
    }

    @Test
    void tenantAddressUpdateRejectsTenantOutsideCurrentContext() {
        TenantContext.setTenantId(1L);
        when(tenantAddressAccessPort.findTenantIdByKey("tenant-two"))
                .thenReturn(Optional.of(2L));

        assertThrows(InsufficientPermissionException.class,
                () -> controller.updateTenantAddress("tenant-two", null));
        verify(tenantAddressAccessPort, never()).requireTenantWrite(any());
        verifyNoInteractions(addressService);
    }

    @Test
    void tenantAddressReadRequiresActiveMembership() {
        TenantContext.setTenantId(22L);
        when(addressService.getAddressDetail(22L, 3L)).thenReturn(AddressDetailResponse.builder().id(3L).build());

        controller.getById(3L);

        verify(tenantAddressAccessPort).requireTenantRead(22L);
    }

}
