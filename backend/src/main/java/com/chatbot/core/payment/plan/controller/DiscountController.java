package com.chatbot.core.payment.plan.controller;

import com.chatbot.core.payment.plan.dto.DiscountRequest;
import com.chatbot.core.payment.plan.dto.DiscountResponse;
import com.chatbot.core.payment.plan.dto.DiscountValidationRequest;
import com.chatbot.core.payment.plan.model.Discount;
import com.chatbot.core.payment.plan.service.DiscountService;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping({"/api/payment/discounts", "/api/v1/discounts", "/api/discounts"})
@RequiredArgsConstructor
@Slf4j
@Validated
@Tag(name = "Discount Management", description = "Discount management endpoints")
public class DiscountController {

    private final DiscountService discountService;
    private final com.chatbot.core.payment.plan.mapper.DiscountMapper discountMapper;
    private final PaymentContextService paymentContextService;

    /**
     * Get all active discounts
     */
    @GetMapping("/active")
    @Operation(
        summary = "Get active discounts",
        description = "Get all active discounts"
    )
    public ResponseEntity<ApiResponse<List<DiscountResponse>>> getActiveDiscounts() {
        log.info("🎟️ Fetching active discounts");
        
        List<Discount> discounts = discountService.getActiveDiscounts();
        List<DiscountResponse> responses = discounts.stream()
                .map(discountMapper::toResponse)
                .toList();
        
        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    /**
     * Validate discount (GET)
     */
    @GetMapping("/validate")
    @PreAuthorize("isAuthenticated()")
    @Operation(
        summary = "Validate discount (GET)",
        description = "Validate a discount code for the authenticated user; any supplied user ID is ignored"
    )
    public ResponseEntity<ApiResponse<Map<String, Object>>> validateDiscountGet(
            @RequestParam @NotBlank String code,
            @RequestParam @Positive BigDecimal amount,
            @RequestParam(required = false) String packageId,
            @AuthenticationPrincipal UserDetails userDetails) {

        log.info("🎟️ Validating discount GET: {} for amount: {}", code, amount);

        Long effectiveUserId = paymentContextService.extractUserId(userDetails);
        var result = discountService.validateDiscount(code, effectiveUserId, amount, packageId);

        if (result.isValid()) {
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "valid", true,
                "discountAmount", result.getDiscountAmount(),
                "finalAmount", result.getFinalAmount(),
                "discount", discountMapper.toResponse(result.getDiscount())
            )));
        } else {
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "valid", false,
                "error", result.getErrorMessage() != null ? result.getErrorMessage() : "Invalid discount"
            )));
        }
    }

    /**
     * Validate discount (POST)
     */
    @PostMapping("/validate")
    @PreAuthorize("isAuthenticated()")
    @Operation(
        summary = "Validate discount (POST)",
        description = "Validate a discount code for the authenticated user; request userId is ignored"
    )
    public ResponseEntity<ApiResponse<Map<String, Object>>> validateDiscount(
            @Valid @RequestBody DiscountValidationRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        String code = request.code();
        Long userId = paymentContextService.extractUserId(userDetails);
        BigDecimal amount = request.amount();
        String packageId = request.packageId();
        
        log.info("🎟️ Validating discount POST: {} for user: {}, amount: {}", code, userId, amount);
        
        var result = discountService.validateDiscount(code, userId, amount, packageId);
        
        if (result.isValid()) {
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "valid", true,
                "discountAmount", result.getDiscountAmount(),
                "finalAmount", result.getFinalAmount(),
                "discount", discountMapper.toResponse(result.getDiscount())
            )));
        } else {
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "valid", false,
                "error", result.getErrorMessage() != null ? result.getErrorMessage() : "Invalid discount"
            )));
        }
    }

    /**
     * Get discount by code
     */
    @GetMapping("/{code}")
    @Operation(
        summary = "Get discount by code",
        description = "Get a specific discount by its code"
    )
    public ResponseEntity<ApiResponse<DiscountResponse>> getDiscount(@PathVariable String code) {
        log.info("🎟️ Fetching discount: {}", code);
        
        return discountService.getDiscountByCode(code)
                .map(discountMapper::toResponse)
                .map(dto -> ResponseEntity.ok(ApiResponse.success(dto)))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Create new discount - Admin only
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Create discount (Admin)",
        description = "Create a new discount - Admin only"
    )
    public ResponseEntity<ApiResponse<DiscountResponse>> createDiscount(@Valid @RequestBody DiscountRequest request) {
        log.info("🎟️ Creating new discount: {}", request.code());
        
        try {
            Discount discount = discountMapper.toEntity(request);
            
            Discount created = discountService.createDiscount(discount);
            return ResponseEntity.ok(ApiResponse.success(discountMapper.toResponse(created)));
        } catch (Exception e) {
            log.error("❌ Failed to create discount: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Update discount - Admin only
     */
    @PutMapping("/{code}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Update discount (Admin)",
        description = "Update an existing discount - Admin only"
    )
    public ResponseEntity<ApiResponse<DiscountResponse>> updateDiscount(
            @PathVariable String code,
            @Valid @RequestBody DiscountRequest request) {
        log.info("🎟️ Updating discount: {}", code);
        
        try {
            Discount discount = discountMapper.toUpdateEntity(request);
            
            Discount updated = discountService.updateDiscount(code, discount);
            return ResponseEntity.ok(ApiResponse.success(discountMapper.toResponse(updated)));
        } catch (Exception e) {
            log.error("❌ Failed to update discount: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Delete discount - Admin only
     */
    @DeleteMapping("/{code}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Delete discount (Admin)",
        description = "Delete a discount - Admin only"
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> deleteDiscount(@PathVariable String code) {
        log.info("🗑️ Deleting discount: {}", code);
        
        try {
            discountService.deleteDiscount(code);
            return ResponseEntity.ok(ApiResponse.success(Map.of("message", "Discount deleted successfully")));
        } catch (Exception e) {
            log.error("❌ Failed to delete discount: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Deactivate expired discounts - Admin only
     */
    @PostMapping("/deactivate-expired")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Deactivate expired discounts (Admin)",
        description = "Deactivate all expired discounts - Admin only"
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> deactivateExpiredDiscounts() {
        log.info("🎟️ Deactivating expired discounts");
        
        discountService.deactivateExpiredDiscounts();
        return ResponseEntity.ok(ApiResponse.success(Map.of("message", "Expired discounts deactivated successfully")));
    }
}
