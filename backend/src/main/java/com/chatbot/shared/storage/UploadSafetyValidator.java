package com.chatbot.shared.storage;

import org.apache.tika.Tika;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

@Component
public class UploadSafetyValidator {

    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> DOCUMENT_EXTENSIONS = Set.of("pdf", "docx", "xlsx", "xls", "csv");
    private static final Tika TIKA = new Tika();

    public void validateImage(MultipartFile file, long maxBytes) {
        validate(file, maxBytes, IMAGE_EXTENSIONS);
        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new IllegalArgumentException("File must be an image");
        }
        String extension = getExtension(file.getOriginalFilename());
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read image", e);
        }
        String detectedType = TIKA.detect(bytes);
        String expectedType = switch (extension) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> throw new IllegalArgumentException("Unsupported image extension");
        };
        if (!expectedType.equals(detectedType) || !contentType.equalsIgnoreCase(expectedType)) {
            throw new IllegalArgumentException("Image content does not match its declared type");
        }
        if ("webp".equals(extension)) {
            validateWebpMagic(bytes);
        } else {
            BufferedImage image = readImage(bytes);
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
                throw new IllegalArgumentException("Invalid image data");
            }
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
        String extension = getExtension(name);
        if (!allowedExtensions.contains(extension)) {
            throw new IllegalArgumentException("Unsupported file extension: " + extension);
        }
    }

    private String getExtension(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0) {
            throw new IllegalArgumentException("File extension is required");
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private BufferedImage readImage(byte[] bytes) {
        try {
            return ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid image data", e);
        }
    }

    private void validateWebpMagic(byte[] bytes) {
        byte[] riff = "RIFF".getBytes(StandardCharsets.US_ASCII);
        byte[] webp = "WEBP".getBytes(StandardCharsets.US_ASCII);
        if (bytes.length < 12
                || !startsWith(bytes, riff, 0)
                || !startsWith(bytes, webp, 8)) {
            throw new IllegalArgumentException("Invalid WebP image data");
        }
    }

    private boolean startsWith(byte[] bytes, byte[] prefix, int offset) {
        if (bytes.length < offset + prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (bytes[offset + i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
