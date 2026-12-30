package com.chatbot.spokes.minio.image.category.service;

import lombok.RequiredArgsConstructor;
import com.chatbot.spokes.minio.image.category.dto.CategoryRequest;
import com.chatbot.spokes.minio.image.category.dto.CategoryResponse;
import com.chatbot.spokes.minio.image.category.model.Category; // Correct import for Category model
import com.chatbot.spokes.minio.image.category.repository.CategoryRepository;
import com.chatbot.spokes.minio.image.category.mapper.CategoryMapper;
import com.chatbot.core.kernel.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;

@Service
public @RequiredArgsConstructor
class CategoryService {


    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;
    
    // --- CREATE ---
    @Transactional("minioTransactionManager")
    public CategoryResponse createCategory(CategoryRequest requestDto) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context khi tạo danh mục");
        }
        
        if (categoryRepository.findByNameAndTenantId(requestDto.name(), tenantId).isPresent()) {
            throw new IllegalArgumentException("Danh mục đã tồn tại với tên: " + requestDto.name());
        }
        Category newCategory = new Category();
        newCategory.setName(requestDto.name());
        newCategory.setDescription(requestDto.description());
        // tenantId sẽ được tự động gán trong @PrePersist của BaseTenantEntity
        Category savedCategory = categoryRepository.save(newCategory);
        return categoryMapper.toResponse(savedCategory);
    }

    // --- CREATE GLOBAL (no tenant context) ---
    @Transactional("minioTransactionManager")
    public CategoryResponse createCategoryGlobal(CategoryRequest requestDto) {
        // Check if global category already exists
        if (categoryRepository.findByNameAndTenantIdIsNull(requestDto.name()).isPresent()) {
            throw new IllegalArgumentException("Danh mục global đã tồn tại với tên: " + requestDto.name());
        }
        Category newCategory = new Category();
        newCategory.setName(requestDto.name());
        newCategory.setDescription(requestDto.description());
        newCategory.setTenantId(null); // Explicitly set to null for global category
        Category savedCategory = categoryRepository.save(newCategory);
        return categoryMapper.toResponse(savedCategory);
    }

    // --- READ all ---
    public List<CategoryResponse> getAllCategories() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context khi lấy danh sách danh mục");
        }
        
        return categoryRepository.findAllByTenantId(tenantId).stream()
            .map(categoryMapper::toResponse)
            .collect(Collectors.toList());
    }

    // --- READ all GLOBAL (no tenant context) ---
    public List<CategoryResponse> getAllCategoriesGlobal() {
        return categoryRepository.findAllByTenantIdIsNull().stream()
            .map(categoryMapper::toResponse)
            .collect(Collectors.toList());
    }

    // --- READ by ID (DTO cho client) ---
    public Optional<CategoryResponse> getCategoryDtoById(UUID id) {
        Long tenantId = TenantContext.getTenantId();
        return categoryRepository.findById(id)
                .filter(category -> isVisibleToTenant(category, tenantId))
                .map(categoryMapper::toResponse);
    }

    private boolean isVisibleToTenant(Category category, Long tenantId) {
        // Global categories (tenantId == null) are visible to everyone;
        // tenant categories only to their own tenant. No tenant context → internal call, allow.
        if (tenantId == null) {
            return true;
        }
        return category.getTenantId() == null || category.getTenantId().equals(tenantId);
    }

    // --- READ by ID (Entity cho nội bộ Service) ---
    public Optional<Category> getCategoryById(UUID id) {
        Long tenantId = TenantContext.getTenantId();
        return categoryRepository.findById(id)
                .filter(category -> isVisibleToTenant(category, tenantId));
    }
    
    // --- UPDATE ---
    @Transactional("minioTransactionManager")
    public CategoryResponse updateCategory(UUID id, CategoryRequest requestDto) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context khi cập nhật danh mục");
        }
        
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy danh mục với id: " + id));
        
        // Kiểm tra xem category có thuộc tenant hiện tại không
        if (category.getTenantId() == null || !category.getTenantId().equals(tenantId)) {
            throw new RuntimeException("Không có quyền cập nhật danh mục này");
        }
        
        category.setName(requestDto.name());
        category.setDescription(requestDto.description());
        category.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
        
        Category updatedCategory = categoryRepository.save(category);
        return categoryMapper.toResponse(updatedCategory);
    }

    // --- DELETE ---
    @Transactional("minioTransactionManager")
    public void deleteCategory(UUID id) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context khi xóa danh mục");
        }
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy danh mục với id: " + id));
        if (category.getTenantId() == null || !category.getTenantId().equals(tenantId)) {
            throw new RuntimeException("Không có quyền xóa danh mục này");
        }
        categoryRepository.delete(category);
    }
}
