package com.chatbot.core.user.controller;

import com.chatbot.core.user.mapper.UserMapper;
import com.chatbot.core.user.port.TenantMembershipPort;
import com.chatbot.core.user.port.UserTenantAccessPort;
import com.chatbot.core.user.port.UserTenantPackagePort;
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
        UserTenantAccessPort userTenantAccessPort = authorizedAdmin();
        MockMvc mockMvc = createMockMvc(userService, userTenantAccessPort);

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

    private UserTenantAccessPort authorizedAdmin() {
        UserTenantAccessPort userTenantAccessPort = mock(UserTenantAccessPort.class);
        when(userTenantAccessPort.getCurrentUserEmail()).thenReturn("admin@example.test");
        when(userTenantAccessPort.isSystemAdmin("admin@example.test")).thenReturn(true);
        return userTenantAccessPort;
    }

    private MockMvc createMockMvc(
            UserService userService,
            UserTenantAccessPort userTenantAccessPort) {
        UserController controller = new UserController(
                userService,
                mock(UserMapper.class),
                mock(UserTenantPackagePort.class),
                userTenantAccessPort,
                mock(TenantMembershipPort.class));
        return MockMvcBuilders.standaloneSetup(controller).build();
    }
}
