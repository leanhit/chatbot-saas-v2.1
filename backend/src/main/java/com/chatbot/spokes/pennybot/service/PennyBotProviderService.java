package com.chatbot.spokes.pennybot.service;

import lombok.RequiredArgsConstructor;
import com.chatbot.spokes.facebook.webhook.service.ChatbotProviderService;
import com.chatbot.spokes.pennybot.config.DefaultMessageConfig;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.spokes.facebook.dto.FacebookConnectionPayload;
import com.chatbot.spokes.facebook.service.FacebookConnectionQueryService;
import com.chatbot.core.penny.kb.KnowledgeBaseSearchService;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.message.store.service.LLMClient;
import com.chatbot.core.penny.service.AiUsageLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import com.chatbot.shared.utils.DateUtils;

/**
 * PennyBot Provider Service Implementation for Facebook integration
 * Implements ChatbotProviderService
 * interface to handle message processing
 * 
 * DECOUPLED: Now uses FacebookConnectionQueryService (DTO-based) instead of direct repository access
 */
@Service("pennyBotProviderService")
@Primary
@RequiredArgsConstructor
@Slf4j
public class PennyBotProviderService implements ChatbotProviderService {

    @Value("${app.integrations.pennybot.api-url:http://localhost:3000}")
    private String pennyBotUrl;

    @Value("${app.integrations.pennybot.api-key:pennybot-key}")
    private String pennyBotApiKey;
    

    private final DefaultMessageConfig messageConfig;
    
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    
    // DECOUPLED: Using DTO-based query service instead of direct repository access
    private final FacebookConnectionQueryService facebookConnectionQueryService;

    // LLM Client for Smart AI Fallback
    private final LLMClient llmClient;

    // RAG Knowledge Base Search Service
    private final KnowledgeBaseSearchService knowledgeBaseSearchService;

    // Tool Calling / Function Calling Order Lookup Service
    private final OrderLookupService orderLookupService;

    // AI usage logging (Epic 3.1)
    private final AiUsageLogService aiUsageLogService;

    @Override
    public Map<String, Object> sendMessage(String botId, String senderId, String messageText) {
        log.info("Sending message to PennyBot - Bot: {}, Sender: {}, Message: {}", botId, senderId,
            messageText != null && messageText.length() > 50 ? messageText.substring(0, 50) + "..." : messageText);
        
        try {
            // Generate bot response with conversation history context + RAG + Tool Calling
            String responseMessage = generateDefaultResponse(senderId, messageText, botId);
            
            // NOTE: Do NOT save to database or send to Facebook here
            // FacebookEventConsumer handles database saving and Facebook sending
            // to avoid duplicate messages
            
            Map<String, Object> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "Message received by PennyBot");
            response.put("botId", botId);
            response.put("senderId", senderId);
            response.put("response", responseMessage);
            response.put("responseType", isDefaultResponse(messageText) ? "default" : "processed");
            response.put("timestamp", System.currentTimeMillis());
            
            return response;
        } catch (Exception e) {
            log.error("Error sending message to PennyBot", e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("status", "error");
            errorResponse.put("message", "Failed to process message");
            errorResponse.put("error", e.getMessage());
            return errorResponse;
        }
    }
    
    /**
     * Check if message requires default response
     */
    private boolean isDefaultResponse(String messageText) {
        String lowerMessage = messageText.toLowerCase().trim();
        
        // Check for common default message patterns
        return lowerMessage.equals("xin chào") || lowerMessage.equals("chào") ||
               lowerMessage.equals("hello") || lowerMessage.equals("hi") ||
               lowerMessage.equals("cảm ơn") || lowerMessage.equals("thanks") ||
               lowerMessage.equals("tạm biệt") || lowerMessage.equals("bye") ||
               lowerMessage.contains("bạn là ai") || lowerMessage.contains("who are you") ||
               lowerMessage.contains("bạn làm gì") || lowerMessage.contains("what do you do") ||
               lowerMessage.contains("giúp đỡ") || lowerMessage.contains("help") ||
               lowerMessage.contains("hỗ trợ") || lowerMessage.contains("support") ||
               lowerMessage.contains("lỗi") || lowerMessage.contains("error") ||
               lowerMessage.contains("vấn đề") || lowerMessage.contains("problem") ||
               !containsBusinessKeywords(lowerMessage) && !containsSupportKeywords(lowerMessage);
    }
    
