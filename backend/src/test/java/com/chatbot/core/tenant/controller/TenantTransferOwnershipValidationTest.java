package com.chatbot.core.tenant.controller;

import com.chatbot.core.membership.service.TenantMemberService;
import com.chatbot.core.membership.service.TenantMembershipFacade;
import com.chatbot.core.tenant.mapper.TenantMapper;
import com.chatbot.core.tenant.profile.service.TenantProfileService;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.shared.storage.UploadSafetyValidator;
import com.chatbot.core.tenant.service.TenantService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TenantTransferOwnershipValidationTest {

    @Test
    void transferRejectsMissingOrNonPositiveOwnerIdBeforeService() throws Exception {
        TenantMembershipFacade membershipFacade = mock(TenantMembershipFacade.class);
        TenantMemberService memberService = mock(TenantMemberService.class);
        TenantController controller = new TenantController(
                mock(TenantService.class),
                mock(TenantProfileService.class),
                mock(TenantRepository.class),
                membershipFacade,
                mock(TenantPermissionValidator.class),
                mock(TenantAccessGuard.class),
                mock(TenantMapper.class),
                memberService,
                mock(UploadSafetyValidator.class));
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
