package com.chatbot.spokes.minio.image.category.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import com.chatbot.shared.utils.DateUtils;
import java.time.LocalDateTime;
import java.util.UUID;

public record CategoryResponse(
        UUID id,
        String name,
        String description,
        @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
        LocalDateTime createdAt,
        @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
        LocalDateTime updatedAt,
        Long tenantId
) {}
