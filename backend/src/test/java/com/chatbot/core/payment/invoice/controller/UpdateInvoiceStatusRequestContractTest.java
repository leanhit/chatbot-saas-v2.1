package com.chatbot.core.payment.invoice.controller;

import com.chatbot.config.JacksonConfig;
import com.chatbot.core.payment.invoice.dto.InvoiceResponse;
import com.chatbot.core.payment.invoice.dto.UpdateInvoiceStatusRequest;
import com.chatbot.core.payment.invoice.mapper.InvoiceMapper;
import com.chatbot.core.payment.invoice.model.Invoice;
import com.chatbot.core.payment.invoice.model.Invoice.InvoiceStatus;
import com.chatbot.core.payment.invoice.service.InvoiceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UpdateInvoiceStatusRequestContractTest {

    @Test
    void updateStatusKeepsStringStatusFieldAndResponse() throws Exception {
        InvoiceService invoiceService = mock(InvoiceService.class);
        InvoiceMapper invoiceMapper = mock(InvoiceMapper.class);
        Invoice invoice = mock(Invoice.class);
        InvoiceResponse expectedResponse = InvoiceResponse.builder().status("PAID").build();
        when(invoiceService.updateInvoiceStatus("INV-42", InvoiceStatus.PAID)).thenReturn(invoice);
        when(invoiceMapper.toResponse(invoice)).thenReturn(expectedResponse);
        ObjectMapper objectMapper = new JacksonConfig().objectMapper();
        UpdateInvoiceStatusRequest request = objectMapper.readValue(
                "{\"status\":\"PAID\"}", UpdateInvoiceStatusRequest.class);

        ResponseEntity<com.chatbot.shared.dto.ApiResponse<InvoiceResponse>> response =
                new InvoiceController(invoiceService, invoiceMapper)
                        .updateInvoiceStatus("INV-42", request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(expectedResponse, response.getBody().getData());
        verify(invoiceService).updateInvoiceStatus("INV-42", InvoiceStatus.PAID);
    }

    @Test
    void missingStatusPreservesBadRequestBehavior() throws Exception {
        InvoiceService invoiceService = mock(InvoiceService.class);
        ObjectMapper objectMapper = new JacksonConfig().objectMapper();
        UpdateInvoiceStatusRequest request = objectMapper.readValue(
                "{}", UpdateInvoiceStatusRequest.class);

        ResponseEntity<com.chatbot.shared.dto.ApiResponse<InvoiceResponse>> response =
                new InvoiceController(invoiceService, mock(InvoiceMapper.class))
                        .updateInvoiceStatus("INV-42", request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }
}
