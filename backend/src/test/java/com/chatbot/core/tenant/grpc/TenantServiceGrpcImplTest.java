package com.chatbot.core.tenant.grpc;

import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.model.TenantStatus;
import com.chatbot.core.tenant.model.TenantVisibility;
import com.chatbot.core.tenant.dto.CreateTenantRequest;
import com.chatbot.core.tenant.dto.TenantResponse;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.profile.repository.TenantProfileRepository;
import com.chatbot.core.tenant.service.TenantService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantServiceGrpcImplTest {

    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private TenantService tenantService;
    @Mock
    private TenantProfileRepository tenantProfileRepository;

    private TenantServiceGrpcImpl service;

    @BeforeEach
    void setUp() {
        service = new TenantServiceGrpcImpl(tenantRepository, tenantService, tenantProfileRepository);
    }

    @Test
    void getTenantReturnsNotFoundWhenTenantIsMissing() {
        when(tenantRepository.findByTenantKey("missing")).thenReturn(Optional.empty());

        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.TenantDetailResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);
        service.getTenant(
                TenantServiceProto.GetTenantRequest.newBuilder().setTenantKey("missing").build(),
                observer);

        ArgumentCaptor<Throwable> errorCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(errorCaptor.capture());
        verify(observer, never()).onNext(any());
        verify(observer, never()).onCompleted();
        assertEquals(Status.NOT_FOUND.getCode(), Status.fromThrowable(errorCaptor.getValue()).getCode());
    }

    @Test
    void getTenantReturnsInternalWhenProfileLookupFails() {
        Tenant tenant = Tenant.builder()
                .id(7L)
                .tenantKey("tenant-key")
                .name("Acme")
                .status(TenantStatus.ACTIVE)
                .visibility(TenantVisibility.PUBLIC)
                .build();
        when(tenantRepository.findByTenantKey("tenant-key")).thenReturn(Optional.of(tenant));
        when(tenantProfileRepository.findById(7L)).thenThrow(new IllegalStateException("profile lookup failed"));

        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.TenantDetailResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);
        service.getTenant(
                TenantServiceProto.GetTenantRequest.newBuilder().setTenantKey("tenant-key").build(),
                observer);

        ArgumentCaptor<Throwable> errorCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(errorCaptor.capture());
        verify(observer, never()).onNext(any());
        verify(observer, never()).onCompleted();
        assertEquals(Status.INTERNAL.getCode(), Status.fromThrowable(errorCaptor.getValue()).getCode());
    }

    @Test
    void getTenantStatusReturnsNotFoundWhenTenantIsMissing() {
        when(tenantRepository.findByTenantKey("missing")).thenReturn(Optional.empty());

        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.TenantStatusResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);
        service.getTenantStatus(
                TenantServiceProto.GetTenantStatusRequest.newBuilder().setTenantKey("missing").build(),
                observer);

        ArgumentCaptor<Throwable> errorCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(errorCaptor.capture());
        verify(observer, never()).onNext(any());
        verify(observer, never()).onCompleted();
        assertEquals(Status.NOT_FOUND.getCode(), Status.fromThrowable(errorCaptor.getValue()).getCode());
    }

    @Test
    void updateTenantReturnsNotFoundWhenTenantIsMissing() {
        when(tenantRepository.findByTenantKey("missing")).thenReturn(Optional.empty());
        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.TenantResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);

        service.updateTenant(TenantServiceProto.UpdateTenantRequest.newBuilder()
                .setTenantKey("missing").build(), observer);

        assertNotFound(observer);
    }

    @Test
    void deleteTenantReturnsNotFoundWhenTenantIsMissing() {
        when(tenantRepository.findByTenantKey("missing")).thenReturn(Optional.empty());
        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.DeleteTenantResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);

        service.deleteTenant(TenantServiceProto.DeleteTenantRequest.newBuilder()
                .setTenantKey("missing").build(), observer);

        assertNotFound(observer);
    }

    @Test
    void activateTenantReturnsNotFoundWhenTenantIsMissing() {
        when(tenantRepository.findByTenantKey("missing")).thenReturn(Optional.empty());
        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.TenantResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);

        service.activateTenant(TenantServiceProto.ActivateTenantRequest.newBuilder()
                .setTenantKey("missing").build(), observer);

        assertNotFound(observer);
    }

    @Test
    void suspendTenantReturnsNotFoundWhenTenantIsMissing() {
        when(tenantRepository.findByTenantKey("missing")).thenReturn(Optional.empty());
        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.TenantResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);

        service.suspendTenant(TenantServiceProto.SuspendTenantRequest.newBuilder()
                .setTenantKey("missing").build(), observer);

        assertNotFound(observer);
    }

    @Test
    void createTenantDefaultsOmittedVisibilityToPublic() {
        TenantResponse created = TenantResponse.builder()
                .id(7L)
                .tenantKey("tenant-key")
                .name("Acme")
                .status(TenantStatus.ACTIVE)
                .visibility(TenantVisibility.PUBLIC)
                .createdAt(Instant.parse("2025-01-02T03:04:05Z"))
                .build();
        when(tenantService.createTenant(any(CreateTenantRequest.class))).thenReturn(created);
        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.TenantResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);

        service.createTenant(TenantServiceProto.CreateTenantRequest.newBuilder()
                .setName("Acme").build(), observer);

        ArgumentCaptor<CreateTenantRequest> requestCaptor = ArgumentCaptor.forClass(CreateTenantRequest.class);
        verify(tenantService).createTenant(requestCaptor.capture());
        assertEquals(TenantVisibility.PUBLIC, requestCaptor.getValue().visibility());
        verify(observer).onCompleted();
    }

    @Test
    void createTenantRejectsInvalidVisibilityAsInvalidArgument() {
        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.TenantResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);

        service.createTenant(TenantServiceProto.CreateTenantRequest.newBuilder()
                .setName("Acme")
                .setVisibility("UNKNOWN")
                .build(), observer);

        assertStatus(observer, Status.INVALID_ARGUMENT);
        verify(tenantService, never()).createTenant(any(CreateTenantRequest.class));
    }

    @Test
    void createTenantRejectsBlankNameAsInvalidArgument() {
        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.TenantResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);

        service.createTenant(TenantServiceProto.CreateTenantRequest.newBuilder()
                .setName(" ")
                .build(), observer);

        assertStatus(observer, Status.INVALID_ARGUMENT);
        verify(tenantService, never()).createTenant(any(CreateTenantRequest.class));
    }

    @Test
    void updateTenantRejectsInvalidVisibilityAsInvalidArgument() {
        Tenant tenant = Tenant.builder()
                .id(7L)
                .tenantKey("tenant-key")
                .name("Acme")
                .status(TenantStatus.ACTIVE)
                .visibility(TenantVisibility.PUBLIC)
                .build();
        when(tenantRepository.findByTenantKey("tenant-key")).thenReturn(Optional.of(tenant));
        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.TenantResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);

        service.updateTenant(TenantServiceProto.UpdateTenantRequest.newBuilder()
                .setTenantKey("tenant-key")
                .setVisibility("UNKNOWN")
                .build(), observer);

        assertStatus(observer, Status.INVALID_ARGUMENT);
        verify(tenantRepository, never()).save(any(Tenant.class));
    }

    @Test
    void listTenantsMapsResponseFieldsAndUtcTimestamps() {
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        Tenant tenant = Tenant.builder()
                .id(7L)
                .tenantKey("tenant-key")
                .name("Acme")
                .status(TenantStatus.ACTIVE)
                .visibility(TenantVisibility.PUBLIC)
                .build();
        tenant.setCreatedAt(createdAt);
        tenant.setUpdatedAt(createdAt.plusHours(1));
        when(tenantRepository.findAll(any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(tenant), PageRequest.of(0, 20), 1));
        when(tenantProfileRepository.findById(7L)).thenReturn(Optional.empty());

        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.ListTenantsResponse> observer = org.mockito.Mockito.mock(StreamObserver.class);
        service.listTenants(TenantServiceProto.ListTenantsRequest.newBuilder().build(), observer);

        ArgumentCaptor<TenantServiceProto.ListTenantsResponse> responseCaptor =
                ArgumentCaptor.forClass(TenantServiceProto.ListTenantsResponse.class);
        verify(observer).onNext(responseCaptor.capture());
        verify(observer).onCompleted();
        TenantServiceProto.TenantResponse response = responseCaptor.getValue().getTenants(0);
        assertEquals("tenant-key", response.getTenantKey());
        assertEquals("Acme", response.getName());
        assertEquals("ACTIVE", response.getStatus());
        assertEquals("PUBLIC", response.getVisibility());
        assertEquals("2025-01-02T03:04:05Z", response.getCreatedAt());
        assertEquals("2025-01-02T04:04:05Z", response.getUpdatedAt());
    }

    @Test
    void listTenantsReturnsInternalErrorWhenResponseMappingFails() {
        Tenant tenant = Tenant.builder()
                .id(7L)
                .tenantKey("tenant-key")
                .name("Acme")
                .status(TenantStatus.ACTIVE)
                .visibility(TenantVisibility.PUBLIC)
                .build();
        when(tenantRepository.findAll(any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(tenant), PageRequest.of(0, 20), 1));
        when(tenantProfileRepository.findById(7L)).thenThrow(new IllegalStateException("profile lookup failed"));

        @SuppressWarnings("unchecked")
        StreamObserver<TenantServiceProto.ListTenantsResponse> observer =
                org.mockito.Mockito.mock(StreamObserver.class);
        service.listTenants(TenantServiceProto.ListTenantsRequest.newBuilder().build(), observer);

        ArgumentCaptor<Throwable> errorCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(errorCaptor.capture());
        verify(observer, never()).onNext(any());
        verify(observer, never()).onCompleted();
        assertEquals(Status.INTERNAL.getCode(), Status.fromThrowable(errorCaptor.getValue()).getCode());
        assertEquals("Lỗi khi liệt kê tenants: profile lookup failed",
                Status.fromThrowable(errorCaptor.getValue()).getDescription());
    }

    private static void assertNotFound(StreamObserver<?> observer) {
        assertStatus(observer, Status.NOT_FOUND);
    }

    private static void assertStatus(StreamObserver<?> observer, Status expectedStatus) {
        ArgumentCaptor<Throwable> errorCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(errorCaptor.capture());
        verify(observer, never()).onNext(any());
        verify(observer, never()).onCompleted();
        assertEquals(expectedStatus.getCode(), Status.fromThrowable(errorCaptor.getValue()).getCode());
    }
}
