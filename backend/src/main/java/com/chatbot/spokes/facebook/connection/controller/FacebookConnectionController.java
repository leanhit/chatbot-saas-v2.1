package com.chatbot.spokes.facebook.connection.controller;

import com.chatbot.spokes.facebook.connection.dto.CreateFacebookConnectionRequest;
import com.chatbot.spokes.facebook.connection.dto.FacebookConnectionResponse;
import com.chatbot.spokes.facebook.connection.dto.UpdateFacebookConnectionRequest;
import com.chatbot.spokes.facebook.connection.service.FacebookConnectionService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
// import io.swagger.v3.oas.annotations.responses.ApiResponse; // Use fully qualified name to avoid conflict
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/connection/facebook")
@Tag(name = "Facebook Connection", description = "Facebook platform connection management")
@Slf4j
public class FacebookConnectionController {

    private final FacebookConnectionService facebookConnectionService;
    private final TenantPermissionValidator permissionValidator;

    @Value("${facebook.autoconnect.legacy-token-endpoints.enabled:false}")
    private boolean legacyTokenEndpointsEnabled;

    public FacebookConnectionController(FacebookConnectionService facebookConnectionService,
                                        TenantPermissionValidator permissionValidator) {
        this.facebookConnectionService = facebookConnectionService;
        this.permissionValidator = permissionValidator;
    }

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can manage Facebook connections");
        }
    }

    @PostMapping
    @Operation(
        summary = "Create Facebook connection",
        description = "Create a new Facebook connection for the tenant",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Connection created successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid connection data or missing tenant context"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Unauthorized")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<String>> createConnection(@Valid @RequestBody CreateFacebookConnectionRequest request, Principal principal) {
        requireOwnerOrEditor();
        requireLegacyTokenEndpointsEnabled();
        // ✅ Validate tenant context
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(com.chatbot.shared.dto.ApiResponse.error("Request failed", "Tenant context not found. Please provide X-Tenant-Key header"));
        }
        
        String ownerId = principal.getName();
        String connectionId = facebookConnectionService.createConnection(ownerId, request);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success("Connection created with ID: " + connectionId));
    }

    @PostMapping("/auto-connect")
    @Operation(
        summary = "Auto-connect Facebook with long-lived token (from traloitudongV2)",
        description = "Create Facebook connection using short-lived user token and convert to long-lived page token",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Connection created successfully with long-lived token"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid user token or page access"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Unauthorized")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<String>> createConnectionWithLongLivedToken(
            @RequestParam String userAccessToken,
            @RequestParam String pageId,
            @RequestParam(required = false, defaultValue = "Auto-generated Bot") String botName,
            Principal principal) {
        requireOwnerOrEditor();
        requireLegacyTokenEndpointsEnabled();
        // ✅ Validate tenant context
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(com.chatbot.shared.dto.ApiResponse.error("Request failed", "Tenant context not found. Please provide X-Tenant-Key header"));
        }

        String ownerId = principal.getName();
        
        try {
            String connectionId = facebookConnectionService.createConnectionWithLongLivedToken(
                ownerId, userAccessToken, pageId, botName);
            
            log.info("✅ Created Facebook connection with long-lived token for page: {}", pageId);
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(connectionId));
            
        } catch (Exception e) {
            log.error("❌ Failed to create Facebook connection with long-lived token ({})",
                    e.getClass().getSimpleName());
            return ResponseEntity.badRequest().body(com.chatbot.shared.dto.ApiResponse.error("Request failed", "Failed to create connection"));
        }
    }

    @PutMapping("/{connectionId}")
    @Operation(
        summary = "Update Facebook connection",
        description = "Update an existing Facebook connection",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Connection updated successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid connection data"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Unauthorized"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Connection not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<String>> updateConnection(@PathVariable UUID connectionId,
                                                   @Valid @RequestBody UpdateFacebookConnectionRequest request,
                                                   Principal principal) {
        requireOwnerOrEditor();
        if (request.pageAccessToken() != null && !legacyTokenEndpointsEnabled) {
            throw new ResponseStatusException(
                    HttpStatus.GONE,
                    "Direct Facebook token updates are disabled; reconnect with OAuth");
        }
        String ownerId = principal.getName();
        facebookConnectionService.updateConnection(connectionId, ownerId, request);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success("Connection updated successfully."));
    }

    private void requireLegacyTokenEndpointsEnabled() {
        if (!legacyTokenEndpointsEnabled) {
            throw new ResponseStatusException(
                    HttpStatus.GONE,
                    "Direct Facebook token connection is disabled; use the OAuth flow");
        }
    }
    
    @GetMapping
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<Page<FacebookConnectionResponse>>> getConnections(
            Principal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        String ownerId = principal.getName();
        Page<FacebookConnectionResponse> connections = facebookConnectionService.getConnectionsByOwnerId(ownerId, page, size);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(connections));
    }

    @GetMapping("/all")
    @Operation(
        summary = "Get all Facebook connections",
        description = "Retrieve all Facebook connections including inactive ones",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "All connections retrieved successfully",
                content = @Content(schema = @Schema(implementation = Page.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Unauthorized")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<Page<FacebookConnectionResponse>>> getConnectionsAll(
            Principal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        String ownerId = principal.getName();
        Page<FacebookConnectionResponse> connections = facebookConnectionService.getConnectionsByOwnerIdAll(ownerId, page, size);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(connections));
    }

    @GetMapping("/bot/{botId}")
    @Operation(
        summary = "Get Facebook connections by bot ID",
        description = "Retrieve all Facebook connections for a specific bot",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Connections retrieved successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Unauthorized"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bot not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<Page<FacebookConnectionResponse>>> getConnectionsByBotId(
            @PathVariable String botId,
            Principal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        String ownerId = principal.getName();
        Page<FacebookConnectionResponse> connections = facebookConnectionService.getConnectionsByBotId(botId, ownerId, page, size);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(connections));
    }

    @GetMapping("/bot/{botId}/list")
    @Operation(
        summary = "Get Facebook connections by bot ID (List format)",
        description = "Retrieve all Facebook connections for a specific bot in list format for frontend compatibility",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Connections retrieved successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Unauthorized"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Bot not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<List<Map<String, Object>>>> getConnectionsByBotIdList(
            @PathVariable String botId,
            Principal principal) {
        String ownerId = principal.getName();
        List<Map<String, Object>> connections = facebookConnectionService.getConnectionsByBotIdList(botId, ownerId);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(connections));
    }    

    @DeleteMapping("/{id}")
    @Operation(
        summary = "Delete Facebook connection (Admin Only)",
        description = "Delete a Facebook connection - requires admin privileges",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Connection deleted successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Admin privileges required"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Connection not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<Map<String, String>>> deleteConnection(@PathVariable String id, Principal principal) {
        requireOwnerOrEditor();
        String ownerId = principal.getName();
        facebookConnectionService.deleteConnection(id, ownerId);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(Map.of(
            "message", "Connection deleted successfully",
            "connectionId", id
        )));
    }
}
