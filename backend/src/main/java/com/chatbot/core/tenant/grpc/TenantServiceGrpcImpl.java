package com.chatbot.core.tenant.grpc;

import com.chatbot.core.tenant.exception.TenantNotFoundException;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.service.TenantService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.core.identity.security.CustomUserDetails;
import io.grpc.StatusRuntimeException;
import com.chatbot.core.tenant.grpc.TenantServiceProto.*;
import com.chatbot.core.tenant.dto.CreateTenantRequest;
import com.chatbot.core.tenant.dto.TenantBasicInfoRequest;
import io.grpc.stub.StreamObserver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Collectors;
import java.util.function.Supplier;
import com.chatbot.shared.utils.DateUtils;

/**
 * gRPC service implementation cho Tenant operations.
 *
 * SECURITY: All gRPC endpoints are protected by GrpcAuthInterceptor which validates
 * JWT tokens from metadata before processing any request.
 */
@Service
@Slf4j
public class TenantServiceGrpcImpl extends TenantServiceGrpc.TenantServiceImplBase {


    private final TenantRepository tenantRepository;


    private final TenantService tenantService;


    private final com.chatbot.core.tenant.profile.repository.TenantProfileRepository tenantProfileRepository;
    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;

    public TenantServiceGrpcImpl(TenantRepository tenantRepository,
                                 TenantService tenantService,
                                 com.chatbot.core.tenant.profile.repository.TenantProfileRepository tenantProfileRepository,
                                 TenantPermissionValidator permissionValidator,
                                 TenantAccessGuard tenantAccessGuard) {
        this.tenantRepository = tenantRepository;
        this.tenantService = tenantService;
        this.tenantProfileRepository = tenantProfileRepository;
        this.permissionValidator = permissionValidator;
        this.tenantAccessGuard = tenantAccessGuard;
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private TenantServiceProto.TenantResponse toGrpcTenantResponse(Tenant tenant) {
        String description = tenantProfileRepository.findById(tenant.getId())
                .map(p -> p.getDescription() != null ? p.getDescription() : "")
                .orElse("");

        return TenantServiceProto.TenantResponse.newBuilder()
                .setId(tenant.getId().toString())
                .setTenantKey(tenant.getTenantKey())
                .setName(tenant.getName())
                .setDescription(description)
                .setStatus(tenant.getStatus() != null ? tenant.getStatus().name() : "UNKNOWN")
                .setVisibility(tenant.getVisibility() != null ? tenant.getVisibility().name() : "UNKNOWN")
                .setCreatedAt(tenant.getCreatedAt() != null
                        ? tenant.getCreatedAt().atZone(DateUtils.UTC_ZONE).toInstant().toString() : "")
                .setUpdatedAt(tenant.getUpdatedAt() != null
                        ? tenant.getUpdatedAt().atZone(DateUtils.UTC_ZONE).toInstant().toString() : "")
                .setExpiresAt(tenant.getExpiresAt() != null
                        ? tenant.getExpiresAt().atZone(DateUtils.UTC_ZONE).toInstant().toString() : "")
                .build();
    }

    // =========================================================================
    // VALIDATE / CHECK
    // =========================================================================

    @Override
    public void validateTenant(ValidateTenantRequest request, StreamObserver<ValidateTenantResponse> responseObserver) {
        try {
            log.debug("[gRPC] validateTenant: key={}", request.getTenantKey());
            Tenant tenant = tenantRepository.findByTenantKey(request.getTenantKey()).orElse(null);
            boolean valid = tenant != null;
            if (tenant != null) {
                requireTenantAccess(tenant.getId(), "TENANT_VALIDATE");
            } else {
                requireSystemAdmin();
            }

            responseObserver.onNext(ValidateTenantResponse.newBuilder()
                    .setValid(valid)
                    .setTenantKey(request.getTenantKey())
                    .setStatus(valid ? tenant.getStatus().name() : "NOT_FOUND")
                    .setMessage(valid ? "Tenant hợp lệ" : "Không tìm thấy tenant")
                    .build());
            responseObserver.onCompleted();
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            log.error("[gRPC] validateTenant error", e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void checkTenantExists(CheckTenantExistsRequest request, StreamObserver<CheckTenantExistsResponse> responseObserver) {
        try {
            boolean exists = tenantRepository.findByTenantKey(request.getTenantKey()).isPresent();
            if (exists) {
                requireTenantAccess(
                        tenantRepository.findByTenantKey(request.getTenantKey()).orElseThrow().getId(),
                        "TENANT_EXISTS_CHECK");
            } else {
                requireSystemAdmin();
            }
            responseObserver.onNext(CheckTenantExistsResponse.newBuilder()
                    .setExists(exists).setTenantKey(request.getTenantKey()).build());
            responseObserver.onCompleted();
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            log.error("[gRPC] checkTenantExists error", e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void getTenantStatus(GetTenantStatusRequest request, StreamObserver<TenantStatusResponse> responseObserver) {
        try {
            Tenant tenant = tenantRepository.findByTenantKey(request.getTenantKey())
                    .orElseThrow(() -> new TenantNotFoundException("Không tìm thấy tenant: " + request.getTenantKey()));
            requireTenantAccess(tenant.getId(), "TENANT_STATUS_READ");
            responseObserver.onNext(TenantStatusResponse.newBuilder()
                    .setTenantKey(request.getTenantKey())
                    .setStatus(tenant.getStatus().name())
                    .setMessage("Tenant status retrieved successfully")
                    .build());
            responseObserver.onCompleted();
        } catch (TenantNotFoundException e) {
            log.error("[gRPC] getTenantStatus error", e);
            responseObserver.onError(io.grpc.Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            log.error("[gRPC] getTenantStatus error", e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void getTenant(GetTenantRequest request, StreamObserver<TenantDetailResponse> responseObserver) {
        try {
            Tenant tenant = tenantRepository.findByTenantKey(request.getTenantKey())
                    .orElseThrow(() -> new TenantNotFoundException("Không tìm thấy tenant: " + request.getTenantKey()));
            requireTenantAccess(tenant.getId(), "TENANT_READ");

            String description = tenantProfileRepository.findById(tenant.getId())
                    .map(p -> p.getDescription() != null ? p.getDescription() : "")
                    .orElse("");

            responseObserver.onNext(TenantDetailResponse.newBuilder()
                    .setId(tenant.getId().toString())
                    .setTenantKey(tenant.getTenantKey())
                    .setName(tenant.getName())
                    .setDescription(description)
                    .setStatus(tenant.getStatus().name())
                    .setVisibility(tenant.getVisibility().name())
                    .setCreatedAt(tenant.getCreatedAt().atZone(DateUtils.UTC_ZONE).toInstant().toString())
                    .setUpdatedAt(tenant.getUpdatedAt().atZone(DateUtils.UTC_ZONE).toInstant().toString())
                    .setExpiresAt(tenant.getExpiresAt() != null
                            ? tenant.getExpiresAt().atZone(DateUtils.UTC_ZONE).toInstant().toString() : "")
                    .build());
            responseObserver.onCompleted();
        } catch (TenantNotFoundException e) {
            log.error("[gRPC] getTenant error", e);
            responseObserver.onError(io.grpc.Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            log.error("[gRPC] getTenant error", e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    // =========================================================================
    // LIST / SEARCH — dùng DB-level pagination thay vì loadAll() vào memory
    // =========================================================================

    @Override
    public void listTenants(ListTenantsRequest request, StreamObserver<ListTenantsResponse> responseObserver) {
        try {
            requireSystemAdmin();
            int page = Math.max(request.getPage(), 0);
            int size = request.getSize() > 0 ? Math.min(request.getSize(), 100) : 20;

            // Dùng Spring Data pagination — không load toàn bộ bảng vào heap
            Page<Tenant> tenantPage = tenantRepository.findAll(PageRequest.of(page, size));

            List<TenantServiceProto.TenantResponse> tenantResponses = tenantPage.getContent().stream()
                    .map(this::toGrpcTenantResponse)
                    .collect(Collectors.toList());

            responseObserver.onNext(ListTenantsResponse.newBuilder()
                    .addAllTenants(tenantResponses)
                    .setTotalElements((int) tenantPage.getTotalElements())
                    .setTotalPages(tenantPage.getTotalPages())
                    .setCurrentPage(page)
                    .build());
            responseObserver.onCompleted();
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            log.error("[gRPC] listTenants error", e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription("Lỗi khi liệt kê tenants: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void searchTenants(SearchTenantsRequest request, StreamObserver<SearchTenantsResponse> responseObserver) {
        try {
            requireSystemAdmin();
            int page = Math.max(request.getPage(), 0);
            int size = request.getSize() > 0 ? Math.min(request.getSize(), 100) : 20;
            String keyword = request.getQuery() != null ? request.getQuery().trim() : "";

            // Dùng DB-level search query thay vì in-memory filter
            Page<Tenant> tenantPage = tenantRepository.search(keyword, PageRequest.of(page, size));

            List<TenantServiceProto.TenantResponse> tenantResponses = tenantPage.getContent().stream()
                    .map(this::toGrpcTenantResponse)
                    .collect(Collectors.toList());

            responseObserver.onNext(SearchTenantsResponse.newBuilder()
                    .addAllTenants(tenantResponses)
                    .setTotalElements((int) tenantPage.getTotalElements())
                    .setTotalPages(tenantPage.getTotalPages())
                    .setCurrentPage(page)
                    .build());
            responseObserver.onCompleted();
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            log.error("[gRPC] searchTenants error", e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    // =========================================================================
    // MUTATIONS — Protected by GrpcAuthInterceptor
    // =========================================================================

    @Override
    public void createTenant(TenantServiceProto.CreateTenantRequest request,
                             StreamObserver<TenantServiceProto.TenantResponse> responseObserver) {
        try {
            requireSystemAdmin();
            if (request.getName().isBlank()) {
                throw new IllegalArgumentException("Tenant name is required");
            }
            CreateTenantRequest dtoRequest = new CreateTenantRequest(
                    request.getName(),
                    parseTenantVisibility(request.getVisibility()));

            com.chatbot.core.tenant.dto.TenantResponse response;
            if (isInternalService()) {
                response = tenantService.createTenant(dtoRequest);
            } else {
                response = runWithGrpcIdentity(() ->
                        tenantService.createTenant(dtoRequest));
            }

            responseObserver.onNext(TenantServiceProto.TenantResponse.newBuilder()
                    .setId(response.id().toString())
                    .setTenantKey(response.tenantKey())
                    .setName(response.name())
                    .setDescription("")
                    .setStatus(response.status().toString())
                    .setVisibility(response.visibility().toString())
                    .setCreatedAt(response.createdAt().toString())
                    .setUpdatedAt(response.createdAt().toString())
                    .setExpiresAt(response.expiresAt() != null ? response.expiresAt().toString() : "")
                    .build());
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            log.warn("[gRPC] Invalid createTenant request: {}", e.getMessage());
            responseObserver.onError(io.grpc.Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            log.error("[gRPC] createTenant error", e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void updateTenant(UpdateTenantRequest request,
                             StreamObserver<TenantServiceProto.TenantResponse> responseObserver) {
        try {
            Tenant tenant = tenantRepository.findByTenantKey(request.getTenantKey())
                    .orElseThrow(() -> new TenantNotFoundException("Không tìm thấy tenant: " + request.getTenantKey()));
            requireTenantAccess(tenant.getId(), "TENANT_UPDATE");

            TenantBasicInfoRequest dtoRequest = new TenantBasicInfoRequest();
            dtoRequest.setName(request.getName());
            if (!request.getVisibility().isEmpty()) {
                dtoRequest.setVisibility(
                        com.chatbot.core.tenant.model.TenantVisibility.valueOf(
                                request.getVisibility()));
            }

            if (isInternalService()) {
                tenantService.updateBasicInfoAsInternal(request.getTenantKey(), dtoRequest);
            } else {
                runWithGrpcIdentity(() ->
                        tenantService.updateBasicInfo(request.getTenantKey(), dtoRequest));
            }

            if (request.getDescription() != null && !request.getDescription().isEmpty()) {
                tenantProfileRepository.findById(tenant.getId()).ifPresent(profile -> {
                    profile.setDescription(request.getDescription());
                    tenantProfileRepository.save(profile);
                });
            }

            Tenant updatedTenant = tenantRepository.findByTenantKey(request.getTenantKey())
                    .orElseThrow(() -> new TenantNotFoundException(
                            "Không tìm thấy tenant: " + request.getTenantKey()));
            responseObserver.onNext(toGrpcTenantResponse(updatedTenant));
            responseObserver.onCompleted();
        } catch (TenantNotFoundException e) {
            log.error("[gRPC] updateTenant error", e);
            responseObserver.onError(io.grpc.Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalArgumentException e) {
            log.warn("[gRPC] Invalid updateTenant request: {}", e.getMessage());
            responseObserver.onError(io.grpc.Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            log.error("[gRPC] updateTenant error", e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void deleteTenant(DeleteTenantRequest request, StreamObserver<DeleteTenantResponse> responseObserver) {
        try {
            Tenant tenant = tenantRepository.findByTenantKey(request.getTenantKey())
                    .orElseThrow(() -> new TenantNotFoundException("Không tìm thấy tenant: " + request.getTenantKey()));
            requireTenantAccess(tenant.getId(), "TENANT_DELETE");

            if (isInternalService()) {
                tenantService.deleteTenantAsInternal(tenant.getId());
            } else {
                runWithGrpcIdentity(() -> {
                    tenantService.deleteTenant(tenant.getId());
                    return null;
                });
            }

            responseObserver.onNext(DeleteTenantResponse.newBuilder()
                    .setSuccess(true).setMessage("Tenant đã được xóa thành công").build());
            responseObserver.onCompleted();
        } catch (TenantNotFoundException e) {
            log.error("[gRPC] deleteTenant error", e);
            responseObserver.onError(io.grpc.Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            log.error("[gRPC] deleteTenant error", e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void activateTenant(ActivateTenantRequest request,
                               StreamObserver<TenantServiceProto.TenantResponse> responseObserver) {
        try {
            requireSystemAdmin();
            Tenant tenant = tenantRepository.findByTenantKey(request.getTenantKey())
                    .orElseThrow(() -> new TenantNotFoundException("Không tìm thấy tenant: " + request.getTenantKey()));
            if (isInternalService()) {
                tenantService.activateTenantAsInternal(tenant.getId());
            } else {
                runWithGrpcIdentity(() -> {
                    tenantService.activateTenant(tenant.getId());
                    return null;
                });
            }
            Tenant updatedTenant = tenantRepository.findByTenantKey(request.getTenantKey())
                    .orElseThrow(() -> new TenantNotFoundException(
                            "Không tìm thấy tenant: " + request.getTenantKey()));
            responseObserver.onNext(toGrpcTenantResponse(updatedTenant));
            responseObserver.onCompleted();
        } catch (TenantNotFoundException e) {
            log.error("[gRPC] activateTenant error", e);
            responseObserver.onError(io.grpc.Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            log.error("[gRPC] activateTenant error", e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void suspendTenant(SuspendTenantRequest request,
                              StreamObserver<TenantServiceProto.TenantResponse> responseObserver) {
        try {
            requireSystemAdmin();
            Tenant tenant = tenantRepository.findByTenantKey(request.getTenantKey())
                    .orElseThrow(() -> new TenantNotFoundException("Không tìm thấy tenant: " + request.getTenantKey()));
            if (isInternalService()) {
                tenantService.suspendTenantAsInternal(tenant.getId());
            } else {
                runWithGrpcIdentity(() -> {
                    tenantService.suspendTenant(tenant.getId());
                    return null;
                });
            }
            Tenant updatedTenant = tenantRepository.findByTenantKey(request.getTenantKey())
                    .orElseThrow(() -> new TenantNotFoundException(
                            "Không tìm thấy tenant: " + request.getTenantKey()));
            responseObserver.onNext(toGrpcTenantResponse(updatedTenant));
            responseObserver.onCompleted();
        } catch (TenantNotFoundException e) {
            log.error("[gRPC] suspendTenant error", e);
            responseObserver.onError(io.grpc.Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            log.error("[gRPC] suspendTenant error", e);
            responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    private void requireSystemAdmin() {
        if (Boolean.TRUE.equals(GrpcAuthInterceptor.INTERNAL_SERVICE.get())) {
            return;
        }
        CustomUserDetails userDetails = GrpcAuthInterceptor.USER_DETAILS.get();
        if (userDetails == null
                || !permissionValidator.isAdmin(userDetails.getUsername())) {
            throw io.grpc.Status.PERMISSION_DENIED
                    .withDescription("System administrator access required")
                    .asRuntimeException();
        }
    }

    private boolean isInternalService() {
        return Boolean.TRUE.equals(GrpcAuthInterceptor.INTERNAL_SERVICE.get());
    }

    private <T> T runWithGrpcIdentity(Supplier<T> action) {
        CustomUserDetails userDetails = GrpcAuthInterceptor.USER_DETAILS.get();
        Authentication previousAuthentication =
                SecurityContextHolder.getContext().getAuthentication();
        try {
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(
                            userDetails.getUsername(), null, userDetails.getAuthorities()));
            return action.get();
        } finally {
            if (previousAuthentication == null) {
                SecurityContextHolder.clearContext();
            } else {
                SecurityContextHolder.getContext().setAuthentication(previousAuthentication);
            }
        }
    }

    private void requireTenantAccess(Long tenantId, String action) {
        if (Boolean.TRUE.equals(GrpcAuthInterceptor.INTERNAL_SERVICE.get())) {
            return;
        }
        CustomUserDetails userDetails = GrpcAuthInterceptor.USER_DETAILS.get();
        if (userDetails == null) {
            throw io.grpc.Status.PERMISSION_DENIED
                    .withDescription("Authenticated access required")
                    .asRuntimeException();
        }
        String email = userDetails.getUsername();
        if (!tenantAccessGuard.allowOwnerOrAdminBreakGlass(tenantId, email, action)) {
            throw io.grpc.Status.PERMISSION_DENIED
                    .withDescription("Tenant access denied")
                    .asRuntimeException();
        }
    }

    private com.chatbot.core.tenant.model.TenantVisibility parseTenantVisibility(String visibility) {
        if (visibility == null || visibility.isBlank()) {
            return com.chatbot.core.tenant.model.TenantVisibility.PUBLIC;
        }
        return com.chatbot.core.tenant.model.TenantVisibility.valueOf(visibility);
    }
}
