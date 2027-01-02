package com.chatbot.core.payment.controller;

import com.chatbot.core.payment.invoice.controller.InvoiceController;
import com.chatbot.core.payment.invoice.dto.UpdateInvoiceStatusRequest;
import com.chatbot.core.payment.invoice.mapper.InvoiceMapper;
import com.chatbot.core.payment.invoice.model.Invoice;
import com.chatbot.core.payment.invoice.model.Invoice.InvoiceStatus;
import com.chatbot.core.payment.invoice.repository.InvoiceRepository;
import com.chatbot.core.payment.invoice.security.InvoiceSecurityEvaluator;
import com.chatbot.core.payment.invoice.service.InvoiceService;
import com.chatbot.core.payment.common.context.PaymentContextService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.payment.common.port.PaymentTenantAccessPort;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = InvoiceAuthorizationTest.MethodSecurityTestConfig.class)
class InvoiceAuthorizationTest {

    @Autowired
    private InvoiceController controller;

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private InvoiceSecurityEvaluator invoiceSecurity;

    @Autowired
    private PaymentContextService paymentContextService;

    @Autowired
    private PaymentTenantAccessPort tenantAccessPort;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(9L);
        reset(invoiceService, invoiceSecurity, paymentContextService, tenantAccessPort);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void invoiceOwnerCanReadTheirInvoice() {
        authenticate("ROLE_USER");
        when(invoiceSecurity.canReadInvoice(eq("INV-1"), any())).thenReturn(true);
        when(invoiceService.getInvoiceByNumberAndTenant("INV-1", 9L)).thenReturn(new Invoice());

        assertEquals(HttpStatus.OK, controller.getInvoice("INV-1").getStatusCode());
    }

    @Test
    void userCanReadTheirOwnInvoicesButNotAnotherUsers() {
        authenticate("ROLE_USER");
        when(paymentContextService.extractUserId(any(UserDetails.class))).thenReturn(7L);
        when(invoiceService.getUserInvoices(7L, 9L)).thenReturn(List.of());

        assertEquals(HttpStatus.OK, controller.getUserInvoices(7L).getStatusCode());
        assertThrows(AccessDeniedException.class, () -> controller.getUserInvoices(8L));
    }

    @Test
    void tenantOwnerCanReadTenantInvoices() {
        authenticate("ROLE_USER");
        when(tenantAccessPort.isCurrentUserTenantOwner(9L)).thenReturn(true);
        when(invoiceService.getTenantInvoices(9L)).thenReturn(List.of());

        assertEquals(HttpStatus.OK, controller.getTenantInvoices(9L).getStatusCode());
    }

    @Test
    void managerWithoutTenantOwnershipCannotReadTenantInvoices() {
        authenticate("ROLE_MANAGER");
        when(tenantAccessPort.isCurrentUserTenantOwner(9L)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> controller.getTenantInvoices(9L));
    }

    @Test
    void tenantOwnerCannotChangeInvoiceStatus() {
        authenticate("ROLE_USER");

        assertThrows(AccessDeniedException.class, () -> controller.updateInvoiceStatus(
            "INV-1", new UpdateInvoiceStatusRequest(InvoiceStatus.PAID.name())));
    }

    @Test
    void systemAdminCanChangeInvoiceStatus() {
        authenticate("ROLE_ADMIN");
        when(invoiceService.updateInvoiceStatus("INV-1", InvoiceStatus.PAID)).thenReturn(new Invoice());

        assertEquals(HttpStatus.OK, controller.updateInvoiceStatus(
            "INV-1", new UpdateInvoiceStatusRequest(InvoiceStatus.PAID.name())).getStatusCode());
    }

    @Test
    void invoiceReadEvaluatorAllowsOnlyTenantOwnerOrInvoiceUser() {
        InvoiceRepository repository = mock(InvoiceRepository.class);
        PaymentContextService userResolver = mock(PaymentContextService.class);
        PaymentTenantAccessPort ownerChecker = mock(PaymentTenantAccessPort.class);
        InvoiceSecurityEvaluator evaluator =
            new InvoiceSecurityEvaluator(repository, userResolver, ownerChecker);
        Invoice invoice = new Invoice();
        invoice.setTenantId(9L);
        invoice.setUserId(7L);
        when(repository.findByInvoiceNumber("INV-1")).thenReturn(Optional.of(invoice));
        when(ownerChecker.isCurrentUserTenantOwner(9L)).thenReturn(false);
        UserDetails user = User.withUsername("user@example.com").password("password").authorities("ROLE_USER").build();
        UserDetails anotherUser = User.withUsername("other@example.com").password("password").authorities("ROLE_USER").build();
        when(userResolver.extractUserId(user)).thenReturn(7L);
        when(userResolver.extractUserId(anotherUser)).thenReturn(8L);

        assertTrue(evaluator.canReadInvoice("INV-1", user));
        assertFalse(evaluator.canReadInvoice("INV-1", anotherUser));
        when(ownerChecker.isCurrentUserTenantOwner(9L)).thenReturn(true);
        assertTrue(evaluator.canReadInvoice("INV-1", anotherUser));
    }

    private void authenticate(String role) {
        var authentication = new UsernamePasswordAuthenticationToken(
            User.withUsername("user@example.com").password("password").authorities(role).build(),
            "password",
            List.of(new SimpleGrantedAuthority(role)));
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .setAuthentication(authentication);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class MethodSecurityTestConfig {

        @Bean
        InvoiceService invoiceService() {
            return mock(InvoiceService.class);
        }

        @Bean
        InvoiceMapper invoiceMapper() {
            return mock(InvoiceMapper.class);
        }

        @Bean
        PaymentContextService paymentContextService() {
            return mock(PaymentContextService.class);
        }

        @Bean(name = "paymentTenantAccess")
        PaymentTenantAccessPort paymentTenantAccessPort() {
            return mock(PaymentTenantAccessPort.class);
        }

        @Bean(name = "invoiceSecurity")
        InvoiceSecurityEvaluator invoiceSecurityEvaluator() {
            return mock(InvoiceSecurityEvaluator.class);
        }

        @Bean
        InvoiceController invoiceController(InvoiceService invoiceService, InvoiceMapper invoiceMapper) {
            return new InvoiceController(invoiceService, invoiceMapper);
        }
    }
}
