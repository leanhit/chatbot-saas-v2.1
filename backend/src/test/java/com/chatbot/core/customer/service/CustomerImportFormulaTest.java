package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.ImportResultResponse;
import com.chatbot.core.customer.repository.CustomerProfileRepository;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerImportFormulaTest {

    @Test
    void rejectsSpreadsheetFormulaValuesBeforePreview() {
        CustomerProfileRepository repository = mock(CustomerProfileRepository.class);
        TenantAuditLogService audit = mock(TenantAuditLogService.class);
        CustomerImportService service = new CustomerImportService(repository, audit);
        MockMultipartFile file = new MockMultipartFile(
                "file", "customers.csv", "text/csv",
                "externalId,name,email\ncustomer-1,=HYPERLINK(\"evil\"),name@example.com\n".getBytes());

        ImportResultResponse result = service.preview(file, 7L);

        assertEquals(1, result.failed());
        assertTrue(result.errors().stream()
                .anyMatch(error -> error.column().equals("name")
                        && error.message().contains("công thức")));
    }

    @Test
    void rejectsFormulaLikeExternalId() {
        CustomerProfileRepository repository = mock(CustomerProfileRepository.class);
        TenantAuditLogService audit = mock(TenantAuditLogService.class);
        CustomerImportService service = new CustomerImportService(repository, audit);
        MockMultipartFile file = new MockMultipartFile(
                "file", "customers.csv", "text/csv",
                "externalId,name\n@SUM(A1:A2),Customer\n".getBytes());

        ImportResultResponse result = service.preview(file, 7L);

        assertEquals(1, result.failed());
        assertTrue(result.errors().stream()
                .anyMatch(error -> error.column().equals("externalId")));
    }
}
