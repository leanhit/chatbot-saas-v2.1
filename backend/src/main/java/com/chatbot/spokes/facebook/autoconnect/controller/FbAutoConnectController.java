package com.chatbot.spokes.facebook.autoconnect.controller;
import lombok.extern.slf4j.Slf4j;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.spokes.facebook.autoconnect.dto.CreateFbAutoConnectRequest;
import com.chatbot.spokes.facebook.autoconnect.dto.FacebookOAuthStartResponse;
import com.chatbot.spokes.facebook.autoconnect.service.FbAutoConnectService;
import com.chatbot.spokes.facebook.autoconnect.service.FacebookOAuthFlowService;
import com.chatbot.spokes.facebook.autoconnect.service.FacebookOAuthStateService;
import com.chatbot.spokes.facebook.autoconnect.dto.AutoConnectResponse;
import com.chatbot.spokes.facebook.autoconnect.dto.AutoConnectClientRequest;
import com.chatbot.spokes.facebook.autoconnect.dto.FacebookPagesRequest;
import com.chatbot.spokes.facebook.connection.service.FacebookConnectionService;
import com.chatbot.spokes.facebook.webhook.service.FacebookApiGraphService;
import com.chatbot.spokes.facebook.connection.dto.CreateFacebookConnectionRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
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
  private final FacebookOAuthFlowService facebookOAuthFlowService;
  private final FacebookApiGraphService facebookApiGraphService;

  @Value("${facebook.autoconnect.legacy-token-endpoints.enabled:false}")
  private boolean legacyTokenEndpointsEnabled;

  public FbAutoConnectController(FbAutoConnectService fbAutoConnectService,
                                 FacebookConnectionService facebookConnectionService,
                                 TenantPermissionValidator permissionValidator,
                                 FacebookOAuthFlowService facebookOAuthFlowService,
                                 FacebookApiGraphService facebookApiGraphService) {
    this.fbAutoConnectService = fbAutoConnectService;
    this.facebookConnectionService = facebookConnectionService;
    this.permissionValidator = permissionValidator;
    this.facebookOAuthFlowService = facebookOAuthFlowService;
    this.facebookApiGraphService = facebookApiGraphService;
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
    requireLegacyTokenEndpointsEnabled();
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
    requireLegacyTokenEndpointsEnabled();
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

  /**
   * List Facebook pages for a user access token.
   * Token is sent in POST body — never exposed in URL query string.
   */
  @PostMapping("/pages")
  public ResponseEntity<ApiResponse<java.util.List<java.util.Map<String, Object>>>> listUserPages(
          @Valid @RequestBody FacebookPagesRequest request, Principal principal) {
    requireOwnerOrEditor();
    java.util.List<java.util.Map<String, Object>> pages =
            facebookApiGraphService.getUserPages(request.userAccessToken());
    return ResponseEntity.ok(ApiResponse.success(pages));
  }

  @PostMapping("/oauth/start")
  public ResponseEntity<ApiResponse<FacebookOAuthStartResponse>> startOAuth(
          @RequestParam String botId, Principal principal) {
    requireOwnerOrEditor();
    facebookConnectionService.assertCanCreateConnection(principal.getName(), botId);
    FacebookOAuthStartResponse response = facebookOAuthFlowService.start(
            TenantContext.getTenantId(), principal.getName(), botId);
    return ResponseEntity.ok(ApiResponse.success(response));
  }

  @GetMapping("/oauth/callback")
  public ResponseEntity<ApiResponse<AutoConnectResponse>> oauthCallback(
          @RequestParam(required = false) String code,
          @RequestParam(required = false) String state,
          @RequestParam(required = false) String error) {
    FacebookOAuthStateService.OAuthState oauthState =
            facebookOAuthFlowService.consumeState(state);
    if (error != null) {
      throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Facebook authorization was not completed");
    }

    String userAccessToken =
            facebookOAuthFlowService.exchangeAuthorizationCode(code);
    TenantContext.setTenantId(oauthState.tenantId());
    try {
      AutoConnectResponse result = fbAutoConnectService.autoConnect(
              oauthState.ownerId(), oauthState.botId(), userAccessToken);
      return ResponseEntity.ok(ApiResponse.success(result));
    } finally {
      TenantContext.clear();
    }
  }

  private void requireLegacyTokenEndpointsEnabled() {
    if (!legacyTokenEndpointsEnabled) {
      throw new ResponseStatusException(
              HttpStatus.GONE,
              "Direct Facebook token connection is disabled; use the OAuth flow");
    }
  }
}