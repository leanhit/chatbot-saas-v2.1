package com.chatbot.spokes.facebook.user.service;

import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.exception.FacebookTokenException;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import com.chatbot.spokes.facebook.service.FacebookTokenRefreshService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.spokes.facebook.user.dto.FacebookUserInfo;
import com.chatbot.spokes.facebook.user.model.FacebookUser;
import com.chatbot.spokes.facebook.user.repository.FacebookUserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class FacebookUserService {
    private static final String USER_FIELDS = "name,profile_pic";
    
    private final WebClient facebookWebClient;
    private final FacebookConnectionRepository connectionRepository;
    private final FacebookUserRepository facebookUserRepository;
    private final FacebookErrorHandler facebookErrorHandler;
    private final FacebookTokenRefreshService tokenRefreshService;

    /**
     * Lấy thông tin người dùng Facebook thông qua PSID và pageId với unified token handling
     * @param psid PSID của người dùng
     * @param pageId ID của page mà người dùng đang tương tác
     * @return Thông tin người dùng hoặc null nếu không tìm thấy
     */
    public FacebookUserInfo getUserInfo(String psid, String pageId) {
        // 1. Lấy thông tin kết nối Facebook từ database
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            log.warn("Không tìm thấy tenant ID trong context");
            return null;
        }
        Optional<FacebookConnection> connectionOpt = connectionRepository.findByTenantIdAndPageId(tenantId, pageId);
        if (connectionOpt.isEmpty()) {
            log.warn("Không tìm thấy kết nối Facebook cho page: {}", pageId);
            return null;
        }
        FacebookConnection connection = connectionOpt.get();
        
        // 2. Try to get user info with token error handling
        try {
            return getUserInfoWithToken(psid, connection);
        } catch (WebClientResponseException e) {
            if (facebookErrorHandler.isTokenError(e)) {
                FacebookTokenException tokenException = facebookErrorHandler.convertToTokenException(e, pageId);
                if (tokenException != null) {
                    facebookErrorHandler.logTokenError(tokenException);
                    
                    // Attempt token refresh and retry
                    String newToken = tokenRefreshService.refreshTokenOnError(tokenException);
                    if (newToken != null) {
                        log.info("🔄 Retrying getUserInfo with refreshed token for page: {}", pageId);
                        connection.setPageAccessToken(newToken);
                        return getUserInfoWithToken(psid, connection);
                    } else {
                        log.error("❌ Token refresh failed for page: {}, cannot get user info", pageId);
                        return null;
                    }
                }
            }
            log.error("Facebook API error getting user info for psid {} on page {} (HTTP {})",
                    psid, pageId, e.getStatusCode().value());
            return null;
        } catch (Exception e) {
            log.error("Unexpected error getting user info for psid {} on page {} ({})",
                    psid, pageId, e.getClass().getSimpleName());
            return null;
        }
    }
    
    /**
     * Helper method to get user info with specific token
     */
    private FacebookUserInfo getUserInfoWithToken(String psid, FacebookConnection connection) {
        Map<String, Object> response = facebookWebClient.get()
            .uri(uriBuilder -> uriBuilder
                .path("/{psid}")
                .queryParam("fields", USER_FIELDS)
                .queryParam("access_token", connection.getPageAccessToken())
                .build(psid))
            .retrieve()
            .bodyToMono(new org.springframework.core.ParameterizedTypeReference<Map<String, Object>>() {})
            .block();

        // Ánh xạ dữ liệu trả về thành đối tượng FacebookUserInfo
        if (response != null && response.containsKey("name")) {
            return FacebookUserInfo.builder()
                .psid(psid)
                .pageId(connection.getPageId())
                .name((String) response.get("name"))
                .profilePic((String) response.get("profile_pic"))
                .build();
        }
        
        log.warn("Không tìm thấy thông tin người dùng cho PSID: {} trên page: {}", psid, connection.getPageId());
        return null;
    }
    
    /**
     * Lấy thông tin người dùng và bổ sung vào tin nhắn nếu cần
     * @param psid PSID của người dùng
     * @param pageId ID của page
     * @return Thông tin người dùng hoặc null nếu không tìm thấy
     */
    public FacebookUserInfo enrichMessageWithUserInfo(String psid, String pageId) {
        // Có thể thêm logic cache ở đây nếu cần
        return getUserInfo(psid, pageId);
    }

    @Transactional(transactionManager = "facebookTransactionManager", readOnly = true)
    public Page<FacebookUserInfo> searchUsers(String pageId, String keyword, Pageable pageable) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context");
        }
        
        if (keyword == null || keyword.trim().isEmpty()) {
            return facebookUserRepository.findByPageIdAndTenantId(pageId, tenantId, pageable)
                .map(this::mapToUserInfo);
        }
        return facebookUserRepository.searchByPageIdAndTenantIdAndNameContaining(pageId, tenantId, keyword, pageable)
            .map(this::mapToUserInfo);
    }

    @Transactional("facebookTransactionManager")
    public FacebookUserInfo updateOdooPartnerId(String psid, String pageId, Integer odooPartnerId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context");
        }
        
        FacebookUser user = facebookUserRepository.findByPsidAndPageIdAndTenantId(psid, pageId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("User not found with PSID: " + psid));
        
        user.updateOdooPartnerId(odooPartnerId);
        return mapToUserInfo(facebookUserRepository.save(user));
    }

    @Transactional("facebookTransactionManager")
    public FacebookUserInfo syncWithFacebook(String psid, String pageId) {
        FacebookUserInfo userInfo = getUserInfo(psid, pageId);
        if (userInfo == null) {
            throw new EntityNotFoundException("Cannot fetch user info from Facebook for PSID: " + psid);
        }

        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context");
        }
        
        FacebookUser user = facebookUserRepository.findByPsidAndPageIdAndTenantId(psid, pageId, tenantId)
            .orElseGet(() -> {
                FacebookUser newUser = new FacebookUser();
                newUser.setPsid(psid);
                newUser.setPage(connectionRepository.findByTenantIdAndPageId(tenantId, pageId)
                    .orElseThrow(() -> new EntityNotFoundException("Page not found: " + pageId)));
                return newUser;
            });

        user.updateFromFacebook(userInfo.name(), userInfo.profilePic());
        return mapToUserInfo(facebookUserRepository.save(user));
    }

    @Transactional(transactionManager = "facebookTransactionManager", readOnly = true)
    public Page<FacebookUserInfo> findUnmappedUsers(String pageId, Pageable pageable) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context");
        }
        
        return facebookUserRepository.findByPageIdAndTenantIdAndOdooPartnerIdIsNull(pageId, tenantId, pageable)
            .map(this::mapToUserInfo);
    }

    @Transactional(transactionManager = "facebookTransactionManager", readOnly = true)
    public FacebookUserInfo findByOdooPartnerId(Integer odooPartnerId, String pageId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("Không tìm thấy tenant ID trong context");
        }
        
        return facebookUserRepository.findByOdooPartnerIdAndPageIdAndTenantId(odooPartnerId, pageId, tenantId)
            .map(this::mapToUserInfo)
            .orElseThrow(() -> new EntityNotFoundException("User not found with Odoo Partner ID: " + odooPartnerId));
    }

    @Transactional("facebookTransactionManager")
    public void updateSubscription(String psid, String pageId, boolean isSubscribed) {
        // Note: The subscription field was removed, so this method is kept for backward compatibility
        // but doesn't do anything with the subscription status
        log.info("Subscription update requested for user {} on page {}. New status: {}", psid, pageId, isSubscribed);
    }

    private FacebookUserInfo mapToUserInfo(FacebookUser user) {
        return FacebookUserInfo.builder()
            .psid(user.getPsid())
            .pageId(user.getPage().getPageId())
            .name(user.getName())
            .profilePic(user.getProfilePic())
            .odooPartnerId(user.getOdooPartnerId())
            .lastInteraction(user.getLastInteraction())
            .build();
    }
}
