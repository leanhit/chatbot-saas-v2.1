package com.chatbot.spokes.facebook.connection.service;

import com.chatbot.spokes.facebook.api.service.FacebookApiService;
import com.chatbot.spokes.facebook.connection.dto.CreateFacebookConnectionRequest;
import com.chatbot.spokes.facebook.connection.dto.FacebookConnectionResponse;
import com.chatbot.spokes.facebook.connection.dto.UpdateFacebookConnectionRequest;
import com.chatbot.spokes.facebook.connection.mapper.FacebookConnectionResponseMapper;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.guard.TenantAccessGuard;
import com.chatbot.core.tenant.service.PackageLimitValidationService;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.events.FacebookConnectionCreatedEvent;
import com.chatbot.spokes.facebook.events.FacebookConnectionUpdatedEvent;
import com.chatbot.spokes.facebook.events.FacebookEventProducer;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.spokes.facebook.connection.exception.*;
import com.chatbot.shared.exceptions.ResourceNotFoundException;

import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.UserRepository;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import com.chatbot.spokes.facebook.webhook.service.FacebookApiGraphService;
import com.chatbot.spokes.facebook.outbound.repository.FacebookOutboundMessageRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.HashMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.core.ParameterizedTypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class FacebookConnectionService {

    private final FacebookConnectionRepository connectionRepository;
    private final PennyBotManager pennyBotManager;
    private final UserRepository userRepository;
    private final TenantMemberRepository tenantMemberRepository;
    private final FacebookApiService facebookApiService;
    private final WebClient facebookWebClient;
    private final FacebookErrorHandler facebookErrorHandler;
    private final FacebookEventProducer facebookEventProducer;
    private final FacebookConnectionResponseMapper facebookConnectionResponseMapper;
    private final PackageLimitValidationService limitValidationService;
    private final TenantAccessGuard tenantAccessGuard;
    private final FacebookApiGraphService facebookApiGraphService;
    private final FacebookOutboundMessageRepository facebookOutboundMessageRepository;

    public String createConnection(String ownerId, CreateFacebookConnectionRequest request) {
        assertCanCreateConnection(ownerId, request.botId());

        // Enforce package channel connection limit before creating bot/connection
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Không tìm thấy tenant ID trong context");
        }
        limitValidationService.validateChannelConnection(tenantId, "FACEBOOK");
        
        // 1. AUTO-CREATE PENNY BOT nếu chưa có botId
        String botId = request.botId();
        if (botId == null || botId.isEmpty()) {
            log.info("🤖 Auto-creating Penny bot for connection");
            PennyBot newBot = pennyBotManager.autoCreateBotForConnection(ownerId, request.pageId());
            if (newBot == null) {
                throw new RuntimeException("Failed to auto-create Penny bot for connection");
            }

            botId = newBot.getId().toString();
            log.info("✅ Auto-created Penny bot: {}", botId);
        } else {
            // Validate bot ownership and existence for the tenant
            try {
                PennyBot bot = pennyBotManager.getBot(UUID.fromString(botId));
                log.info("🔍 Using existing bot: {} ({})", botId, bot.getBotName());
            } catch (Exception e) {
                throw new RuntimeException("Invalid bot or bot does not belong to your tenant: " + botId, e);
            }
        }

        // 2. KIỂM TRA TÍNH DUY NHẤT CỦA FANPAGE
        if (connectionRepository.findByTenantIdAndPageIdAndIsActiveTrue(tenantId, request.pageId()).isPresent()) {
            throw new ResourceAlreadyExistsException(
                "Fanpage with ID " + request.pageId() + " is already connected to an active bot. Please disconnect the existing bot first."
            );
        }
        
        // 3. TẠO KẾT NỐI MỚI hoặc KHÔI PHỤC bản ghi soft-deleted (giữ connection_id → conversation liền mạch)
        FacebookConnection existingAny = connectionRepository
                .findByTenantIdAndPageId(tenantId, request.pageId())
                .filter(c -> c.getDeletedAt() != null)
                .orElse(null);

        FacebookConnection newConnection;
        if (existingAny != null) {
            log.info("♻️ Khôi phục connection đã soft-delete cho page {} (id={})", request.pageId(), existingAny.getId());
            newConnection = existingAny;
            newConnection.setDeletedAt(null);
            newConnection.setDeletedBy(null);
            newConnection.setBotId(botId);
            newConnection.setBotName(request.botName());
            newConnection.setFanpageUrl(request.fanpageUrl());
            newConnection.setOwnerId(ownerId);
            newConnection.setFbUserId("");
            newConnection.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
            newConnection.setEnabled(request.isEnabled());
            newConnection.setActive(true);
        } else {
            newConnection = new FacebookConnection();
            newConnection.setId(UUID.randomUUID());
            newConnection.setBotId(botId);
            newConnection.setBotName(request.botName());
            newConnection.setPageId(request.pageId());
            newConnection.setFanpageUrl(request.fanpageUrl());
            newConnection.setOwnerId(ownerId);
            newConnection.setFbUserId("");
            newConnection.setCreatedAt(DateUtils.nowUtcLocalDateTime());
            newConnection.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
            newConnection.setEnabled(request.isEnabled());
            newConnection.setActive(true);
        }

        // 3.1 TOKEN EXCHANGE LOGIC (like traloitudongV2)
        String pageAccessToken = request.pageAccessToken();
        
        // Nếu có userAccessToken, convert sang long-lived token và lấy page access token
        if (request.userAccessToken() != null && !request.userAccessToken().isEmpty()) {
            log.info("🔄 Converting user access token to long-lived token for page exchange");
            
            try {
                // Convert user token to long-lived token
                String longLivedUserToken = facebookApiService.getLongLivedUserToken(request.userAccessToken());
                if (longLivedUserToken == null) {
                    throw new RuntimeException("Failed to convert user access token to long-lived token");
                }
                
                // Get pages with long-lived token to find the correct page access token
                List<Map<String, Object>> userPages = facebookApiService.getUserPages(longLivedUserToken);
                if (userPages == null || userPages.isEmpty()) {
                    throw new RuntimeException("No pages found for user token");
                }
                
                // Find the specific page that matches the requested pageId
                Map<String, Object> targetPage = userPages.stream()
                    .filter(page -> page.get("id").equals(request.pageId()))
                    .findFirst()
                    .orElse(null);
                
                if (targetPage == null) {
                    throw new RuntimeException("Page ID " + request.pageId() + " not found in user's pages");
                }
                
                // Extract page access token from the page data
                pageAccessToken = (String) targetPage.get("access_token");
                log.info("✅ Successfully retrieved page access token for page: {}", request.pageId());
                
            } catch (Exception e) {
                log.error("❌ Failed to exchange token for page {} ({})",
                        request.pageId(), e.getClass().getSimpleName());
                throw new RuntimeException("Token exchange failed");
            }
        }
        
        // Set the page access token (either from request or from token exchange)
        newConnection.setPageAccessToken(pageAccessToken);

        FacebookConnection savedConnection = connectionRepository.save(newConnection);
        
        // Publish event for other spokes - DECOUPLED ARCHITECTURE
        FacebookConnectionCreatedEvent event = FacebookConnectionCreatedEvent.builder()
                .connectionId(savedConnection.getId())
                .tenantId(savedConnection.getTenantId())
                .botId(savedConnection.getBotId())
                .botName(savedConnection.getBotName())
                .pageId(savedConnection.getPageId())
                .ownerId(savedConnection.getOwnerId())
                .createdAt(savedConnection.getCreatedAt())
                .build();
        facebookEventProducer.publishConnectionCreated(event);
        
        return savedConnection.getId().toString();
    }

    public void assertCanCreateConnection(String userId, String botId) {
        if (!canCreateConnections(userId, botId)) {
            throw new InsufficientPermissionException("Insufficient privileges to create connections.");
        }
    }

    /**
     * Create connection with long-lived page access token (from traloitudongV2 logic)
     * @param ownerId Owner ID
     * @param userAccessToken Short-lived user access token from Facebook Login
     * @param pageId Facebook Page ID
     * @param botName Bot name
     * @return Connection ID
     */
    public String createConnectionWithLongLivedToken(String ownerId, String userAccessToken, String pageId, String botName) {
        log.info("🔗 Creating Facebook connection with long-lived token conversion");
        
        try {
            // 1. Get user's Facebook pages using long-lived token conversion
            List<Map<String, Object>> userPages = facebookApiService.getUserPages(userAccessToken);
            
            // 2. Find the specific page
            Map<String, Object> targetPage = null;
            for (Map<String, Object> page : userPages) {
                if (pageId.equals(page.get("id"))) {
                    targetPage = page;
                    break;
                }
            }
            
            if (targetPage == null) {
                throw new RuntimeException("Page ID " + pageId + " not found in user's managed pages");
            }
            
            // 3. Extract long-lived page access token
            String pageAccessToken = (String) targetPage.get("access_token");
            if (pageAccessToken == null || pageAccessToken.isEmpty()) {
                throw new RuntimeException("No access token found for page " + pageId);
            }
            
            log.info("✅ Obtained long-lived page access token for page: {}", pageId);
            
            // 4. Auto-create bot if needed
            String botId = null;
            try {
                PennyBot newBot = pennyBotManager.autoCreateBotForConnection(ownerId, pageId);
                if (newBot != null) {
                    botId = newBot.getId().toString();
                    log.info("✅ Auto-created bot: {}", botId);
                }
            } catch (Exception e) {
                log.warn("⚠️ Failed to auto-create bot: {}", e.getMessage());
            }
            
            // 5. Create connection request
            CreateFacebookConnectionRequest request = CreateFacebookConnectionRequest.builder()
                    .botId(botId)
                    .botName(botName)
                    .pageId(pageId)
                    .pageAccessToken(pageAccessToken)
                    .fanpageUrl("https://facebook.com/" + pageId)
                    .isEnabled(true)
                    .build();
            
            // 6. Create connection using existing method
            return createConnection(ownerId, request);
            
        } catch (Exception e) {
            log.error("❌ Failed to create Facebook connection with long-lived token for page {} ({})",
                    pageId, e.getClass().getSimpleName());
            throw new RuntimeException("Failed to create Facebook connection");
        }
    }

    public List<FacebookConnectionResponse> getConnectionsByOwnerId(String ownerId) {
        // Check view permissions
        if (!canViewConnections(ownerId)) {
            throw new RuntimeException("Insufficient privileges to view connections.");
        }
        
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context");
        }
        List<FacebookConnection> connections = connectionRepository.findByOwnerIdAndIsActiveTrueAndTenantId(ownerId, tenantId);
        return connections.stream()
                .map(facebookConnectionResponseMapper::toResponse)
                .collect(Collectors.toList());
    }

    public Page<FacebookConnectionResponse> getConnectionsByOwnerId(String ownerId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context");
        }
        Page<FacebookConnection> connectionsPage = connectionRepository.findByOwnerIdAndIsActiveTrueAndTenantId(ownerId, tenantId, pageable);
        List<FacebookConnectionResponse> dtoList = connectionsPage.getContent().stream()
                .map(facebookConnectionResponseMapper::toResponse)
                .collect(Collectors.toList());
        return new PageImpl<>(dtoList, pageable, connectionsPage.getTotalElements());
    }

    
    public List<FacebookConnectionResponse> getConnectionsByOwnerIdAll(String ownerId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context");
        }
        List<FacebookConnection> connections = connectionRepository.findByOwnerIdAndTenantId(ownerId, tenantId);
        return connections.stream()
                .map(facebookConnectionResponseMapper::toResponse)
                .collect(Collectors.toList());
    }

    public Page<FacebookConnectionResponse> getConnectionsByOwnerIdAll(String ownerId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context");
        }
        Page<FacebookConnection> connectionsPage = connectionRepository.findByOwnerIdAndTenantId(ownerId, tenantId, pageable);
        List<FacebookConnectionResponse> dtoList = connectionsPage.getContent().stream()
                .map(facebookConnectionResponseMapper::toResponse)
                .collect(Collectors.toList());
        return new PageImpl<>(dtoList, pageable, connectionsPage.getTotalElements());
    }

    public Page<FacebookConnectionResponse> getConnectionsByBotId(String botId, String ownerId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context");
        }
        
        // Get connections by botId and verify ownership
        Page<FacebookConnection> connectionsPage = connectionRepository.findByBotIdAndOwnerIdAndTenantId(botId, ownerId, tenantId, pageable);
        List<FacebookConnectionResponse> dtoList = connectionsPage.getContent().stream()
                .map(facebookConnectionResponseMapper::toResponse)
                .collect(Collectors.toList());
        return new PageImpl<>(dtoList, pageable, connectionsPage.getTotalElements());
    }

    public List<Map<String, Object>> getConnectionsByBotIdList(String botId, String ownerId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context");
        }
        
        // Get connections by botId and verify ownership
        List<FacebookConnection> connections = connectionRepository.findByBotIdAndOwnerIdAndTenantId(botId, ownerId, tenantId);
        return connections.stream()
                .map(this::convertToMap)
                .collect(Collectors.toList());
    }



    // Convert to Map format for frontend compatibility
    private Map<String, Object> convertToMap(FacebookConnection connection) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", connection.getId().toString());
        map.put("botId", connection.getBotId());
        map.put("name", connection.getBotName());
        map.put("platform", "facebook");
        map.put("connectionType", "FACEBOOK");
        map.put("pageId", connection.getPageId());
        map.put("fanpageUrl", connection.getFanpageUrl());
        map.put("isActive", connection. isActive());
        map.put("isHealthy", connection.getIsHealthy() != null ? connection.getIsHealthy() : (connection. isActive() && connection.isEnabled()));
        map.put("isEnabled", connection.isEnabled());
        map.put("createdAt", connection.getCreatedAt().toString());
        map.put("updatedAt", connection.getUpdatedAt().toString());
        map.put("lastUsedAt", connection.getLastUsedAt() != null ? connection.getLastUsedAt().toString() : null);
        map.put("lastHealthCheckAt", connection.getLastHealthCheckAt() != null ? connection.getLastHealthCheckAt().toString() : null);
        map.put("healthCheckFailures", connection.getHealthCheckFailures() != null ? connection.getHealthCheckFailures() : 0);
        map.put("description", "Facebook connection for page: " + connection.getPageId());
        return map;
    }

    public void updateConnection(UUID connectionId, String ownerId, UpdateFacebookConnectionRequest request) {
        FacebookConnection connection = connectionRepository.findById(connectionId)
                .orElseThrow(() -> new RuntimeException("Connection not found."));

        if (connection.getDeletedAt() != null) {
            throw new RuntimeException("Connection has been deleted. Please reconnect the page instead.");
        }

        // Check update permissions
        if (!canUpdateConnection(ownerId, connection)) {
            throw new RuntimeException("Insufficient privileges to update this connection.");
        }
        if (request.botName() != null) {
            connection.setBotName(request.botName());
        }
        if (request.botId() != null) {
            connection.setBotId(request.botId());
        }
        if (request.pageAccessToken() != null) {
            connection.setPageAccessToken(request.pageAccessToken());
        }
        if (request.fanpageUrl() != null) {
            connection.setFanpageUrl(request.fanpageUrl());
        }
        if (request.pageId() != null) {
            connection.setPageId(request.pageId());
        }
        if (request.isEnabled() != null) {
            connection.setEnabled(request.isEnabled());
        }
        if (request.isActive() != null) {
            connection.setActive(request.isActive());
        }
        connection.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
        FacebookConnection updatedConnection = connectionRepository.save(connection);
        
        // Publish event for other spokes - DECOUPLED ARCHITECTURE
        FacebookConnectionUpdatedEvent event = FacebookConnectionUpdatedEvent.builder()
                .connectionId(updatedConnection.getId())
                .tenantId(updatedConnection.getTenantId())
                .botId(updatedConnection.getBotId())
                .pageId(updatedConnection.getPageId())
                .isActive(updatedConnection. isActive())
                .isEnabled(updatedConnection.isEnabled())
                .updatedAt(updatedConnection.getUpdatedAt())
                .build();
        facebookEventProducer.publishConnectionUpdated(event);
    }

    public void deleteConnection(String id, String ownerId) {
        // Check admin permissions (System ADMIN or Tenant ADMIN/OWNER)
        if (!hasAdminPrivileges(ownerId)) {
            throw new com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException("Admin privileges required to delete connections.");
        }
        
        UUID connectionId = UUID.fromString(id);

        FacebookConnection connection = connectionRepository.findById(connectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Connection not found: " + id));

        // Verify tenant scope thay vì khóa cứng ownerId — OWNER/ADMIN khác trong cùng tenant vẫn xóa được
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null || !tenantId.equals(connection.getTenantId())) {
            throw new org.springframework.security.access.AccessDeniedException("Access denied: Connection belongs to another tenant.");
        }

        if (connection.getDeletedAt() != null) {
            log.info("ℹ️ Connection {} đã được soft-delete trước đó, bỏ qua.", connectionId);
            return;
        }

        // Unsubscribe webhook TRƯỚC khi xóa token (best-effort, ngoài transaction)
        String pageId = connection.getPageId();
        String pageAccessToken = connection.getPageAccessToken();
        if (pageId != null && pageAccessToken != null) {
            try {
                facebookApiGraphService.unsubscribePageFromWebhook(pageId, pageAccessToken);
            } catch (Exception e) {
                log.warn("⚠️ Không hủy được webhook subscription cho page {} khi xóa connection: {}",
                        pageId, e.getMessage());
            }
        }

        log.info("🗑️ Soft-deleting Facebook connection: {} by {}", connectionId, ownerId);
        connection.setActive(false);
        connection.setEnabled(false);
        connection.setDeletedAt(DateUtils.nowUtcLocalDateTime());
        connection.setDeletedBy(ownerId);
        connection.setPageAccessToken(null);
        connection.setUserAccessToken(null);
        connection.setTokenExpiresAt(null);
        connection.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
        connectionRepository.save(connection);

        // Hủy các outbound message đang chờ của connection này
        try {
            int failed = facebookOutboundMessageRepository.failPendingForConnection(
                    connectionId, DateUtils.nowUtcLocalDateTime());
            if (failed > 0) {
                log.info("🚫 Đã hủy {} outbound message PENDING của connection {}", failed, connectionId);
            }
        } catch (Exception e) {
            log.warn("⚠️ Không hủy được outbound PENDING cho connection {}: {}", connectionId, e.getMessage());
        }
    }

    private boolean hasAdminPrivileges(String userId) {
        try {
            Long tenantId = TenantContext.getTenantId();
            if (tenantId == null) {
                return false;
            }

            if (tenantAccessGuard.allowAdminBreakGlass(tenantId, userId, "FACEBOOK_CONNECTION_DELETE")) {
                return true;
            }

            User user = userRepository.findByEmail(userId)
                    .orElse(null);
            if (user == null) return false;

            TenantMember tenantMember = tenantMemberRepository
                    .findByTenant_IdAndUserId(tenantId, user.getId())
                    .orElse(null);

            return tenantMember != null &&
                   tenantMember.getStatus() == MembershipStatus.ACTIVE &&
                   tenantMember.getRole() == TenantRole.OWNER;
        } catch (Exception e) {
            log.error("Error checking admin privileges for user: {}", userId, e);
            return false;
        }
    }
    
    private boolean canCreateConnections(String userId, String botId) {
        try {
            Long tenantId = TenantContext.getTenantId();
            if (tenantId == null) return false;

            // System ADMIN break-glass đi qua TenantAccessGuard để ghi audit log
            if (tenantAccessGuard.allowAdminBreakGlass(tenantId, userId, "FACEBOOK_CONNECTION_CREATE")) {
                return true;
            }

            User user = userRepository.findByEmail(userId).orElse(null);
            if (user == null) return false;
            
            TenantMember member = tenantMemberRepository
                    .findByTenant_IdAndUserId(tenantId, user.getId())
                    .orElse(null);
            
            if (member == null || member.getStatus() != MembershipStatus.ACTIVE) {
                return false;
            }
            
            // OWNER: Can create connections for any bot
            if (member.getRole() == TenantRole.OWNER) {
                return true;
            }
            
            // EDITOR: Can create connections for their own bots
            if (member.getRole() == TenantRole.EDITOR) {
                if (botId != null && !botId.isEmpty()) {
                    try {
                        PennyBot bot = pennyBotManager.getBot(UUID.fromString(botId));
                        return bot.getOwnerId().equals(userId);
                    } catch (Exception e) {
                        log.error("Error validating bot ownership for user {}: {}", userId, e.getMessage());
                        return false;
                    }
                }
                return true;
            }
            
            // MEMBER: Cannot create
            return false;
            
        } catch (Exception e) {
            log.error("Error checking create permissions for user: {}", userId, e);
            return false;
        }
    }
    
    private boolean canUpdateConnection(String userId, FacebookConnection connection) {
        try {
            Long auditTenantId = connection.getTenantId() != null
                    ? connection.getTenantId()
                    : TenantContext.getTenantId();

            // System ADMIN break-glass đi qua TenantAccessGuard để ghi audit log
            if (tenantAccessGuard.allowAdminBreakGlass(auditTenantId, userId, "FACEBOOK_CONNECTION_UPDATE")) {
                return true;
            }

            User user = userRepository.findByEmail(userId).orElse(null);
            if (user == null) return false;
            
            // Owner can always update their own connections
            if (connection.getOwnerId().equals(userId)) {
                return true;
            }
            
            Long tenantId = TenantContext.getTenantId();
            if (tenantId == null) return false;
            
            TenantMember member = tenantMemberRepository
                    .findByTenant_IdAndUserId(tenantId, user.getId())
                    .orElse(null);
            
            if (member == null || member.getStatus() != MembershipStatus.ACTIVE) {
                return false;
            }
            
            // OWNER: Can update any connection in tenant
            return member.getRole() == TenantRole.OWNER;
            
        } catch (Exception e) {
            log.error("Error checking update permissions for user: {}", userId, e);
            return false;
        }
    }
    
    /**
     * Perform health check for a Facebook connection using Facebook Graph API ping test
     * Updates isHealthy, lastHealthCheckAt, and healthCheckFailures fields
     */
    @Transactional("facebookTransactionManager")
    public boolean performHealthCheck(UUID connectionId) {
        try {
            FacebookConnection connection = connectionRepository.findById(connectionId)
                    .orElseThrow(() -> new RuntimeException("Connection not found: " + connectionId));
            
            return performHealthCheckForConnection(connection);
        } catch (Exception e) {
            log.error("Error performing health check for connection {} ({})",
                    connectionId, e.getClass().getSimpleName());
            return false;
        }
    }
    
    /**
     * Perform health check for a specific connection
     */
    private boolean performHealthCheckForConnection(FacebookConnection connection) {
        String pageId = connection.getPageId();
        String pageAccessToken = connection.getPageAccessToken();
        
        try {
            log.debug("🔍 Performing health check for page: {}", pageId);
            
            // Test the page access token by making a simple Graph API call
            Map<String, Object> response = facebookWebClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/" + pageId)
                            .queryParam("fields", "id,name")
                            .queryParam("access_token", pageAccessToken)
                            .build())
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .block();
            
            boolean isHealthy = response != null && response.containsKey("id");
            
            // Update connection health status
            connection.setIsHealthy(isHealthy);
            connection.setLastHealthCheckAt(DateUtils.nowUtcLocalDateTime());
            connection.setLastUsedAt(DateUtils.nowUtcLocalDateTime()); // Update last used time on successful health check
            
            if (isHealthy) {
                connection.setHealthCheckFailures(0); // Reset failure count on success
                log.debug("✅ Health check passed for page: {}", pageId);
            } else {
                int failures = (connection.getHealthCheckFailures() != null ? connection.getHealthCheckFailures() : 0) + 1;
                connection.setHealthCheckFailures(failures);
                log.warn("⚠️ Health check failed for page: {} (failure count: {})", pageId, failures);
            }
            
            connectionRepository.save(connection);
            return isHealthy;
            
        } catch (WebClientResponseException e) {
            boolean isTokenError = facebookErrorHandler.isTokenError(e.getResponseBodyAsString());
            
            connection.setIsHealthy(false);
            connection.setLastHealthCheckAt(DateUtils.nowUtcLocalDateTime());
            int failures = (connection.getHealthCheckFailures() != null ? connection.getHealthCheckFailures() : 0) + 1;
            connection.setHealthCheckFailures(failures);
            connectionRepository.save(connection);
            
            if (isTokenError) {
                log.warn("🔑 Token error during health check for page {} (HTTP {})",
                        pageId, e.getStatusCode().value());
            } else {
                log.error("❌ Facebook API error during health check for page {} (HTTP {})",
                        pageId, e.getStatusCode().value());
            }
            return false;
            
        } catch (Exception e) {
            connection.setIsHealthy(false);
            connection.setLastHealthCheckAt(DateUtils.nowUtcLocalDateTime());
            int failures = (connection.getHealthCheckFailures() != null ? connection.getHealthCheckFailures() : 0) + 1;
            connection.setHealthCheckFailures(failures);
            connectionRepository.save(connection);
            
            log.error("❌ Error during health check for page {} ({})",
                    pageId, e.getClass().getSimpleName());
            return false;
        }
    }
    
    /**
     * Scheduled health check for all active connections
     * Runs every 30 minutes
     */
    @org.springframework.scheduling.annotation.Scheduled(fixedRate = 30 * 60 * 1000) // Every 30 minutes
    @net.javacrumbs.shedlock.spring.annotation.SchedulerLock(
        name = "FacebookConnectionService_performScheduledHealthChecks",
        lockAtMostFor = "25m",
        lockAtLeastFor = "1m"
    )
    @Transactional("facebookTransactionManager")
    public void performScheduledHealthChecks() {
        log.info("🔍 Starting scheduled health checks for Facebook connections");
        
        try {
            Long tenantId = TenantContext.getTenantId();
            // For scheduled job, we need to check all tenants, not just current context
            // So we'll get all active connections
            List<FacebookConnection> allActiveConnections = connectionRepository.findByIsActiveTrue();
            
            if (allActiveConnections.isEmpty()) {
                log.info("✅ No active connections to check");
                return;
            }
            
            log.info("📊 Checking {} active connections", allActiveConnections.size());
            
            int healthyCount = 0;
            int unhealthyCount = 0;
            
            for (FacebookConnection connection : allActiveConnections) {
                try {
                    // Set tenant context for each connection
                    TenantContext.setTenantId(connection.getTenantId());
                    
                    if (performHealthCheckForConnection(connection)) {
                        healthyCount++;
                    } else {
                        unhealthyCount++;
                    }
                } catch (Exception e) {
                    unhealthyCount++;
                    log.error("❌ Health check failed for connection {} ({})",
                            connection.getId(), e.getClass().getSimpleName());
                } finally {
                    TenantContext.clear();
                }
            }
            
            log.info("🏁 Scheduled health checks completed. Healthy: {}, Unhealthy: {}", healthyCount, unhealthyCount);
            
        } catch (Exception e) {
            log.error("❌ Error during scheduled health checks ({})", e.getClass().getSimpleName());
        }
    }
    
    /**
     * Update last used time for a connection (called when connection is used for messaging)
     */
    @Transactional("facebookTransactionManager")
    public void updateLastUsedTime(UUID connectionId) {
        try {
            FacebookConnection connection = connectionRepository.findById(connectionId)
                    .orElse(null);
            
            if (connection != null) {
                connection.setLastUsedAt(DateUtils.nowUtcLocalDateTime());
                connectionRepository.save(connection);
                log.debug("🕐 Updated last used time for connection: {}", connectionId);
            }
        } catch (Exception e) {
            log.error("Error updating last used time for connection {}: {}", connectionId, e.getMessage());
        }
    }
    
    private boolean canViewConnections(String userId) {
        try {
            Long tenantId = TenantContext.getTenantId();
            if (tenantId == null) return false;

            // System ADMIN break-glass đi qua TenantAccessGuard để ghi audit log
            if (tenantAccessGuard.allowAdminBreakGlass(tenantId, userId, "FACEBOOK_CONNECTION_VIEW")) {
                return true;
            }

            User user = userRepository.findByEmail(userId).orElse(null);
            if (user == null) return false;
            
            TenantMember member = tenantMemberRepository
                    .findByTenant_IdAndUserId(tenantId, user.getId())
                    .orElse(null);
            
            return member != null && member.getStatus() == MembershipStatus.ACTIVE;
            
        } catch (Exception e) {
            log.error("Error checking view permissions for user: {}", userId, e);
            return false;
        }
    }
}
