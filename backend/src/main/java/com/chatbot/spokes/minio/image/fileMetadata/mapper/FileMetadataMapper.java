package com.chatbot.spokes.minio.image.fileMetadata.mapper;

import com.chatbot.spokes.minio.image.fileMetadata.dto.FileResponse;
import com.chatbot.spokes.minio.image.fileMetadata.model.FileMetadata;
import org.springframework.stereotype.Component;

@Component
public class FileMetadataMapper {

    public FileResponse toResponse(FileMetadata file) {
        if (file == null) {
            return null;
        }
        return new FileResponse(
                file.getId(),
                file.getFileName(),
                file.getFileUrl(),
                file.getFileSize(),
                file.getContentType(),
                file.getUpdatedAt(),
                file.getTitle(),
                file.getDescription(),
                file.getCategory() != null ? file.getCategory().getId().toString() : null,
                file.getTags(),
                file.getCode()
        );
    }
}
