package com.chatbot.core.membership.controller;

import com.chatbot.core.membership.service.TenantMemberService;
import com.chatbot.core.membership.service.TenantMembershipFacade;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TenantMembershipControllerValidationTest {

    @Test
    void transferRejectsMissingOrNonPositiveOwnerIdBeforeService() throws Exception {
        TenantMembershipFacade membershipFacade = mock(TenantMembershipFacade.class);
        TenantMemberService memberService = mock(TenantMemberService.class);
        TenantMembershipController controller = new TenantMembershipController(
                membershipFacade,
                mock(TenantPermissionValidator.class),
                memberService);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .build();

        try {
            mockMvc.perform(post("/api/tenants/key/acme/transfer-ownership")
                            .contentType("application/json")
                            .content("{}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(post("/api/tenants/key/acme/transfer-ownership")
                            .contentType("application/json")
                            .content("{\"newOwnerId\":0}"))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(membershipFacade, memberService);
        } finally {
            validator.close();
        }
    }
}
