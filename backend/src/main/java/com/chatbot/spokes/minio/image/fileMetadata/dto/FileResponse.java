package com.chatbot.spokes.minio.image.fileMetadata.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;

import com.chatbot.shared.utils.DateUtils;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record FileResponse(
        UUID id,
        String fileName,
        String fileUrl,
        long fileSize,
        String contentType,
        @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
        LocalDateTime updatedAt,
        String title,
        String description,
        String categoryId,
        List<String> tags,
        String code
) {}
