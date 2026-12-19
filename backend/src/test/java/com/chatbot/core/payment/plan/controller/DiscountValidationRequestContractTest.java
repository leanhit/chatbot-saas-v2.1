package com.chatbot.core.payment.plan.controller;

import com.chatbot.core.payment.plan.dto.DiscountValidationRequest;
import com.chatbot.core.payment.plan.mapper.DiscountMapper;
import com.chatbot.core.payment.plan.service.DiscountService;
import com.chatbot.core.payment.plan.service.DiscountService.DiscountValidationResult;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DiscountValidationRequestContractTest {

    @Test
    void postValidationMapsTypedFieldsAndKeepsResponse() throws Exception {
        DiscountService discountService = mock(DiscountService.class);
        when(discountService.validateDiscount(
                "SAVE10", 42L, new BigDecimal("12.50"), "basic"))
                .thenReturn(DiscountValidationResult.invalid("Invalid discount"));
        MockMvc mockMvc = createMockMvc(discountService);

        mockMvc.perform(post("/api/v1/discounts/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SAVE10\",\"userId\":42,\"amount\":12.50,\"packageId\":\"basic\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.valid").value(false))
                .andExpect(jsonPath("$.data.error").value("Invalid discount"));

        verify(discountService).validateDiscount("SAVE10", 42L, new BigDecimal("12.50"), "basic");
    }

    @Test
    void missingOptionalFieldsKeepLegacyDefaults() throws Exception {
        DiscountService discountService = mock(DiscountService.class);
        when(discountService.validateDiscount(null, 0L, BigDecimal.ZERO, null))
                .thenReturn(DiscountValidationResult.invalid("Invalid discount"));
        MockMvc mockMvc = createMockMvc(discountService);

        mockMvc.perform(post("/api/v1/discounts/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(false));

        verify(discountService).validateDiscount(null, 0L, BigDecimal.ZERO, null);
    }

    private MockMvc createMockMvc(DiscountService discountService) {
        return MockMvcBuilders.standaloneSetup(
                        new DiscountController(discountService, mock(DiscountMapper.class)))
                .build();
    }
}
