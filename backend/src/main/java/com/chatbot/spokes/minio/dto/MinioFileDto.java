package com.chatbot.spokes.minio.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO for MinIO File - used for cross-spoke communication
 */
public record MinioFileDto(
        UUID id,
        Long tenantId,
        String fileName,
        String originalFileName,
        String mimeType,
        Long fileSize,
        String bucketName,
        String objectName,
        String fileUrl,
        UUID categoryId,
        LocalDateTime uploadedAt,
        LocalDateTime updatedAt
) {}
