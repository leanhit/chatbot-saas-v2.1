package com.chatbot.spokes.minio.mapper;

import com.chatbot.spokes.minio.image.category.dto.CategoryResponse;
import com.chatbot.spokes.minio.image.category.mapper.CategoryMapper;
import com.chatbot.spokes.minio.image.category.model.Category;
import com.chatbot.spokes.minio.image.fileMetadata.dto.FileResponse;
import com.chatbot.spokes.minio.image.fileMetadata.mapper.FileMetadataMapper;
import com.chatbot.spokes.minio.image.fileMetadata.model.FileMetadata;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MinioResponseMapperTest {

    @Test
    void mapsCategoryAndNullBehavior() {
        UUID id = UUID.fromString("13814000-1dd2-11b2-8000-000000000030");
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 18, 9, 0);
        Category category = Category.builder()
                .id(id)
                .name("Documents")
                .description("User documents")
                .build();
        category.setTenantId(7L);
        category.setCreatedAt(createdAt);
        category.setUpdatedAt(createdAt.plusMinutes(5));

        CategoryResponse response = new CategoryMapper().toResponse(category);

        assertEquals(id, response.id());
        assertEquals("Documents", response.name());
        assertEquals("User documents", response.description());
        assertEquals(7L, response.tenantId());
        assertEquals(createdAt, response.createdAt());
        assertEquals(createdAt.plusMinutes(5), response.updatedAt());
        assertNull(new CategoryMapper().toResponse(null));
    }

    @Test
    void mapsFileMetadataAndCategoryFallback() {
        UUID fileId = UUID.fromString("13814000-1dd2-11b2-8000-000000000031");
        UUID categoryId = UUID.fromString("13814000-1dd2-11b2-8000-000000000030");
        Category category = Category.builder()
                .id(categoryId)
                .name("Documents")
                .build();
        LocalDateTime updatedAt = LocalDateTime.of(2026, 12, 18, 9, 5);
        FileMetadata file = FileMetadata.builder()
                .id(fileId)
                .fileName("document.pdf")
                .fileUrl("https://minio.test/document.pdf")
                .fileSize(2048L)
                .contentType("application/pdf")
                .updatedAt(updatedAt)
                .title("Document")
                .description("Uploaded document")
                .category(category)
                .tags(List.of("invoice", "pdf"))
                .code("DOC-1")
                .build();

        FileResponse response = new FileMetadataMapper().toResponse(file);

        assertEquals(fileId, response.id());
        assertEquals("document.pdf", response.fileName());
        assertEquals("https://minio.test/document.pdf", response.fileUrl());
        assertEquals(2048L, response.fileSize());
        assertEquals("application/pdf", response.contentType());
        assertEquals(updatedAt, response.updatedAt());
        assertEquals(categoryId.toString(), response.categoryId());
        assertEquals(List.of("invoice", "pdf"), response.tags());
        assertEquals("DOC-1", response.code());

        file.setCategory(null);
        assertNull(new FileMetadataMapper().toResponse(file).categoryId());
        assertNull(new FileMetadataMapper().toResponse(null));
    }
}
