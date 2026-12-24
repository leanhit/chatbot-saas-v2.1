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
    @PreAuthorize("hasRole('SYSTEM_ADMIN') or @invoiceSecurity.canReadInvoice(#invoiceNumber, principal)")
    @Operation(
        summary = "Get invoice by number",
        description = "Get a specific invoice by its invoice number"
    )
    public ResponseEntity<ApiResponse<InvoiceResponse>> getInvoice(@PathVariable String invoiceNumber) {
        log.info("📄 Fetching invoice: {}", invoiceNumber);

        try {
            Long tenantId = TenantContext.getTenantId();
            Invoice invoice = tenantId == null
                ? invoiceService.getInvoiceByNumber(invoiceNumber)
                : invoiceService.getInvoiceByNumberAndTenant(invoiceNumber, tenantId);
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
    @PreAuthorize("hasRole('SYSTEM_ADMIN') or #userId == @paymentContextService.extractUserId(principal) or @tenantSecurity.isTenantOwner(T(com.chatbot.core.tenant.infra.TenantContext).getTenantId())")
    @Operation(
        summary = "Get user invoices",
        description = "Get all invoices for a specific user"
    )
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> getUserInvoices(@PathVariable Long userId) {
        log.info("📄 Fetching invoices for user: {}", userId);

        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.status(403).body(ApiResponse.error("Tenant context required"));
        }
        List<InvoiceResponse> invoices = invoiceService.getUserInvoices(userId, tenantId)
                .stream().map(invoiceMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(invoices));
    }

    /**
     * Get invoices for tenant
     */
    @GetMapping("/tenant/{tenantId}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN') or @tenantSecurity.isTenantOwner(#tenantId)")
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
     * Update invoice status - SYSTEM_ADMIN only
     */
    @PutMapping("/{invoiceNumber}/status")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(
        summary = "Update invoice status (SYSTEM_ADMIN)",
        description = "Update invoice status - SYSTEM_ADMIN only"
    )
    public ResponseEntity<ApiResponse<InvoiceResponse>> updateInvoiceStatus(
            @PathVariable String invoiceNumber,
            @RequestBody UpdateInvoiceStatusRequest request) {

        log.info("📄 Updating invoice status: {}", invoiceNumber);

        try {
            InvoiceStatus status = InvoiceStatus.valueOf(request.status());
            Long tenantId = TenantContext.getTenantId();
            Invoice invoice = tenantId == null
                    ? invoiceService.updateInvoiceStatus(invoiceNumber, status)
                    : invoiceService.updateInvoiceStatus(invoiceNumber, tenantId, status);
            return ResponseEntity.ok(ApiResponse.success(invoiceMapper.toResponse(invoice)));
        } catch (Exception e) {
            log.error("❌ Failed to update invoice status: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Delete invoice - SYSTEM_ADMIN only
     */
    @DeleteMapping("/{invoiceNumber}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(
        summary = "Delete invoice (SYSTEM_ADMIN)",
        description = "Delete an invoice - SYSTEM_ADMIN only"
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
