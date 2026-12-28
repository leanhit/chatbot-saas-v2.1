package com.chatbot.spokes.minio.image.fileMetadata.controller;

import com.chatbot.spokes.minio.image.fileMetadata.dto.FileResponse;
import com.chatbot.spokes.minio.image.fileMetadata.service.FileMetadataService;
import com.chatbot.spokes.minio.image.fileMetadata.dto.FileRequest;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;  

import java.util.List;

import lombok.extern.slf4j.Slf4j;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/images")
@Slf4j
public class FileMetadataController {

    private final FileMetadataService fileMetadataService;
    private final TenantPermissionValidator permissionValidator;

    public FileMetadataController(FileMetadataService fileMetadataService,
                                  TenantPermissionValidator permissionValidator) {
        this.fileMetadataService = fileMetadataService;
        this.permissionValidator = permissionValidator;
    }

    private void requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "You are not an active member of this tenant");
        }
    }

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can manage files");
        }
    }

    /**
     * Upload một hoặc nhiều file hoặc URL.
     * - Lấy thông tin user từ token (email)
     * - Validate: phải có ít nhất 1 file hoặc 1 URL
     * - Trả về danh sách các FileResponse đã lưu
     */
    @PostMapping
    public ResponseEntity<ApiResponse<List<FileResponse>>> handleUpload(
            @Validated @ModelAttribute FileRequest requestDto,
            Authentication authentication) throws Exception {
        requireOwnerOrEditor();
        String email = authentication != null ? authentication.getName() : null;
        if (email == null) {
            throw new IllegalArgumentException("Không tìm thấy thông tin người dùng từ token");
        }

        if ((requestDto.files() == null || requestDto.files().isEmpty())
                && (requestDto.urls() == null || requestDto.urls().isEmpty())) {
            throw new IllegalArgumentException("Phải có ít nhất một file hoặc một URL.");
        }

        return ResponseEntity.ok(ApiResponse.success(fileMetadataService.processUploadRequest(requestDto, email)));
    }

    /**
     * Lấy danh sách file (có phân trang)
     * @param page: số trang (bắt đầu từ 0)
     * @param size: số phần tử/trang
     * @return Page<FileResponse>
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Page<FileResponse>>> getAllFiles(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(fileMetadataService.getAllFiles(PageRequest.of(page, size))));
    }

    /**
     * Xóa file theo ID
     * @param id: ID file
     * @return 200 nếu xóa thành công, 404 nếu không tìm thấy
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteFile(@PathVariable String id) {
        requireOwnerOrEditor();
        boolean deleted = fileMetadataService.deleteFileById(id);
        if (deleted) {
            return ResponseEntity.ok().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Cập nhật metadata file (name, description, tags, category…)
     * @param id: ID file
     * @param requestDto: dữ liệu metadata mới
     * @return FileResponse mới nếu cập nhật thành công, 404 nếu không tìm thấy
     */
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<FileResponse>> updateFile(
            @PathVariable String id,
            @Validated @RequestBody FileRequest requestDto) {
        requireOwnerOrEditor();
        FileResponse updatedFile = fileMetadataService.updateFile(id, requestDto);
        if (updatedFile != null) {
            return ResponseEntity.ok(ApiResponse.success(updatedFile));
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Serve file content through backend to avoid CORS issues
     * @param id: File ID
     * @return File content as ResponseEntity
     */
    @GetMapping("/{id}/content")
    public ResponseEntity<byte[]> getFileContent(@PathVariable String id) {
        requireActiveMember();
        try {
            byte[] fileContent = fileMetadataService.getFileContentForTenant(id);
            if (fileContent != null) {
                return ResponseEntity.ok()
                    .header("Content-Type", "image/jpeg") // Adjust based on file type
                    .header("X-Content-Type-Options", "nosniff")
                    .header("Cache-Control", "max-age=3600")
                    .body(fileContent);
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            // Log the error for debugging
            log.error("Error serving file by ID: {}, error: {}", id, e.getMessage(), e);
            // Return 404 without triggering GlobalExceptionHandler to avoid content-type conflict
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Public endpoint for avatar images by filename (no authentication required)
     * @param filename: Filename
     * @return File content as ResponseEntity
     */
    @GetMapping("/public/filename/{filename}/content")
    public ResponseEntity<byte[]> getPublicFileContentByFilename(@PathVariable String filename) {
        try {
            byte[] fileContent = fileMetadataService.getFileContentByFilename(filename);
            if (fileContent != null) {
                return ResponseEntity.ok()
                    .header("Content-Type", "image/jpeg") // Adjust based on file type
                    .header("X-Content-Type-Options", "nosniff")
                    .header("Cache-Control", "max-age=3600")
                    .body(fileContent);
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            // Log the error for debugging
            log.error("Error serving public file by filename: {}, error: {}", filename, e.getMessage(), e);
            // Return 404 without triggering GlobalExceptionHandler to avoid content-type conflict
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Public endpoint for avatar images (no authentication required)
     * @param id: File ID
     * @return File content as ResponseEntity
     */
    @GetMapping("/public/{id}/content")
    public ResponseEntity<byte[]> getPublicFileContent(@PathVariable String id) {
        try {
            byte[] fileContent = fileMetadataService.getFileContent(id);
            if (fileContent != null) {
                return ResponseEntity.ok()
                    .header("Content-Type", "image/jpeg") // Adjust based on file type
                    .header("X-Content-Type-Options", "nosniff")
                    .header("Cache-Control", "max-age=3600")
                    .body(fileContent);
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            // Log the error for debugging
            log.error("Error serving public file by ID: {}, error: {}", id, e.getMessage(), e);
            // Return 404 without triggering GlobalExceptionHandler to avoid content-type conflict
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Cập nhật file thực tế (upload lại) kèm metadata nếu có
     * @param id: ID file
     * @param requestDto: dữ liệu file mới (multipart/form-data)
     * @return FileResponse sau khi cập nhật
     */
    @PutMapping("/{id}/file")
    public ResponseEntity<ApiResponse<FileResponse>> updateFileContent(
            @PathVariable String id,
            @ModelAttribute FileRequest requestDto) throws Exception {
        requireOwnerOrEditor();
        FileResponse updatedFile = fileMetadataService.updateFileContent(id, requestDto);
        return ResponseEntity.ok(ApiResponse.success(updatedFile));
    }

}
