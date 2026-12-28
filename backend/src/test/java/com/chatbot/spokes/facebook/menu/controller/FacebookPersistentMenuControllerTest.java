package com.chatbot.spokes.facebook.menu.controller;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.spokes.facebook.menu.dto.FacebookPersistentMenuRequest;
import com.chatbot.spokes.facebook.menu.service.FacebookPersistentMenuService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FacebookPersistentMenuControllerTest {

    private static final Long TENANT_ID = 7L;
    private static final String OWNER = "owner@example.test";

    private FacebookPersistentMenuService menuService;
    private TenantPermissionValidator permissionValidator;
    private FacebookPersistentMenuController controller;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(TENANT_ID);
        menuService = mock(FacebookPersistentMenuService.class);
        permissionValidator = mock(TenantPermissionValidator.class);
        when(permissionValidator.getCurrentUserEmail()).thenReturn(OWNER);
        when(permissionValidator.isOwnerOrEditor(TENANT_ID, OWNER)).thenReturn(true);
        controller = new FacebookPersistentMenuController(menuService, permissionValidator);
    }

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void ownerOrEditorCanSetPersistentMenu() {
        UUID connectionId = UUID.randomUUID();
        FacebookPersistentMenuRequest request = new FacebookPersistentMenuRequest(List.of(
                new FacebookPersistentMenuRequest.LocaleMenu(
                        "default", false,
                        List.of(new FacebookPersistentMenuRequest.CallToAction(
                                "postback", "Start", "START", null, null)))));

        controller.setPersistentMenu(connectionId, request);

        verify(menuService).setMenu(connectionId, request);
    }

    @Test
    void memberCannotDeletePersistentMenu() {
        when(permissionValidator.isOwnerOrEditor(TENANT_ID, OWNER)).thenReturn(false);

        assertThrows(com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException.class,
                () -> controller.deletePersistentMenu(UUID.randomUUID()));

        verifyNoInteractions(menuService);
    }
}
