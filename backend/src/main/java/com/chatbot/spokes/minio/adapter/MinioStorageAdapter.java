package com.chatbot.spokes.minio.adapter;

import com.chatbot.shared.exceptions.BaseException;
import com.chatbot.shared.exceptions.ErrorCode;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.shared.storage.StorageService;
import com.chatbot.spokes.minio.image.category.dto.CategoryRequest;
import com.chatbot.spokes.minio.image.category.dto.CategoryResponse;
import com.chatbot.spokes.minio.image.category.model.Category;
import com.chatbot.spokes.minio.image.category.service.CategoryService;
import com.chatbot.spokes.minio.image.fileMetadata.dto.FileRequest;
import com.chatbot.spokes.minio.image.fileMetadata.dto.FileResponse;
import com.chatbot.spokes.minio.image.fileMetadata.service.FileMetadataService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class MinioStorageAdapter implements StorageService {

    private final FileMetadataService fileMetadataService;
    private final CategoryService categoryService;

    @Override
    public String uploadUserAvatar(Long userId, String userEmail, MultipartFile file) {
        try {
            log.info("🔄 [MinIO Adapter] Uploading user avatar for userId: {}", userId);
            
            Category avatarCategory = getOrCreateCategory("avatar", "User avatar images");

            FileRequest fileRequest = FileRequest.builder()
            .categoryId(avatarCategory.getId())
            .title("Avatar for user " + userId)
            .description("User avatar uploaded from profile")
            .tags(List.of("avatar", "user"))
            .files(List.of(file))
            .build();

            List<FileResponse> uploadedFiles = fileMetadataService.processUploadRequest(fileRequest, userEmail);
            if (uploadedFiles.isEmpty()) {
                throw new BaseException(ErrorCode.CANNOT_UPLOAD_AVATAR, "Cannot upload avatar");
            }

            return uploadedFiles.get(0).fileUrl();
        } catch (Exception e) {
            log.error("❌ [MinIO Adapter] Failed to upload avatar for userId: {}", userId, e);
            throw new RuntimeException("Failed to upload avatar: " + e.getMessage(), e);
        }
    }

    @Override
    public String uploadTenantLogo(Long tenantId, String userEmail, MultipartFile file) {
        try {
            log.info("🔄 [MinIO Adapter] Uploading tenant logo for tenantId: {}", tenantId);
            
            // Clear tenant context to fetch/create global category
            TenantContext.clear();
            Category logoCategory = getOrCreateCategory("tenant-logo", "Tenant logo images");

            // Set tenant context for file upload
            TenantContext.setTenantId(tenantId);

            FileRequest fileRequest = FileRequest.builder()
            .categoryId(logoCategory.getId())
            .title("Tenant logo")
            .description("Tenant logo uploaded from profile")
            .tags(List.of("tenant", "logo"))
            .files(List.of(file))
            .build();

            List<FileResponse> uploadedFiles = fileMetadataService.processUploadRequest(fileRequest, userEmail);
            if (uploadedFiles.isEmpty()) {
                throw new BaseException(ErrorCode.CANNOT_UPLOAD_LOGO, "Cannot upload tenant logo");
            }

            return uploadedFiles.get(0).fileUrl();
        } catch (Exception e) {
            log.error("❌ [MinIO Adapter] Failed to upload logo for tenantId: {}", tenantId, e);
            throw new BaseException(ErrorCode.CANNOT_UPDATE_LOGO, "Cannot update tenant logo: " + e.getMessage(), e);
        }
    }

    private Category getOrCreateCategory(String name, String description) {
        List<CategoryResponse> categories = categoryService.getAllCategoriesGlobal();
        Optional<Category> existingCategory = categories.stream()
                .filter(cat -> name.equals(cat.name()))
                .findFirst()
                .map(catDto -> categoryService.getCategoryById(catDto.id()).orElse(null));

        if (existingCategory.isPresent() && existingCategory.get() != null) {
            return existingCategory.get();
        }

        CategoryRequest categoryRequest = CategoryRequest.builder()
                .name(name)
                .description(description)
                .build();
        CategoryResponse newCategoryDto = categoryService.createCategoryGlobal(categoryRequest);
        return categoryService.getCategoryById(newCategoryDto.id())
                .orElseThrow(() -> new BaseException(ErrorCode.CANNOT_CREATE_AVATAR_CATEGORY, "Cannot create category: " + name));
    }
}
