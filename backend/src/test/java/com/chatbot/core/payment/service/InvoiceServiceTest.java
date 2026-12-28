package com.chatbot.core.payment.service;

import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.invoice.model.Invoice;
import com.chatbot.core.payment.invoice.repository.InvoiceRepository;
import com.chatbot.core.payment.invoice.service.InvoiceService;
import com.chatbot.core.payment.invoice.port.InvoicePaymentPort;
import com.chatbot.core.payment.invoice.port.InvoicePlanPort;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.profile.UserProfile;
import com.chatbot.core.user.repository.UserProfileRepository;
import com.chatbot.core.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InvoiceServiceTest {
    private InvoiceRepository invoiceRepository;
    private InvoicePaymentPort invoicePaymentPort;
    private UserRepository userRepository;
    private UserProfileRepository userProfileRepository;
    private InvoicePlanPort invoicePlanPort;
    private InvoiceService invoiceService;

    @BeforeEach
    void setUp() {
        invoiceRepository = mock(InvoiceRepository.class);
        invoicePaymentPort = mock(InvoicePaymentPort.class);
        userRepository = mock(UserRepository.class);
        userProfileRepository = mock(UserProfileRepository.class);
        invoicePlanPort = mock(InvoicePlanPort.class);
        invoiceService = new InvoiceService(
            invoiceRepository,
            mock(PaymentAuditService.class),
            invoicePaymentPort,
            userRepository,
            userProfileRepository,
            invoicePlanPort
        );
    }

    @Test
    void generatesInvoiceUsingPaymentAndRealUserDetails() {
        LocalDateTime paidAt = LocalDateTime.of(2026, 12, 22, 10, 0);
        SimplePayment payment = SimplePayment.builder()
            .id(71L)
            .referenceCode("PAYABC123DEF456")
            .userId(12L)
            .tenantId(5L)
            .amount(new BigDecimal("200000"))
            .status(PaymentStatus.COMPLETED)
            .build();
        User user = User.builder().id(12L).email("anh@example.test").build();
        UserProfile profile = UserProfile.builder().fullName("Le The Anh").build();

        when(invoiceRepository.existsByPaymentReferenceAndTenantId("PAYABC123DEF456", 5L))
            .thenReturn(false);
        when(invoicePaymentPort.findByReferenceCode("PAYABC123DEF456"))
            .thenReturn(Optional.of(new InvoicePaymentPort.PaymentSnapshot(
                payment.getId(),
                payment.getUserId(),
                payment.getTenantId(),
                payment.getAmount(),
                payment.getStatus().name())));
        when(userRepository.findById(12L)).thenReturn(Optional.of(user));
        when(userProfileRepository.findByUserId(12L)).thenReturn(Optional.of(profile));
        when(invoicePlanPort.findPackageName("pro")).thenReturn(Optional.of("Pro"));
        when(invoiceRepository.count()).thenReturn(4L);
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Invoice invoice = invoiceService.generateInvoice(
            "PAYABC123DEF456",
            12L,
            5L,
            new BigDecimal("200000"),
            "VND",
            "pro",
            paidAt
        );

        assertEquals(71L, invoice.getPaymentId());
        assertEquals("anh@example.test", invoice.getUserEmail());
        assertEquals("Le The Anh", invoice.getUserName());
        assertEquals("Pro", invoice.getPackageName());
        verify(invoiceRepository).save(invoice);
    }
}
