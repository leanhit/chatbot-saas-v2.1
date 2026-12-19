package com.chatbot.core.payment.invoice.controller;

import com.chatbot.core.payment.invoice.dto.InvoiceResponse;
import com.chatbot.core.payment.invoice.dto.UpdateInvoiceStatusRequest;
import com.chatbot.core.payment.invoice.model.Invoice;
import com.chatbot.core.payment.invoice.model.Invoice.InvoiceStatus;
import com.chatbot.core.payment.invoice.service.InvoiceService;
import com.chatbot.core.tenant.infra.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping({"/api/payment/invoices", "/api/v1/invoices", "/api/invoices"})
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Invoice Management", description = "Invoice management endpoints")
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final com.chatbot.core.payment.invoice.mapper.InvoiceMapper invoiceMapper;

    /**
     * Get invoice by invoice number
     */
    @GetMapping("/{invoiceNumber}")
    @Operation(
        summary = "Get invoice by number",
        description = "Get a specific invoice by its invoice number"
    )
    public ResponseEntity<ApiResponse<InvoiceResponse>> getInvoice(@PathVariable String invoiceNumber) {
        log.info("📄 Fetching invoice: {}", invoiceNumber);

        try {
            Invoice invoice = invoiceService.getInvoiceByNumberAndTenant(invoiceNumber, TenantContext.getTenantId());
            return ResponseEntity.ok(ApiResponse.success(invoiceMapper.toResponse(invoice)));
        } catch (Exception e) {
            log.error("❌ Failed to fetch invoice: {}", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Get invoices for current user
     */
    @GetMapping("/user/{userId}")
    @Operation(
        summary = "Get user invoices",
        description = "Get all invoices for a specific user"
    )
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> getUserInvoices(@PathVariable Long userId) {
        log.info("📄 Fetching invoices for user: {}", userId);

        List<InvoiceResponse> invoices = invoiceService.getUserInvoices(userId, TenantContext.getTenantId())
                .stream().map(invoiceMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(invoices));
    }

    /**
     * Get invoices for tenant
     */
    @GetMapping("/tenant/{tenantId}")
    @Operation(
        summary = "Get tenant invoices",
        description = "Get all invoices for a specific tenant"
    )
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> getTenantInvoices(@PathVariable Long tenantId) {
        log.info("📄 Fetching invoices for tenant: {}", tenantId);

        Long contextTenantId = TenantContext.getTenantId();
        if (contextTenantId == null || !contextTenantId.equals(tenantId)) {
            return ResponseEntity.status(403).build();
        }

        List<InvoiceResponse> invoices = invoiceService.getTenantInvoices(tenantId)
                .stream().map(invoiceMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(invoices));
    }

    /**
     * Update invoice status - Admin only
     */
    @PutMapping("/{invoiceNumber}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Update invoice status (Admin)",
        description = "Update invoice status - Admin only"
    )
    public ResponseEntity<ApiResponse<InvoiceResponse>> updateInvoiceStatus(
            @PathVariable String invoiceNumber,
            @RequestBody UpdateInvoiceStatusRequest request) {

        log.info("📄 Updating invoice status: {}", invoiceNumber);

        try {
            InvoiceStatus status = InvoiceStatus.valueOf(request.status());
            Invoice invoice = invoiceService.updateInvoiceStatus(invoiceNumber, status);
            return ResponseEntity.ok(ApiResponse.success(invoiceMapper.toResponse(invoice)));
        } catch (Exception e) {
            log.error("❌ Failed to update invoice status: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Delete invoice - Admin only
     */
    @DeleteMapping("/{invoiceNumber}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Delete invoice (Admin)",
        description = "Delete an invoice - Admin only"
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> deleteInvoice(@PathVariable String invoiceNumber) {
        log.info("🗑️ Deleting invoice: {}", invoiceNumber);

        try {
            Long tenantId = TenantContext.getTenantId();
            if (tenantId != null) {
                invoiceService.deleteInvoice(invoiceNumber, tenantId);
            } else {
                invoiceService.deleteInvoice(invoiceNumber);
            }
            return ResponseEntity.ok(ApiResponse.success(Map.of("message", "Invoice deleted successfully")));
        } catch (Exception e) {
            log.error("❌ Failed to delete invoice: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }
}
