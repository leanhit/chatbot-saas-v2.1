package com.chatbot.spokes.facebook.service;

import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.exception.FacebookTokenException;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.core.kernel.tenant.TenantContext;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import com.chatbot.shared.utils.DateUtils;

/**
 * Unified Facebook Token Refresh Service
 * Handles both proactive scheduled refresh and reactive error-based refresh
 */
@Service
@Slf4j
public class FacebookTokenRefreshService {
    
    private final FacebookConnectionRepository connectionRepository;
    private final FacebookErrorHandler facebookErrorHandler;
    private final WebClient webClient;
    private final FacebookMetricsService facebookMetricsService;
    
    @Value("${facebook.autoConnect.appId}")
    private String appId;
    
    @Value("${facebook.autoConnect.appSecret}")
    private String appSecret;

    public FacebookTokenRefreshService(FacebookConnectionRepository connectionRepository,
                                      FacebookErrorHandler facebookErrorHandler,
                                      @Qualifier("facebookWebClient") WebClient webClient,
                                      FacebookMetricsService facebookMetricsService) {
        this.connectionRepository = connectionRepository;
        this.facebookErrorHandler = facebookErrorHandler;
        this.webClient = webClient;
        this.facebookMetricsService = facebookMetricsService;
    }
    
    // Cache to prevent multiple refresh attempts for same page
    private final Map<String, LocalDateTime> refreshInProgress = new ConcurrentHashMap<>();
    private static final long REFRESH_COOLDOWN_MINUTES = 5;
    
    // Retry configuration
    private static final int MAX_RETRY_ATTEMPTS = 3;
    private static final long RETRY_DELAY_MS = 1000; // 1 second initial delay
    
    // Token revocation tracking
    private final Map<String, AtomicInteger> refreshFailureCounts = new ConcurrentHashMap<>();
    private static final int MAX_REFRESH_FAILURES = 5; // After this many failures, mark as potentially revoked
    
    /**
     * Scheduled proactive refresh - runs daily at 2 AM
     * Refresh tokens that will expire in next 7 days
     */
    @Scheduled(cron = "0 0 2 * * ?")
    @SchedulerLock(name = "FacebookTokenRefreshService_refreshExpiringTokensProactively", lockAtMostFor = "2h", lockAtLeastFor = "1h")
    @Transactional("facebookTransactionManager")
    public void refreshExpiringTokensProactively() {
        log.info("🔄 Starting proactive Facebook token refresh check");
        
        try {
            LocalDateTime expiryThreshold = DateUtils.nowUtcLocalDateTime().plusDays(7);
            List<FacebookConnection> expiringConnections = connectionRepository
                .findTokensExpiringBefore(expiryThreshold);
            
            if (expiringConnections.isEmpty()) {
                log.info("✅ No tokens expiring in next 7 days");
                return;
            }
            
            log.info("📊 Found {} tokens expiring soon, starting refresh", expiringConnections.size());
            
            int successCount = 0;
            int failureCount = 0;
            
            for (FacebookConnection connection : expiringConnections) {
                try {
                    if (refreshToken(connection)) {
                        successCount++;
                    } else {
                        failureCount++;
                    }
                } catch (Exception e) {
                    failureCount++;
                    logSafeFailure("Refreshing token", connection.getPageId(), e);
                }
            }
            
            log.info("🏁 Proactive refresh completed. Success: {}, Failures: {}", 
                    successCount, failureCount);
            
        } catch (Exception e) {
            logSafeFailure("Proactive token refresh", null, e);
        }
    }
    
    /**
     * Reactive refresh - called when token error is detected
     */
    @Transactional("facebookTransactionManager")
    public String refreshTokenOnError(FacebookTokenException tokenException) {
        String pageId = tokenException.getPageId();
        log.warn("🔄 Reactive token refresh triggered for page: {}", pageId);
        
        // Check if refresh is already in progress
        if (isRefreshInProgress(pageId)) {
            log.warn("⚠️ Token refresh already in progress for page: {}", pageId);
            return null;
        }
        
        try {
            Optional<FacebookConnection> connectionOpt = findConnectionByPageId(pageId);
            if (connectionOpt.isEmpty()) {
                log.error("❌ Connection not found for page: {}", pageId);
                return null;
            }
            
            FacebookConnection connection = connectionOpt.get();
            if (refreshToken(connection)) {
                log.info("✅ Reactive refresh successful for page: {}", pageId);
                return connection.getPageAccessToken();
            } else {
                log.error("❌ Reactive refresh failed for page: {}", pageId);
                return null;
            }
            
        } catch (Exception e) {
            logSafeFailure("Reactive token refresh", pageId, e);
            return null;
        } finally {
            markRefreshComplete(pageId);
        }
    }
    
