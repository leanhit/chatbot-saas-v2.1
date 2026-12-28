package com.chatbot.spokes.minio.image.category.controller;

import lombok.RequiredArgsConstructor;
import com.chatbot.spokes.minio.image.category.dto.CategoryRequest;
import com.chatbot.spokes.minio.image.category.dto.CategoryResponse;
import com.chatbot.spokes.minio.image.category.service.CategoryService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.UUID;
import java.util.List;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/categories")
public @RequiredArgsConstructor
class CategoryController {


    private final CategoryService categoryService;
    private final TenantPermissionValidator permissionValidator;

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can modify categories");
        }
    }

    private void requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "You are not an active member of this tenant");
        }
    }

    // READ (Đọc tất cả danh mục)
    @GetMapping
    public List<CategoryResponse> getAllCategories() {
        requireActiveMember();
        return categoryService.getAllCategories();
    }

    // READ (Đọc một danh mục theo ID)
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CategoryResponse>> getCategoryById(@PathVariable UUID id) {
        requireActiveMember();
        return categoryService.getCategoryDtoById(id) // Thay đổi ở đây
                .map(dto -> ResponseEntity.ok(ApiResponse.success(dto)))
                .orElse(ResponseEntity.notFound().build());
    }

    // CREATE (Tạo một danh mục mới)
    @PostMapping
    public ResponseEntity<ApiResponse<CategoryResponse>> createCategory(@Valid @RequestBody CategoryRequest requestDto) {
        requireOwnerOrEditor();
        try {
            CategoryResponse createdCategory = categoryService.createCategory(requestDto);
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(createdCategory));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error("Request failed", null));
        }
    }

    // UPDATE (Cập nhật một danh mục)
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CategoryResponse>> updateCategory(@PathVariable UUID id, @Valid @RequestBody CategoryRequest requestDto) {
        requireOwnerOrEditor();
        try {
            CategoryResponse updatedCategory = categoryService.updateCategory(id, requestDto);
            return ResponseEntity.ok(ApiResponse.success(updatedCategory));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    // DELETE (Xóa một danh mục)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCategory(@PathVariable UUID id) {
        requireOwnerOrEditor();
        try {
            categoryService.deleteCategory(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }
}