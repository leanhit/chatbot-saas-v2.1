package com.chatbot.spokes.facebook.autoconnect.controller;
import lombok.extern.slf4j.Slf4j;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.spokes.facebook.autoconnect.dto.CreateFbAutoConnectRequest;
import com.chatbot.spokes.facebook.autoconnect.dto.FacebookOAuthStartResponse;
import com.chatbot.spokes.facebook.autoconnect.service.FbAutoConnectService;
import com.chatbot.spokes.facebook.autoconnect.service.FacebookOAuthFlowService;
import com.chatbot.spokes.facebook.autoconnect.service.FacebookOAuthSessionService;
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
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
  private final FacebookOAuthSessionService facebookOAuthSessionService;

  @Value("${facebook.autoconnect.legacy-token-endpoints.enabled:false}")
  private boolean legacyTokenEndpointsEnabled;

  @Value("${facebook.oauth.frontendRedirectUri:http://localhost:8080/penny-connections}")
  private String frontendRedirectUri = "http://localhost:8080/penny-connections";

  public FbAutoConnectController(FbAutoConnectService fbAutoConnectService,
                                 FacebookConnectionService facebookConnectionService,
                                 TenantPermissionValidator permissionValidator,
                                 FacebookOAuthFlowService facebookOAuthFlowService,
                                 FacebookApiGraphService facebookApiGraphService,
                                 FacebookOAuthSessionService facebookOAuthSessionService) {
    this.fbAutoConnectService = fbAutoConnectService;
    this.facebookConnectionService = facebookConnectionService;
    this.permissionValidator = permissionValidator;
    this.facebookOAuthFlowService = facebookOAuthFlowService;
    this.facebookApiGraphService = facebookApiGraphService;
    this.facebookOAuthSessionService = facebookOAuthSessionService;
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
    return ResponseEntity.ok(ApiResponse.success(sanitizePages(pages)));
  }

  /**
   * OAuth callback: exchange code → user token → pages, store them in a
   * short-lived Redis session, then redirect the browser back to the SPA
   * with an opaque session id. No token ever appears in the URL.
   */
  @GetMapping("/oauth/callback")
  public ResponseEntity<Void> oauthCallback(
          @RequestParam(required = false) String code,
          @RequestParam(required = false) String state,
          @RequestParam(required = false) String error) {
    FacebookOAuthStateService.OAuthState oauthState =
            facebookOAuthFlowService.consumeState(state);
    if (error != null) {
      return redirectToSpa("fbOAuthError", "facebook_denied");
    }
    try {
      String userAccessToken =
              facebookOAuthFlowService.exchangeAuthorizationCode(code);
      String fbUserId = facebookApiGraphService.getUserIdFromToken(userAccessToken);
      List<Map<String, Object>> pages = facebookApiGraphService.getUserPages(userAccessToken);
      String sessionId = facebookOAuthSessionService.issue(
              oauthState.tenantId(), oauthState.ownerId(), oauthState.botId(),
              fbUserId, pages);
      return redirectToSpa("fbOAuthSession", sessionId);
    } catch (Exception e) {
      log.error("Facebook OAuth callback failed: {}", e.getMessage());
      return redirectToSpa("fbOAuthError", "oauth_failed");
    }
  }

  /**
   * List pages stored in an OAuth session — access tokens stripped.
   */
  @GetMapping("/oauth/sessions/{sessionId}/pages")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getSessionPages(
          @PathVariable String sessionId, Principal principal) {
    requireOwnerOrEditor();
    FacebookOAuthSessionService.OAuthSession session = facebookOAuthSessionService.get(sessionId);
    requireSessionTenant(session);
    return ResponseEntity.ok(ApiResponse.success(sanitizePages(session.pages())));
  }

  /**
   * Connect the pages the user selected in the OAuth session.
   */
  @PostMapping("/oauth/sessions/{sessionId}/connect")
  public ResponseEntity<ApiResponse<AutoConnectResponse>> connectSessionPages(
          @PathVariable String sessionId,
          @Valid @RequestBody ConnectSessionPagesRequest request,
          Principal principal) {
    requireOwnerOrEditor();
    FacebookOAuthSessionService.OAuthSession session =
            facebookOAuthSessionService.consume(sessionId);
    requireSessionTenant(session);

    List<String> requestedIds = request.pageIds() == null
            ? List.of() : request.pageIds();
    List<Map<String, Object>> selected = new ArrayList<>();
    for (Map<String, Object> page : session.pages()) {
      Object id = page.get("id");
      if (id != null && requestedIds.contains(String.valueOf(id))) {
        selected.add(page);
      }
    }

    TenantContext.setTenantId(session.tenantId());
    try {
      AutoConnectResponse result = fbAutoConnectService.connectSelectedPages(
              session.ownerId(), session.botId(), session.fbUserId(), selected);
      return ResponseEntity.ok(ApiResponse.success(result));
    } finally {
      TenantContext.clear();
    }
  }

  private void requireSessionTenant(FacebookOAuthSessionService.OAuthSession session) {
    Long tenantId = TenantContext.getTenantId();
    if (tenantId == null || !tenantId.equals(session.tenantId())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN,
              "OAuth session does not belong to the current tenant");
    }
  }

  private ResponseEntity<Void> redirectToSpa(String param, String value) {
    String separator = frontendRedirectUri.contains("?") ? "&" : "?";
    return ResponseEntity.status(HttpStatus.FOUND)
            .location(URI.create(frontendRedirectUri + separator + param + "=" + value))
            .build();
  }

  private List<Map<String, Object>> sanitizePages(List<Map<String, Object>> pages) {
    if (pages == null) {
      return List.of();
    }
    List<Map<String, Object>> sanitized = new ArrayList<>();
    for (Map<String, Object> page : pages) {
      Map<String, Object> copy = new HashMap<>(page);
      copy.remove("access_token");
      sanitized.add(copy);
    }
    return sanitized;
  }

  public record ConnectSessionPagesRequest(List<String> pageIds) {}

  @PostMapping("/oauth/start")
  public ResponseEntity<ApiResponse<FacebookOAuthStartResponse>> startOAuth(
          @RequestParam String botId, Principal principal) {
    requireOwnerOrEditor();
    facebookConnectionService.assertCanCreateConnection(principal.getName(), botId);
    FacebookOAuthStartResponse response = facebookOAuthFlowService.start(
            TenantContext.getTenantId(), principal.getName(), botId);
    return ResponseEntity.ok(ApiResponse.success(response));
  }

  private void requireLegacyTokenEndpointsEnabled() {
    if (!legacyTokenEndpointsEnabled) {
      throw new ResponseStatusException(
              HttpStatus.GONE,
              "Direct Facebook token connection is disabled; use the OAuth flow");
    }
  }
}