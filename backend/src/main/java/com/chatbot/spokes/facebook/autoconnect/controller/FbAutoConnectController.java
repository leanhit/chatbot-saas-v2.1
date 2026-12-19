package com.chatbot.spokes.facebook.autoconnect.controller;
import lombok.extern.slf4j.Slf4j;

import com.chatbot.core.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.spokes.facebook.autoconnect.dto.CreateFbAutoConnectRequest;
import com.chatbot.spokes.facebook.autoconnect.service.FbAutoConnectService;
import com.chatbot.spokes.facebook.autoconnect.dto.AutoConnectResponse;
import com.chatbot.spokes.facebook.autoconnect.dto.AutoConnectClientRequest;
import com.chatbot.spokes.facebook.connection.service.FacebookConnectionService;
import com.chatbot.spokes.facebook.connection.dto.CreateFacebookConnectionRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.shared.exceptions.ErrorCode;

@RestController
@RequestMapping("/api/connection/facebook/auto-connect")
@Slf4j
public class FbAutoConnectController {

  private final FbAutoConnectService fbAutoConnectService;
  private final FacebookConnectionService facebookConnectionService;
  private final TenantPermissionValidator permissionValidator;

  public FbAutoConnectController(FbAutoConnectService fbAutoConnectService,
                                 FacebookConnectionService facebookConnectionService,
                                 TenantPermissionValidator permissionValidator) {
    this.fbAutoConnectService = fbAutoConnectService;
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

  @PostMapping("/auto")
  public ResponseEntity<ApiResponse<AutoConnectResponse>> autoConnect(@Valid @RequestBody CreateFbAutoConnectRequest request,
                          Principal principal) {
    requireOwnerOrEditor();
    String ownerId = principal.getName();

    log.info("📩 Received auto-connect request for bot {}", request.botId());

    // Thay đổi kiểu dữ liệu nhận về
    AutoConnectResponse result = fbAutoConnectService.autoConnect(
        ownerId,
        request.botId(),
        request.userAccessToken()
    );

    // Trả về đối tượng kết quả chi tiết
    return ResponseEntity.ok(ApiResponse.success(result));
  }

  @PostMapping("/client")
  public ResponseEntity<ApiResponse<AutoConnectResponse>> autoConnectClient(@Valid @RequestBody AutoConnectClientRequest request,
                              Principal principal) {
    requireOwnerOrEditor();
    String ownerId = principal.getName();
    
    log.info("📩 Received auto-connect-client request for {} connections", request.connections().size());

    // Process each connection in the list
    int successCount = 0;
    int failureCount = 0;
    StringBuilder message = new StringBuilder();
    
    for (AutoConnectClientRequest.ConnectionData connectionData : request.connections()) {
      try {
        // Create Facebook connection request
        CreateFacebookConnectionRequest fbRequest = CreateFacebookConnectionRequest.builder()
                .botId(connectionData.botId())
                .botName(connectionData.botName())
                .pageId(connectionData.pageId())
                .fanpageUrl(connectionData.fanpageUrl())
                .userAccessToken(connectionData.userAccessToken())
                .isEnabled(connectionData.isEnabled() != null ? connectionData.isEnabled() : true)
                .build();
        
        // Use FacebookConnectionService to create connection
        facebookConnectionService.createConnection(ownerId, fbRequest);
        successCount++;
        
      } catch (Exception e) {
        log.error("Failed to create connection for page {} ({})",
            connectionData.pageId(), e.getClass().getSimpleName());
        failureCount++;
        message.append("Failed to connect page ").append(connectionData.pageId()).append("; ");
      }
    }
    
    // Build response
    String finalMessage = message.length() > 0 ? message.toString() : 
      String.format("Successfully connected %d pages. %d pages failed.", successCount, failureCount);
    
    AutoConnectResponse result = AutoConnectResponse.builder()
            .isSuccess(failureCount == 0)
            .message(finalMessage)
            .build();
    
    return ResponseEntity.ok(ApiResponse.success(result));
  }
}