    /**
     * Generate appropriate default response
     */
    private String generateDefaultResponse(String messageText) {
        return generateDefaultResponse(null, messageText, null);
    }

    private String generateDefaultResponse(String senderId, String messageText) {
        return generateDefaultResponse(senderId, messageText, null);
    }

    /**
     * Generate appropriate default response (with optional LLM fallback, History context, RAG & Tool Calling)
     */
    private String generateDefaultResponse(String senderId, String messageText, String botIdStr) {
        String lowerMessage = messageText.toLowerCase().trim();
        String language = detectLanguage(messageText);
        
        // Greeting responses
        if (lowerMessage.equals("xin chào") || lowerMessage.equals("chào") || 
            lowerMessage.equals("hello") || lowerMessage.equals("hi")) {
            return messageConfig.getMessage("greeting", language);
        }
        
        // Gratitude responses
        if (lowerMessage.equals("cảm ơn") || lowerMessage.equals("thanks")) {
            return messageConfig.getMessage("gratitude", language);
        }
        
        // Goodbye responses
        if (lowerMessage.equals("tạm biệt") || lowerMessage.equals("bye")) {
            return messageConfig.getMessage("goodbye", language);
        }
        
        // Identity questions
        if (lowerMessage.contains("bạn là ai") || lowerMessage.contains("who are you")) {
            return messageConfig.getMessage("identity", language);
        }
        
        // Capability questions
        if (lowerMessage.contains("bạn làm gì") || lowerMessage.contains("what do you do")) {
            return messageConfig.getMessage("capabilities", language);
        }
        
        // Help requests
        if (lowerMessage.contains("giúp đỡ") || lowerMessage.contains("help") ||
            lowerMessage.contains("hỗ trợ") || lowerMessage.contains("support")) {
            return "Tôi có thể giúp bạn với các vấn đề sau:\n• 📞 Hỗ trợ kỹ thuật\n• 📦 Theo dõi đơn hàng\n• 🛍️ Tư vấn sản phẩm\n• 💬 Hỗ trợ khách hàng\n• 📊 Báo cáo và thống kê\n\nBạn cần hỗ trợ vấn đề gì ạ?";
        }
        
        // Error reports
        if (lowerMessage.contains("lỗi") || lowerMessage.contains("error") ||
            lowerMessage.contains("vấn đề") || lowerMessage.contains("problem")) {
            return "Tôi rất tiếc khi bạn gặp sự cố. Vui lòng cung cấp thông tin chi tiết:\n• 🐛 Loại lỗi: [mô tả lỗi]\n• 📱 Thiết bị: [browser/device]\n• ⏰ Thời gian xảy ra: [thời gian]\n\nTôi sẽ chuyển đến đội ngũ kỹ thuật để xử lý sớm nhất!";
        }
        
        // Smart LLM Fallback with RAG, Tool Calling & Conversation History Context
        if (llmClient != null && llmClient.isEnabled()) {
            try {
                Long tenantId = TenantContext.getTenantId();
                
                // 1. Tool Calling: Order Lookup
                String toolContext = null;
                if (orderLookupService != null) {
                    toolContext = orderLookupService.searchOrderContextIfRequested(messageText, tenantId);
                }

                // 2. RAG Knowledge Search
                String ragContext = null;
                if (knowledgeBaseSearchService != null && botIdStr != null && !botIdStr.isBlank()) {
                    try {
                        UUID botUuid = UUID.fromString(botIdStr);
                        ragContext = knowledgeBaseSearchService.searchAndFormatContext(botUuid, tenantId, messageText);
                    } catch (Exception ex) {
                        log.debug("Could not parse botId UUID for RAG search: {}", botIdStr);
                    }
                }

                // 3. Construct System Prompt with injected RAG & Tool context
                StringBuilder systemPrompt = new StringBuilder();
                systemPrompt.append("Bạn là Penny, trợ lý tư vấn bán hàng chuyên nghiệp. Trả lời người dùng một cách thân thiện, ngắn gọn (tối đa 3-4 câu), lịch sự bằng tiếng Việt.\n");

                if (ragContext != null && !ragContext.isBlank()) {
                    systemPrompt.append("\n--- TÀI LIỆU TRI THỨC CỬA HÀNG (RAG DỮ LIỆU THỰC TẾ) ---\n")
                                .append(ragContext)
                                .append("\n------------------------------------------------------\n");
                }

                if (toolContext != null && !toolContext.isBlank()) {
                    systemPrompt.append("\n--- KẾT QUẢ TRA CỨU ĐƠN HÀNG (FUNCTION CALLING) ---\n")
                                .append(toolContext)
                                .append("\n-----------------------------------------------------\n");
                }

                systemPrompt.append("\nYÊU CẦU: Ưu tiên sử dụng Tài liệu tri thức và Kết quả tra cứu đơn hàng ở trên để trả lời chính xác, tuyệt đối không bịa đặt thông tin.");

                java.util.List<Map<String, String>> history = getRecentConversationHistory(senderId);
                
                String aiResponse = llmClient.sendPromptWithHistory(systemPrompt.toString(), history, messageText);
                if (aiResponse != null && !aiResponse.trim().isEmpty()) {
                    log.info("🤖 [LLM RAG & Tool Calling] Generated response for sender {}. RAG: {}, Tools: {}, History: {}",
                        senderId, ragContext != null, toolContext != null, history.size());
                    aiUsageLogService.record(tenantId, botIdStr, "PENNY_LLM_FALLBACK", null,
                        null, null, null, "SUCCESS", null);
                    return aiResponse.trim();
                }
            } catch (Exception e) {
                log.error("❌ [LLM RAG & Tool Calling] Error generating response from LLM API: {}", e.getMessage());
            }
        }
        
        // Default fallback if LLM is disabled, unavailable, or failed
        return messageConfig.getMessage("fallback", language);
    }
    
