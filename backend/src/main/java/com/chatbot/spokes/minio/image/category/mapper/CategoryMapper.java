package com.chatbot.spokes.minio.image.category.mapper;

import com.chatbot.spokes.minio.image.category.dto.CategoryResponse;
import com.chatbot.spokes.minio.image.category.model.Category;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper {

    public CategoryResponse toResponse(Category category) {
        if (category == null) {
            return null;
        }
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.getCreatedAt(),
                category.getUpdatedAt(),
                category.getTenantId()
        );
    }
}