    /**
     * Core refresh logic - refreshes a single connection's token with retry mechanism
     */
    @Transactional("facebookTransactionManager")
    public boolean refreshToken(FacebookConnection connection) {
        String pageId = connection.getPageId();
        
        // Check if token might be revoked (too many consecutive failures)
        if (isTokenPotentiallyRevoked(pageId)) {
            log.error("❌ Token for page {} potentially revoked due to excessive refresh failures", pageId);
            markTokenAsRevoked(connection);
            return false;
        }
        
        // Retry logic with exponential backoff
        int attempt = 0;
        long delay = RETRY_DELAY_MS;
        
        while (attempt < MAX_RETRY_ATTEMPTS) {
            attempt++;
            try {
                log.debug("🔄 Refreshing token for page: {} (attempt {}/{})", pageId, attempt, MAX_RETRY_ATTEMPTS);
                
                // First, try to validate current token
                if (validateCurrentToken(connection.getPageAccessToken())) {
                    // Token is still valid, just update timestamps
                    connection.setTokenUpdatedAt(DateUtils.nowUtcLocalDateTime());
                    connection.setTokenExpiresAt(DateUtils.nowUtcLocalDateTime().plusDays(60));
                    connectionRepository.save(connection);
                    
                    // Reset failure count on success
                    resetRefreshFailureCount(pageId);
                    
                    log.debug("✅ Token validation successful for page: {}", pageId);
                    return true;
                }
                
                // Token is invalid, try to get fresh token from stored user token
                String freshPageToken = getFreshPageToken(connection);
                if (freshPageToken != null) {
                    // Update connection with fresh token
                    connection.setPageAccessToken(freshPageToken);
                    connection.setTokenUpdatedAt(DateUtils.nowUtcLocalDateTime());
                    connection.setTokenExpiresAt(DateUtils.nowUtcLocalDateTime().plusDays(60));
                    connectionRepository.save(connection);
                    
                    // Reset failure count on success
                    resetRefreshFailureCount(pageId);
                    
                    log.info("✅ Successfully refreshed token for page: {}", pageId);
                    return true;
                }
                
                // Cannot refresh automatically, mark as needing user intervention
                connection.setTokenUpdatedAt(DateUtils.nowUtcLocalDateTime());
                connection.setTokenExpiresAt(DateUtils.nowUtcLocalDateTime()); // Expired
                connectionRepository.save(connection);
                facebookMetricsService.recordTokenExpired();
                
                // Increment failure count
                incrementRefreshFailureCount(pageId);
                
                log.warn("⚠️ Token requires user intervention for page: {}", pageId);
                return false;
                
            } catch (Exception e) {
                logSafeFailure("Refreshing token (attempt " + attempt + ")", pageId, e);
                
                // Increment failure count
                incrementRefreshFailureCount(pageId);
                
                // If not last attempt, wait before retry
                if (attempt < MAX_RETRY_ATTEMPTS) {
                    try {
                        Thread.sleep(delay);
                        delay *= 2; // Exponential backoff
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        
        // All retry attempts failed
        log.error("❌ All retry attempts failed for page {}", pageId);
        markTokenAsRevoked(connection);
        return false;
    }
    
    /**
     * Get fresh page token using stored user credentials
     * This would require storing user's long-lived access token
     */
    private String getFreshPageToken(FacebookConnection connection) {
        try {
            // For now, we'll implement a basic approach using Facebook API
            // In production, this would need:
            // 1. Store user's long-lived access token
            // 2. Use that token to get fresh page tokens
            // 3. Handle user re-authentication if needed
            
            log.debug("🔄 Attempting to get fresh page token for: {}", connection.getPageId());
            
            // Check if we have stored user access token (would need to be added to connection)
            String userAccessToken = getStoredUserAccessToken(connection);
            if (userAccessToken == null) {
                log.warn("⚠️ No stored user access token found for page: {}", connection.getPageId());
                return null;
            }
            
            // Get fresh page token using user's access token
            return getFreshPageTokenFromUserToken(connection.getPageId(), userAccessToken);
            
        } catch (Exception e) {
            logSafeFailure("Getting fresh page token", connection.getPageId(), e);
            return null;
        }
    }
    
    /**
     * Get stored user access token for the connection
     */
    private String getStoredUserAccessToken(FacebookConnection connection) {
        String userToken = connection.getUserAccessToken();
        if (userToken != null && !userToken.trim().isEmpty()) {
            log.debug("✅ Found stored user access token for page: {}", connection.getPageId());
            return userToken;
        }
        
        log.debug("⚠️ No stored user access token found for page: {}", connection.getPageId());
        return null;
    }
    
    /**
     * Get fresh page token from user's access token
     */
    private String getFreshPageTokenFromUserToken(String pageId, String userAccessToken) {
        try {
            // First convert to long-lived token if needed
            String longLivedToken = getLongLivedUserToken(userAccessToken);
            if (longLivedToken == null) {
                log.warn("⚠️ Failed to get long-lived user token");
                return null;
            }
            
            // Get user's pages with fresh tokens
            Map<String, Object> response = webClient.get()
                .uri(uriBuilder -> uriBuilder
                    .path("/me/accounts")
                    .queryParam("access_token", longLivedToken)
                    .build())
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                .block();
            
            if (response != null && response.get("data") instanceof List) {
                List<Map<String, Object>> pages = (List<Map<String, Object>>) response.get("data");
                
                // Find the specific page
                for (Map<String, Object> page : pages) {
                    String currentPageId = (String) page.get("id");
                    if (pageId.equals(currentPageId)) {
                        String pageToken = (String) page.get("access_token");
                        log.info("✅ Retrieved fresh page token for page: {}", pageId);
                        return pageToken;
                    }
                }
            }
            
            log.warn("⚠️ Page {} not found in user's pages list", pageId);
            return null;
            
        } catch (Exception e) {
            logSafeFailure("Getting fresh page token from user token", pageId, e);
            return null;
        }
    }
    
    /**
     * Convert short-lived user token to long-lived token
     */
    private String getLongLivedUserToken(String shortLivedToken) {
        try {
            log.debug("🔄 Converting user token to long-lived token");
            
            Map<String, Object> response = webClient.get()
                .uri(uriBuilder -> uriBuilder
                    .path("/oauth/access_token")
                    .queryParam("grant_type", "fb_exchange_token")
                    .queryParam("client_id", appId)
                    .queryParam("client_secret", appSecret)
                    .queryParam("fb_exchange_token", shortLivedToken)
                    .build())
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                .block();

            if (response != null && response.get("access_token") instanceof String) {
                String longLivedToken = (String) response.get("access_token");
                log.debug("✅ Successfully converted to long-lived token");
                return longLivedToken;
            }
            
            log.warn("⚠️ No access token in response");
            return null;
            
        } catch (Exception e) {
            logSafeFailure("Converting user token to long-lived", null, e);
            return null;
        }
    }
    
    /**
     * Validate current token by making a test API call
     */
    private boolean validateCurrentToken(String pageAccessToken) {
        try {
            Map<String, Object> response = webClient.get()
                .uri("/me?fields=id&access_token=" + pageAccessToken)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
            
            return response != null && response.containsKey("id");
            
        } catch (WebClientResponseException e) {
            if (facebookErrorHandler.isTokenError(e.getResponseBodyAsString())) {
                log.debug("Token validation failed: expired or invalid");
                return false;
            }
            throw e;
        } catch (Exception e) {
            logSafeFailure("Validating page token", null, e);
            throw e;
        }
    }

    private void logSafeFailure(String operation, String pageId, Exception exception) {
        String failure = exception instanceof WebClientResponseException responseException
                ? "HTTP " + responseException.getStatusCode().value()
                : exception.getClass().getSimpleName();
        if (pageId == null) {
            log.error("{} failed ({})", operation, failure);
        } else {
            log.error("{} failed for page {} ({})", operation, pageId, failure);
        }
    }
    
    /**
     * Find connection by page ID within current tenant context
     */
    private Optional<FacebookConnection> findConnectionByPageId(String pageId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            log.error("❌ No tenant context found");
            return Optional.empty();
        }
        
        return connectionRepository.findByTenantIdAndPageId(tenantId, pageId);
    }
    
    /**
     * Check if refresh is already in progress for given page
     */
    private boolean isRefreshInProgress(String pageId) {
        LocalDateTime lastRefresh = refreshInProgress.get(pageId);
        if (lastRefresh == null) {
            return false;
        }
        
        // Check if cooldown period has passed
        return lastRefresh.isAfter(DateUtils.nowUtcLocalDateTime().minusMinutes(REFRESH_COOLDOWN_MINUTES));
    }
    
    /**
     * Mark refresh as complete (remove from cooldown)
     */
    private void markRefreshComplete(String pageId) {
        refreshInProgress.put(pageId, DateUtils.nowUtcLocalDateTime());
    }
    
    /**
     * Get token health status for monitoring
     */
    @Transactional(transactionManager = "facebookTransactionManager", readOnly = true)
    public TokenHealthStats getTokenHealthStats() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return new TokenHealthStats(0, 0, 0);
        }
        
        List<FacebookConnection> allConnections = connectionRepository
            .findByTenantIdAndIsActiveTrue(tenantId);
        
        LocalDateTime now = DateUtils.nowUtcLocalDateTime();
        LocalDateTime soonExpiry = now.plusDays(7);
        
        int totalTokens = allConnections.size();
        int expiredTokens = (int) allConnections.stream()
            .filter(c -> c.getTokenExpiresAt() != null && c.getTokenExpiresAt().isBefore(now))
            .count();
        int expiringSoonTokens = (int) allConnections.stream()
            .filter(c -> c.getTokenExpiresAt() != null && 
                        c.getTokenExpiresAt().isAfter(now) && 
                        c.getTokenExpiresAt().isBefore(soonExpiry))
            .count();
        
        return new TokenHealthStats(totalTokens, expiredTokens, expiringSoonTokens);
    }
    
    /**
     * Token health statistics
     */
    public record TokenHealthStats(int totalTokens, int expiredTokens, int expiringSoonTokens) {
        public int getHealthyTokens() {
            return totalTokens - expiredTokens - expiringSoonTokens;
        }
        
        public double getHealthPercentage() {
            return totalTokens > 0 ? (double) getHealthyTokens() / totalTokens * 100 : 100;
        }
    }
    
    /**
     * Check if token is potentially revoked due to excessive refresh failures
     */
    private boolean isTokenPotentiallyRevoked(String pageId) {
        AtomicInteger failureCount = refreshFailureCounts.get(pageId);
        return failureCount != null && failureCount.get() >= MAX_REFRESH_FAILURES;
    }
    
    /**
     * Mark token as revoked and log warning for manual intervention
     */
    private void markTokenAsRevoked(FacebookConnection connection) {
        connection.setTokenUpdatedAt(DateUtils.nowUtcLocalDateTime());
        connection.setTokenExpiresAt(DateUtils.nowUtcLocalDateTime()); // Mark as expired
        connectionRepository.save(connection);
        facebookMetricsService.recordTokenExpired();
        facebookMetricsService.recordTokenRevocationSuspected();
        
        log.warn("🚨 TOKEN REVOCATION WARNING: Page {} token marked as revoked. Manual re-authentication required.", 
                connection.getPageId());
        
        // Additional alert could be sent here (email, Slack, etc.)
        // For now, just log the warning
    }
    
    /**
     * Increment refresh failure count for a page
     */
    private void incrementRefreshFailureCount(String pageId) {
        refreshFailureCounts.computeIfAbsent(pageId, k -> new AtomicInteger(0)).incrementAndGet();
        int currentCount = refreshFailureCounts.get(pageId).get();
        
        if (currentCount >= MAX_REFRESH_FAILURES) {
            log.error("🚨 CRITICAL: Page {} has reached {} consecutive refresh failures - token likely revoked", 
                    pageId, currentCount);
        } else if (currentCount >= MAX_REFRESH_FAILURES - 2) {
            log.warn("⚠️ WARNING: Page {} has {} consecutive refresh failures - approaching revocation threshold", 
                    pageId, currentCount);
        }
    }
    
    /**
     * Reset refresh failure count for a page (called on successful refresh)
     */
    private void resetRefreshFailureCount(String pageId) {
        AtomicInteger failureCount = refreshFailureCounts.get(pageId);
        if (failureCount != null && failureCount.get() > 0) {
            log.debug("🔄 Resetting refresh failure count for page {} (was: {})", pageId, failureCount.get());
            failureCount.set(0);
        }
    }
    
    /**
     * Get refresh failure statistics for monitoring
     */
    public Map<String, Integer> getRefreshFailureStats() {
        Map<String, Integer> stats = new java.util.HashMap<>();
        refreshFailureCounts.forEach((pageId, count) -> {
            if (count.get() > 0) {
                stats.put(pageId, count.get());
            }
        });
        return stats;
    }
}