    /**
     * Retrieve up to 5 recent messages from conversation history to supply as LLM context window
     */
    private java.util.List<Map<String, String>> getRecentConversationHistory(String senderId) {
        java.util.List<Map<String, String>> history = new java.util.ArrayList<>();
        if (senderId == null || senderId.isBlank()) return history;

        try {
            Long tenantId = TenantContext.getTenantId();
            java.util.List<Conversation> conversations = conversationRepository.findByExternalUserId(senderId);
            if (conversations.isEmpty()) return history;

            Conversation conversation = conversations.get(0);
            org.springframework.data.domain.Pageable pageable = 
                org.springframework.data.domain.PageRequest.of(0, 5, org.springframework.data.domain.Sort.by("createdAt").descending());

            org.springframework.data.domain.Page<com.chatbot.core.message.store.model.Message> page;
            if (tenantId != null) {
                page = messageRepository.findByConversationIdAndTenantIdOrderByCreatedAtDesc(conversation.getId(), tenantId, pageable);
            } else {
                page = messageRepository.findByConversationIdAndTenantIdOrderByCreatedAtDesc(conversation.getId(), conversation.getTenantId(), pageable);
            }

            java.util.List<com.chatbot.core.message.store.model.Message> messages = new java.util.ArrayList<>(page.getContent());
            java.util.Collections.reverse(messages); // Sort chronologically ascending

            for (com.chatbot.core.message.store.model.Message msg : messages) {
                if (msg.getContent() != null && !msg.getContent().trim().isEmpty()) {
                    Map<String, String> item = new HashMap<>();
                    String role = "user".equalsIgnoreCase(msg.getSender()) ? "user" : "assistant";
                    item.put("role", role);
                    item.put("content", msg.getContent());
                    history.add(item);
                }
            }
        } catch (Exception e) {
            log.warn("⚠️ Error fetching conversation history for LLM prompt context: {}", e.getMessage());
        }

        return history;
    }
    
