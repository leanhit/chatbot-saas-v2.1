package com.chatbot.core.user.controller;

import com.chatbot.core.tenant.service.TenantPackageService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.user.mapper.UserMapper;
import com.chatbot.core.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserStatusRequestContractTest {

    @Test
    void updateStatusPreservesExplicitFalse() throws Exception {
        UserService userService = mock(UserService.class);
        TenantPermissionValidator permissionValidator = authorizedAdmin();
        MockMvc mockMvc = createMockMvc(userService, permissionValidator);

        mockMvc.perform(put("/api/users/7/status")
                        .contentType("application/json")
                        .content("{\"isActive\":false}"))
                .andExpect(status().isOk());

        verify(userService).updateUserStatus(7L, false);
    }

    @Test
    void missingIsActivePreservesLegacyNoOp() throws Exception {
        UserService userService = mock(UserService.class);
        MockMvc mockMvc = createMockMvc(userService, authorizedAdmin());

        mockMvc.perform(put("/api/users/7/status")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isOk());

        verifyNoInteractions(userService);
    }

    private TenantPermissionValidator authorizedAdmin() {
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        when(permissionValidator.getCurrentUserEmail()).thenReturn("admin@example.test");
        when(permissionValidator.isAdmin("admin@example.test")).thenReturn(true);
        return permissionValidator;
    }

    private MockMvc createMockMvc(
            UserService userService,
            TenantPermissionValidator permissionValidator) {
        UserController controller = new UserController(
                userService,
                mock(UserMapper.class),
                mock(TenantPackageService.class),
                permissionValidator,
                mock(TenantMemberRepository.class));
        return MockMvcBuilders.standaloneSetup(controller).build();
    }
}
