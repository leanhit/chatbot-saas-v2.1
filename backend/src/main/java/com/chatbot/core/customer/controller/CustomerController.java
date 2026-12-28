package com.chatbot.core.customer.controller;

import com.chatbot.core.customer.dto.CustomerResponse;
import com.chatbot.core.customer.dto.CustomerStatsResponse;
import com.chatbot.core.customer.service.CustomerService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ErrorCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/customers")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Customer Management", description = "APIs for customer data management and stats")
public class CustomerController {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "psid", "name", "createdAt", "updatedAt");

    private final CustomerService customerService;
    private final TenantPermissionValidator permissionValidator;

    private void requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access customers");
        }
    }

    private Pageable buildPageable(int page, int size, String sort, String direction) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("page must be >= 0 and size must be between 1 and " + MAX_PAGE_SIZE);
        }
        String safeSort = ALLOWED_SORT_FIELDS.contains(sort) ? sort : "updatedAt";
        Sort.Direction sortDirection = Sort.Direction.fromOptionalString(direction.toUpperCase())
                .orElse(Sort.Direction.DESC);
        return PageRequest.of(page, size, Sort.by(sortDirection, safeSort));
    }

    @GetMapping
    @Operation(summary = "Get all customers with pagination")
    public ResponseEntity<ApiResponse<Page<CustomerResponse>>> getCustomers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt") String sort,
            @RequestParam(defaultValue = "desc") String direction) {
        requireActiveMember();
        Pageable pageable = buildPageable(page, size, sort, direction);
        return ResponseEntity.ok(ApiResponse.success(customerService.getCustomers(pageable)));
    }

    @GetMapping("/{psid}")
    @Operation(summary = "Get customer details by PSID")
    public ResponseEntity<ApiResponse<CustomerResponse>> getCustomerByPsid(@PathVariable String psid) {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(customerService.getCustomerByPsid(psid)));
    }

    @GetMapping("/search")
    @Operation(summary = "Search customers by keyword")
    public ResponseEntity<ApiResponse<Page<CustomerResponse>>> searchCustomers(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireActiveMember();
        Pageable pageable = buildPageable(page, size, "updatedAt", "desc");
        return ResponseEntity.ok(ApiResponse.success(customerService.searchCustomers(keyword, pageable)));
    }

    @GetMapping("/status/{status}")
    @Operation(summary = "Get customers by status")
    public ResponseEntity<ApiResponse<Page<CustomerResponse>>> getCustomersByStatus(
            @PathVariable String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireActiveMember();
        Pageable pageable = buildPageable(page, size, "updatedAt", "desc");
        return ResponseEntity.ok(ApiResponse.success(customerService.getCustomersByStatus(status, pageable)));
    }

    @GetMapping("/stats")
    @Operation(summary = "Get customer statistics summary")
    public ResponseEntity<ApiResponse<CustomerStatsResponse>> getCustomerStats() {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(customerService.getCustomerStats()));
    }

    @GetMapping("/statuses")
    @Operation(summary = "Get list of available customer statuses")
    public ResponseEntity<ApiResponse<List<String>>> getAvailableStatuses() {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(customerService.getAvailableStatuses()));
    }
}