    /**
     * Detect language from message
     */
    private String detectLanguage(String messageText) {
        String lowerMessage = messageText.toLowerCase();
        
        // Simple language detection based on common words
        if (lowerMessage.contains("xin chào") || lowerMessage.contains("chào") ||
            lowerMessage.contains("cảm ơn") || lowerMessage.contains("tạm biệt") ||
            lowerMessage.contains("bạn là") || lowerMessage.contains("bạn làm")) {
            return "vi";
        }
        
        return "en"; // Default to English
    }
    
    /**
     * Check if message contains business keywords
     */
    private boolean containsBusinessKeywords(String message) {
        return message.contains("đơn hàng") || message.contains("sản phẩm") ||
               message.contains("giá") || message.contains("thanh toán") ||
               message.contains("giao hàng") || message.contains("order") ||
               message.contains("product") || message.contains("price") ||
               message.contains("payment") || message.contains("shipping");
    }
    
    /**
     * Check if message contains support keywords
     */
    private boolean containsSupportKeywords(String message) {
        return message.contains("hỗ trợ") || message.contains("giúp đỡ") ||
               message.contains("lỗi") || message.contains("vấn đề") ||
               message.contains("support") || message.contains("help") ||
               message.contains("error") || message.contains("problem");
    }

    @Override
    public Map<String, Object> sendEvent(String botId, String senderId, String eventName, Map<String, Object> payload) {
        log.info("Sending event to PennyBot - Bot: {}, Sender: {}, Event: {}, Payload: {}", botId, senderId, eventName, payload);
        
        try {
            // Note: Implement actual PennyBot API call to send events
            // This should make HTTP request to PennyBot's event endpoint
            // For now, returning mock response as placeholder
            // Future enhancement: Add actual API integration with PennyBot
            Map<String, Object> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "Event received by PennyBot");
            response.put("botId", botId);
            response.put("senderId", senderId);
            response.put("eventName", eventName);
            response.put("processedAt", System.currentTimeMillis());
            
            return response;
        } catch (Exception e) {
            log.error("Error sending event to PennyBot", e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("status", "error");
            errorResponse.put("message", "Failed to process event");
            errorResponse.put("error", e.getMessage());
            return errorResponse;
        }
    }

    @Override
    public boolean healthCheck(String botId) {
        log.info("Checking PennyBot health for bot: {}", botId);
        
        try {
            // Note: Implement actual PennyBot health check by calling PennyBot API
            // This should verify bot connectivity, status, and responsiveness
            // For now, returning true as placeholder
            // Future enhancement: Add actual API call to PennyBot health endpoint
            return true;
        } catch (Exception e) {
            log.error("Error checking PennyBot health", e);
            return false;
        }
    }

    /**
     * Check if there are active conversations for a bot
     */
    public boolean checkActiveConversations(String botId) {
        try {
            log.debug("Checking active conversations for bot: {}", botId);
            
            // Query conversation repository for active conversations with this botId
            java.util.List<FacebookConnectionPayload> connections = facebookConnectionQueryService.getActiveConnectionsByBotId(botId);
            
            if (connections.isEmpty()) {
                log.debug("No active connections found for bot: {}", botId);
                return false;
            }
            
            // Check if any connection has recent activity
            java.time.LocalDateTime oneHourAgo = com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime().minusHours(1);
            
            for (FacebookConnectionPayload connection : connections) {
                java.util.Optional<Conversation> recentConversation = conversationRepository
                    .findByExternalUserIdAndConnectionId("", connection.id())
                    .stream()
                    .filter(c -> c.getUpdatedAt().isAfter(oneHourAgo))
                    .findFirst();
                
                if (recentConversation.isPresent()) {
                    log.debug("Found active conversation for bot: {}", botId);
                    return true;
                }
            }
            
            log.debug("No active conversations found for bot: {}", botId);
            return false;
            
        } catch (Exception e) {
            log.error("Error checking active conversations for bot {}: {}", botId, e.getMessage());
            return false;
        }
    }

    @Override
    public String getProviderType() {
        return "PENNYBOT";
    }
}
