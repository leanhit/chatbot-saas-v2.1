package com.chatbot.spokes.minio.image.fileMetadata.service;

import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.AuthRepository;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.spokes.minio.image.category.model.Category;
import com.chatbot.spokes.minio.image.category.service.CategoryService;
import com.chatbot.spokes.minio.image.fileMetadata.dto.FileRequest;
import com.chatbot.spokes.minio.image.fileMetadata.dto.FileResponse;
import com.chatbot.spokes.minio.image.fileMetadata.model.FileMetadata;
import com.chatbot.spokes.minio.image.fileMetadata.repository.FileMetadataRepository;
import com.chatbot.spokes.minio.image.fileMetadata.mapper.FileMetadataMapper;
import io.minio.*;
import io.minio.errors.MinioException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.URL;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import io.minio.RemoveObjectArgs;
import com.chatbot.shared.storage.UploadSafetyValidator;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
public class FileMetadataService {

    private final MinioClient minioClient;
    private final FileMetadataRepository fileMetadataRepository;
    private final CategoryService categoryService;
    private final AuthRepository authRepository;
    private final FileMetadataMapper fileMetadataMapper;
    private final UploadSafetyValidator uploadSafetyValidator;

    @Value("${app.integrations.minio.endpoint}")
    private String minioUrl;

    @Value("${app.integrations.minio.bucket}")
    private String bucketName;

    private final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB
    private final String[] ALLOWED_CONTENT_TYPES = {"image/jpeg", "image/png", "image/webp", "image/gif"};

    private static final Logger log = LoggerFactory.getLogger(FileMetadataService.class);

    @Transactional("minioTransactionManager")
    public List<FileResponse> processUploadRequest(FileRequest request, String email) throws Exception {
        if ((request.files() == null || request.files().isEmpty())
                && (request.urls() == null || request.urls().isEmpty())) {
            throw new IllegalArgumentException("Phải gửi ít nhất một file hoặc một URL");
        }

        // lấy user từ email
        User user = authRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy user với email: " + email));

        // lấy category
        Category category = categoryService.getCategoryById(request.categoryId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Category với ID: " + request.categoryId()));

        List<FileResponse> responses = new ArrayList<>();

        if (request.files() != null && !request.files().isEmpty()) {
            for (MultipartFile file : request.files()) {
                responses.add(uploadFile(file, request, category, user));
            }
        }

        if (request.urls() != null && !request.urls().isEmpty()) {
            for (String url : request.urls()) {
                responses.add(uploadFromUrl(url, request, category, user));
            }
        }
        return responses;
    }

    @Transactional(value = "minioTransactionManager", readOnly = true)
    public Page<FileResponse> getAllFiles(Pageable pageable) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        Page<FileMetadata> fileMetadataPage = fileMetadataRepository.findAllByTenantId(tenantId, pageable);
        return fileMetadataPage.map(fileMetadataMapper::toResponse);
    }

    private FileResponse uploadFile(MultipartFile file, FileRequest request,
                                       Category category, User user)
            throws IOException, MinioException, InvalidKeyException, NoSuchAlgorithmException {

        uploadSafetyValidator.validateImage(file, MAX_FILE_SIZE);

        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename());
        String sanitizedFilename = originalFilename.replaceAll("[^a-zA-Z0-9.\\-]", "_");
        String uniqueFileName = DateUtils.nowUtcLocalDateTime().toString().replace(":", "-") + "_" + UUID.randomUUID() + "_" + sanitizedFilename;

