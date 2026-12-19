package com.chatbot.core.identity.service;

import com.chatbot.core.tenant.grpc.TenantGrpcClient;
import com.chatbot.core.tenant.grpc.TenantServiceProto.CreateTenantRequest;
import com.chatbot.core.tenant.grpc.TenantServiceProto.TenantResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantGrpcServiceCreateTenantTest {

    @Mock
    private TenantGrpcClient tenantGrpcClient;

    @InjectMocks
    private TenantGrpcService tenantGrpcService;

    @Test
    void createTenantMapsMissingOptionalStringsToProtobufDefaults() {
        TenantResponse expectedResponse = TenantResponse.getDefaultInstance();
        when(tenantGrpcClient.createTenant(any(CreateTenantRequest.class))).thenReturn(expectedResponse);

        TenantResponse response = tenantGrpcService.createTenant("Acme", null, null, null, null);

        ArgumentCaptor<CreateTenantRequest> requestCaptor = ArgumentCaptor.forClass(CreateTenantRequest.class);
        verify(tenantGrpcClient).createTenant(requestCaptor.capture());
        CreateTenantRequest request = requestCaptor.getValue();
        assertEquals("Acme", request.getName());
        assertEquals("", request.getDescription());
        assertEquals("", request.getTenantKey());
        assertEquals("", request.getVisibility());
        assertEquals("", request.getOwnerEmail());
        assertSame(expectedResponse, response);
    }
}
