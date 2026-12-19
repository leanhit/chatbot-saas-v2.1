package com.chatbot.shared.storage;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Set;

@Component
public class UploadSafetyValidator {

    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> DOCUMENT_EXTENSIONS = Set.of("pdf", "docx", "xlsx", "xls", "csv");

    public void validateImage(MultipartFile file, long maxBytes) {
        validate(file, maxBytes, IMAGE_EXTENSIONS);
        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new IllegalArgumentException("File must be an image");
        }
    }

    public void validateDocument(MultipartFile file, long maxBytes) {
        validate(file, maxBytes, DOCUMENT_EXTENSIONS);
    }

    private void validate(MultipartFile file, long maxBytes, Set<String> allowedExtensions) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }
        if (file.getSize() > maxBytes) {
            throw new IllegalArgumentException("File exceeds the maximum allowed size");
        }
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank() || name.contains("..")) {
            throw new IllegalArgumentException("Invalid file name");
        }
        int dot = name.lastIndexOf('.');
        if (dot < 0) {
            throw new IllegalArgumentException("File extension is required");
        }
        String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!allowedExtensions.contains(extension)) {
            throw new IllegalArgumentException("Unsupported file extension: " + extension);
        }
    }
}
