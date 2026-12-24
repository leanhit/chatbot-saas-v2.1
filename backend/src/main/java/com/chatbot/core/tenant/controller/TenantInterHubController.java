package com.chatbot.core.tenant.controller;

import lombok.RequiredArgsConstructor;
import com.chatbot.core.tenant.service.IdentityGrpcService;
import com.chatbot.core.tenant.dto.ValidateTokenRequest;
import com.chatbot.core.tenant.dto.ValidateUserRequest;
import com.chatbot.core.identity.grpc.IdentityServiceOuterClass.GetUserResponse;
import com.chatbot.core.tenant.dto.TenantInterHubUserProfileResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/tenant-inter-hub")
@Slf4j
@RequiredArgsConstructor
public class TenantInterHubController {

    @Value("${app.internal.api-key}")
    private String internalApiKey;


    private final IdentityGrpcService identityGrpcService;

    /**
     * Tenant Hub gọi Identity Hub để validate token
     */
    @PostMapping("/tenant/validate-token")
    public ResponseEntity<ApiResponse<Map<String, Object>>> validateToken(
            @RequestHeader("X-Internal-Secret") String internalSecret,
            @Valid @RequestBody ValidateTokenRequest request) {
        if (!isAuthorized(internalSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Unauthorized access"));
        }
        try {
            String token = request.token();
            boolean isValid = identityGrpcService.validateToken(token);
            
            Map<String, Object> response = new HashMap<>();
            response.put("valid", isValid);
            response.put("message", isValid ? "Token hợp lệ" : "Token không hợp lệ");
            
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (Exception e) {
            log.error("Lỗi khi validate token", e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed"));
        }
    }

    /**
     * Tenant Hub gọi Identity Hub để validate user
     */
    @PostMapping("/tenant/validate-user")
    public ResponseEntity<ApiResponse<Map<String, Object>>> validateUser(
            @RequestHeader("X-Internal-Secret") String internalSecret,
            @Valid @RequestBody ValidateUserRequest request) {
        if (!isAuthorized(internalSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Unauthorized access"));
        }
        try {
            String userId = request.userId();
            boolean isValid = identityGrpcService.validateUser(userId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("valid", isValid);
            response.put("userId", userId);
            response.put("message", isValid ? "User hợp lệ" : "User không hợp lệ");
            
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (Exception e) {
            log.error("Lỗi khi validate user", e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed"));
        }
    }

    /**
     * Tenant Hub gọi Identity Hub để get user role
     */
    @GetMapping("/tenant/user-role/{userId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getUserRole(
            @RequestHeader("X-Internal-Secret") String internalSecret,
            @PathVariable String userId) {
        if (!isAuthorized(internalSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Unauthorized access"));
        }
        try {
            String role = identityGrpcService.getUserRole(userId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("userId", userId);
            response.put("role", role);
            response.put("message", role != null ? "Lấy role thành công" : "Không tìm thấy role");
            
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (Exception e) {
            log.error("Lỗi khi get user role", e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed"));
        }
    }

    /**
     * Tenant Hub gọi Identity Hub để check user active
     */
    @GetMapping("/tenant/user-active/{userId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> isUserActive(
            @RequestHeader("X-Internal-Secret") String internalSecret,
            @PathVariable String userId) {
        if (!isAuthorized(internalSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Unauthorized access"));
        }
        try {
            boolean isActive = identityGrpcService.isUserActive(userId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("userId", userId);
            response.put("isActive", isActive);
            response.put("message", isActive ? "User đang active" : "User không active");
            
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (Exception e) {
            log.error("Lỗi khi check user active", e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed"));
        }
    }

    /**
     * Tenant Hub gọi Identity Hub để get user profile
     */
    @GetMapping("/tenant/user-profile/{userId}")
    public ResponseEntity<ApiResponse<TenantInterHubUserProfileResponse>> getUserProfile(
            @RequestHeader("X-Internal-Secret") String internalSecret,
            @PathVariable String userId) {
        if (!isAuthorized(internalSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Unauthorized access"));
        }
        try {
            GetUserResponse profile = identityGrpcService.getUserProfile(userId);
            
            if (profile != null) {
                return ResponseEntity.ok(ApiResponse.success(toProfileResponse(profile)));
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            log.error("Lỗi khi get user profile", e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed"));
        }
    }

    private boolean isAuthorized(String internalSecret) {
        return internalSecret != null
                && MessageDigest.isEqual(
                        internalSecret.getBytes(StandardCharsets.UTF_8),
                        internalApiKey.getBytes(StandardCharsets.UTF_8));
    }

    private TenantInterHubUserProfileResponse toProfileResponse(GetUserResponse profile) {
        return new TenantInterHubUserProfileResponse(
                profile.getUserId(),
                profile.getEmail(),
                profile.getRole(),
                profile.getIsActive(),
                profile.getCreatedAt(),
                profile.getUpdatedAt(),
                profile.getErrorMessage());
    }
}
