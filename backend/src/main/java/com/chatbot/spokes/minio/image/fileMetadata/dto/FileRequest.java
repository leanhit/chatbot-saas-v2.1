package com.chatbot.spokes.minio.image.fileMetadata.dto;

import lombok.Builder;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

@Builder
public record FileRequest(
        List<MultipartFile> files,
        List<String> urls,
        String title,
        String description,
        UUID categoryId,
        List<String> tags,
        String code
) {
    public FileRequest {
        if (files == null) { files = new ArrayList<>(); } if (urls == null) { urls = new ArrayList<>(); } if (tags == null) { tags = new ArrayList<>(); }
    }
}
