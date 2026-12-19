package com.chatbot.spokes.minio.image.category.dto;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;

@Builder
public record CategoryRequest(
        @NotBlank(message = "Tên danh mục không được để trống")
        String name,
        String description
) {}
