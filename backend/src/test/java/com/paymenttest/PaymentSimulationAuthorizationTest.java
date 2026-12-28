package com.paymenttest;

import com.chatbot.core.payment.transaction.controller.SimplePaymentController;
import com.chatbot.core.payment.gateway.config.PaymentBankConfig;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.service.PaymentCancellationService;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import com.chatbot.core.payment.transaction.service.PaymentRefundService;
import com.chatbot.core.payment.transaction.service.PaymentRetryService;
import com.chatbot.core.payment.transaction.service.PaymentSseService;
import com.chatbot.core.payment.transaction.port.PaymentGatewayPort;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = PaymentSimulationAuthorizationTest.TestSecurityConfiguration.class)
@TestPropertySource(properties = "simplepayment.payment.simulation-enabled=true")
class PaymentSimulationAuthorizationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private SimplePaymentService simplePaymentService;

    @BeforeEach
    void resetServiceMock() {
        reset(simplePaymentService);
    }

    @Test
    void nonSystemAdminReceivesForbiddenWithoutAccessingPaymentService() throws Exception {
        mockMvc().perform(post("/api/simple-payment/test/simulate-payment")
                .with(user("user").roles("USER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"referenceCode\":\"REF-42\",\"amount\":25.00}"))
            .andExpect(status().isForbidden());

        verifyNoInteractions(simplePaymentService);
    }

    @Test
    void systemAdminCanReachSimulationHandler() throws Exception {
        when(simplePaymentService.getPaymentByReference("REF-42"))
            .thenReturn(SimplePayment.builder()
                .referenceCode("REF-42")
                .amount(new BigDecimal("25.00"))
                .build());
        when(simplePaymentService.completePayment(eq("REF-42"), startsWith("SIM"))).thenReturn(false);

        mockMvc().perform(post("/api/simple-payment/test/simulate-payment")
                .with(user("admin").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"referenceCode\":\"REF-42\",\"amount\":25.00}"))
            .andExpect(status().isConflict());

        verify(simplePaymentService).getPaymentByReference("REF-42");
        verify(simplePaymentService).completePayment(eq("REF-42"), startsWith("SIM"));
    }

    private MockMvc mockMvc() {
        return MockMvcBuilders.webAppContextSetup(webApplicationContext)
            .apply(springSecurity())
            .build();
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity
    @EnableWebMvc
    static class TestSecurityConfiguration {

        @Bean
        SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .build();
        }

        @Bean
        SimplePaymentService simplePaymentService() {
            return mock(SimplePaymentService.class);
        }

        @Bean
        PaymentBankConfig paymentBankConfig() {
            return new PaymentBankConfig();
        }

        @Bean
        PaymentGatewayPort paymentGatewayPort() {
            return mock(PaymentGatewayPort.class);
        }

        @Bean
        SimplePaymentController simplePaymentController(SimplePaymentService simplePaymentService) {
            return new SimplePaymentController(
                simplePaymentService,
                mock(PaymentSseService.class),
                mock(PaymentContextService.class),
                mock(PaymentCancellationService.class),
                mock(PaymentRefundService.class),
                mock(PaymentRetryService.class),
                mock(TenantPermissionValidator.class));
        }
    }
}