        try (InputStream inputStream = file.getInputStream()) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(uniqueFileName)
                            .stream(inputStream, file.getSize(), -1)
                            .contentType(file.getContentType())
                            .build());
        }

        String fileUrl = String.format("%s/%s/%s", minioUrl, bucketName, uniqueFileName);

        FileMetadata metadata = new FileMetadata();
        metadata.setFileName(uniqueFileName);
        metadata.setFileUrl(fileUrl);
        metadata.setFileSize(file.getSize());
        metadata.setContentType(file.getContentType());
        metadata.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
        metadata.setTitle(request.title());
        metadata.setDescription(request.description());
        metadata.setCategory(category);
        metadata.setTags(request.tags());
        metadata.setUserId(user.getId()); // Application-level join: store userId instead of User object
        metadata.setCode(request.code());

        fileMetadataRepository.save(metadata);

        return fileMetadataMapper.toResponse(metadata);
    }

    private FileResponse uploadFromUrl(String url, FileRequest request,
                                          Category category, User user)
            throws IOException, MinioException, InvalidKeyException, NoSuchAlgorithmException {

        URL urlObject = validateExternalImageUrl(url);
        HttpURLConnection connection = (HttpURLConnection) urlObject.openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(10000);
        connection.setRequestMethod("GET");

        try (InputStream inputStream = connection.getInputStream()) {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IllegalArgumentException("Không thể tải ảnh từ URL (HTTP " + status + ")");
            }
            String contentType = connection.getContentType();
            if (contentType != null && contentType.contains(";")) {
                contentType = contentType.substring(0, contentType.indexOf(';')).trim();
            }
            boolean isAllowedType = false;
            if (contentType != null) {
                for (String allowedType : ALLOWED_CONTENT_TYPES) {
                    if (allowedType.equalsIgnoreCase(contentType)) {
                        isAllowedType = true;
                        break;
                    }
                }
            }
            if (!isAllowedType) {
                throw new IllegalArgumentException("Định dạng file từ URL không được hỗ trợ: " + contentType);
            }

            long declaredSize = connection.getContentLengthLong();
            if (declaredSize > MAX_FILE_SIZE) {
                throw new IllegalArgumentException("Kích thước file từ URL vượt quá 10MB");
            }

            byte[] bytes = inputStream.readNBytes((int) MAX_FILE_SIZE + 1);
            if (bytes.length == 0) {
                throw new IllegalArgumentException("File từ URL rỗng");
            }
            if (bytes.length > MAX_FILE_SIZE) {
                throw new IllegalArgumentException("Kích thước file từ URL vượt quá 10MB");
            }

            String rawName = StringUtils.getFilename(urlObject.getPath());
            String sanitizedFilename = (rawName != null && !rawName.isBlank() ? rawName : "image")
                    .replaceAll("[^a-zA-Z0-9.\\-]", "_");
            String uniqueFileName = DateUtils.nowUtcLocalDateTime().toString().replace(":", "-")
                    + "_" + UUID.randomUUID() + "_" + sanitizedFilename;

            long fileSize = bytes.length;
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(uniqueFileName)
                            .stream(new ByteArrayInputStream(bytes), fileSize, -1)
                            .contentType(contentType)
                            .build());

            String finalFileUrl = String.format("%s/%s/%s", minioUrl, bucketName, uniqueFileName);

            FileMetadata metadata = new FileMetadata();
            metadata.setFileName(uniqueFileName);
            metadata.setFileUrl(finalFileUrl);
            metadata.setFileSize(fileSize);
            metadata.setContentType(contentType);
            metadata.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
            metadata.setTitle(request.title());
            metadata.setDescription(request.description());
            metadata.setCategory(category);
            metadata.setTags(request.tags());
            metadata.setUserId(user.getId()); // Application-level join: store userId instead of User object
            metadata.setCode(request.code());

            fileMetadataRepository.save(metadata);

            return fileMetadataMapper.toResponse(metadata);
        } finally {
            connection.disconnect();
        }
    }

    URL validateExternalImageUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("URL không hợp lệ");
        }
        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("URL không hợp lệ", e);
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("Chỉ cho phép URL http hoặc https");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("URL thiếu hostname hợp lệ");
        }
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) {
                throw new IllegalArgumentException("Không thể phân giải hostname của URL");
            }
            for (InetAddress address : addresses) {
                if (isBlockedAddress(address)) {
                    throw new IllegalArgumentException("URL trỏ tới địa chỉ nội bộ bị chặn");
                }
            }
            return uri.toURL();
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("URL không hợp lệ hoặc không thể phân giải host", e);
        }
    }

    private boolean isBlockedAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] raw = address.getAddress();
        if (raw.length == 16) {
            int first = raw[0] & 0xFF;
            // IPv6 Unique Local Address fc00::/7
            return (first & 0xFE) == 0xFC;
        }
        return false;
    }

    @Transactional("minioTransactionManager")
    public boolean deleteFileById(String id) {
        UUID uuid = UUID.fromString(id);  // convert String -> UUID
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context khi xóa file");
        }
        
        return fileMetadataRepository.findByIdAndTenantId(uuid, tenantId).map(file -> {
            try {
                // Xóa file trên MinIO trước
                minioClient.removeObject(
                    RemoveObjectArgs.builder()
                        .bucket(bucketName)
                        .object(file.getFileName())
                        .build()
                );
                // Xóa metadata trong DB
                fileMetadataRepository.delete(file);
                return true;
            } catch (Exception e) {
                throw new RuntimeException("Không thể xóa file: " + e.getMessage(), e);
            }
        }).orElse(false);
    }

    @Transactional("minioTransactionManager")
    public FileResponse updateFile(String id, FileRequest requestDto) {
        UUID uuid = UUID.fromString(id);  // convert String -> UUID
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context khi cập nhật file");
        }
        
        return fileMetadataRepository.findByIdAndTenantId(uuid, tenantId).map(file -> {
            file.setTitle(requestDto.title());
            file.setDescription(requestDto.description());
            if (requestDto.categoryId() != null) {
                Category category = categoryService.getCategoryById(requestDto.categoryId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Category với ID: " + requestDto.categoryId()));
                file.setCategory(category);
            }
            file.setTags(requestDto.tags());
            fileMetadataRepository.save(file);
            return fileMetadataMapper.toResponse(file);
        }).orElse(null);
    }

    @Transactional("minioTransactionManager")
    public FileResponse updateFileContent(String id, FileRequest requestDto) throws Exception {
        UUID uuid = UUID.fromString(id);
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context khi cập nhật nội dung file");
        }
        
        return fileMetadataRepository.findByIdAndTenantId(uuid, tenantId).map(file -> {
            try {
                // Nếu gửi file mới
                if (requestDto.files() != null && !requestDto.files().isEmpty()) {
                    MultipartFile newFile = requestDto.files().get(0); // chỉ lấy file đầu tiên
                    uploadSafetyValidator.validateImage(newFile, MAX_FILE_SIZE);
                    String oldFileName = file.getFileName();

                    // Upload file mới trước để không mất file cũ nếu upload lỗi
                    String originalFilename = StringUtils.cleanPath(newFile.getOriginalFilename());
                    String sanitizedFilename = originalFilename.replaceAll("[^a-zA-Z0-9.\\-]", "_");
                    String uniqueFileName = DateUtils.nowUtcLocalDateTime().toString().replace(":", "-") + "_" + UUID.randomUUID() + "_" + sanitizedFilename;

                    try (InputStream inputStream = newFile.getInputStream()) {
                        minioClient.putObject(
                            PutObjectArgs.builder()
                                .bucket(bucketName)
                                .object(uniqueFileName)
                                .stream(inputStream, newFile.getSize(), -1)
                                .contentType(newFile.getContentType())
                                .build()
                        );
                    }

                    String fileUrl = String.format("/%s/%s", bucketName, uniqueFileName);

                    file.setFileName(uniqueFileName);
                    file.setFileUrl(fileUrl);
                    file.setFileSize(newFile.getSize());
                    file.setContentType(newFile.getContentType());

                    // Xóa file cũ sau khi upload mới thành công
                    if (oldFileName != null && !oldFileName.isBlank()) {
                        try {
                            minioClient.removeObject(
                                RemoveObjectArgs.builder()
                                    .bucket(bucketName)
                                    .object(oldFileName)
                                    .build()
                            );
                        } catch (Exception cleanupEx) {
                            log.warn("Failed to remove old MinIO object {}: {}", oldFileName, cleanupEx.getMessage());
                        }
                    }
                }

                // Cập nhật metadata
                file.setTitle(requestDto.title());
                file.setDescription(requestDto.description());
                if (requestDto.categoryId() != null) {
                    Category category = categoryService.getCategoryById(requestDto.categoryId())
                        .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Category với ID: " + requestDto.categoryId()));
                    file.setCategory(category);
                }
                file.setTags(requestDto.tags());
                fileMetadataRepository.save(file);

                return fileMetadataMapper.toResponse(file);
            } catch (Exception e) {
                throw new RuntimeException("Không thể cập nhật file: " + e.getMessage(), e);
            }
        }).orElse(null);
    }

    /**
     * Get file content from MinIO by filename (direct from MinIO without database lookup)
     * @param filename: Filename
     * @return File content as byte array
     */
    public byte[] getFileContentByFilename(String filename) {
        if (filename == null || filename.isBlank()
                || filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            throw new IllegalArgumentException("Invalid filename");
        }
        try {
            return minioClient.getObject(
                io.minio.GetObjectArgs.builder()
                    .bucket(bucketName)
                    .object(filename)
                    .build()
            ).readAllBytes();
        } catch (Exception e) {
            throw new RuntimeException("Failed to get file content by filename: " + e.getMessage(), e);
        }
    }

    /**
     * Get file content strictly scoped to the current tenant.
     */
    public byte[] getFileContentForTenant(String id) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        UUID fileId = UUID.fromString(id);
        FileMetadata file = fileMetadataRepository.findByIdAndTenantId(fileId, tenantId)
            .orElseThrow(() -> new IllegalArgumentException("File not found: " + id));
        try {
            return minioClient.getObject(
                io.minio.GetObjectArgs.builder()
                    .bucket(bucketName)
                    .object(file.getFileName())
                    .build()
            ).readAllBytes();
        } catch (Exception e) {
            throw new RuntimeException("Failed to get file content: " + e.getMessage(), e);
        }
    }

    /**
     * Get file content by ID (from database lookup)
     * @param id: File ID
     * @return File content as byte array
     */
    public byte[] getFileContent(String id) {
        try {
            UUID fileId = UUID.fromString(id);
            Long tenantId = TenantContext.getTenantId();
            FileMetadata file;
            if (tenantId != null) {
                file = fileMetadataRepository.findByIdAndTenantId(fileId, tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("File not found: " + id));
            } else {
                file = fileMetadataRepository.findById(fileId)
                    .orElseThrow(() -> new IllegalArgumentException("File not found: " + id));
            }
            
            return minioClient.getObject(
                io.minio.GetObjectArgs.builder()
                    .bucket(bucketName)
                    .object(file.getFileName())
                    .build()
            ).readAllBytes();
        } catch (Exception e) {
            throw new RuntimeException("Failed to get file content: " + e.getMessage(), e);
        }
    }

}
