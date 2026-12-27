package com.chatbot.spokes.minio.image.fileMetadata.service;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.user.repository.AuthRepository;
import com.chatbot.shared.storage.UploadSafetyValidator;
import com.chatbot.spokes.minio.image.category.service.CategoryService;
import com.chatbot.spokes.minio.image.fileMetadata.mapper.FileMetadataMapper;
import com.chatbot.spokes.minio.image.fileMetadata.repository.FileMetadataRepository;
import io.minio.MinioClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FileMetadataServiceSecurityTest {

    private FileMetadataService newService(FileMetadataRepository repository) {
        return new FileMetadataService(
                mock(MinioClient.class),
                repository,
                mock(CategoryService.class),
                mock(AuthRepository.class),
                mock(FileMetadataMapper.class),
                mock(UploadSafetyValidator.class));
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void blocksSsrfSchemesAndInternalAddresses() {
        FileMetadataService service = newService(mock(FileMetadataRepository.class));

        assertThrows(IllegalArgumentException.class, () -> service.validateExternalImageUrl("file:///etc/passwd"));
        assertThrows(IllegalArgumentException.class, () -> service.validateExternalImageUrl("http://127.0.0.1:8080/actuator"));
        assertThrows(IllegalArgumentException.class, () -> service.validateExternalImageUrl("http://169.254.169.254/latest/meta-data/"));
        assertThrows(IllegalArgumentException.class, () -> service.validateExternalImageUrl("http://10.0.0.1/secret.png"));
        assertThrows(IllegalArgumentException.class, () -> service.validateExternalImageUrl("http://192.168.1.1/router.png"));
    }

    @Test
    void rejectsPathTraversalInFilename() {
        FileMetadataService service = newService(mock(FileMetadataRepository.class));

        assertThrows(IllegalArgumentException.class, () -> service.getFileContentByFilename("../secret.png"));
        assertThrows(IllegalArgumentException.class, () -> service.getFileContentByFilename("dir/file.png"));
        assertThrows(IllegalArgumentException.class, () -> service.getFileContentByFilename("a\\b.png"));
    }

    @Test
    void getFileContentForTenantRequiresTenantContextAndScopesLookup() {
        FileMetadataRepository repository = mock(FileMetadataRepository.class);
        FileMetadataService service = newService(repository);
        UUID id = UUID.randomUUID();

        assertThrows(IllegalStateException.class, () -> service.getFileContentForTenant(id.toString()));

        TenantContext.setTenantId(7L);
        when(repository.findByIdAndTenantId(id, 7L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.getFileContentForTenant(id.toString()));
        verify(repository).findByIdAndTenantId(id, 7L);
        verify(repository, never()).findById(any());
    }
}
