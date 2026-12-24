package com.chatbot.shared.storage;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class UploadSafetyValidatorTest {

    private final UploadSafetyValidator validator = new UploadSafetyValidator();

    @Test
    void acceptsAllowedImageAndRejectsExecutable() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", output);
        MockMultipartFile image = new MockMultipartFile(
                "file", "avatar.png", "image/png", output.toByteArray());
        assertDoesNotThrow(() -> validator.validateImage(image, 1024));

        MockMultipartFile executable = new MockMultipartFile(
                "file", "avatar.exe", "application/octet-stream", new byte[]{1});
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateImage(executable, 1024));
    }

    @Test
    void rejectsOversizedDocument() {
        MockMultipartFile document = new MockMultipartFile(
                "file", "knowledge.pdf", "application/pdf", new byte[20]);
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateDocument(document, 10));
    }

    @Test
    void rejectsTraversalFilename() {
        MockMultipartFile document = new MockMultipartFile(
                "file", "..\\secret.pdf", "application/pdf", new byte[20]);
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateDocument(document, 1024));
    }
}
