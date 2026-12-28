package com.chatbot.core.message.store.service;
import lombok.extern.slf4j.Slf4j;

import com.chatbot.core.message.store.takeover.exception.ConversationNotFoundException;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.message.usage.service.MessageUsageService;
import com.chatbot.core.membership.service.TenantMemberService;
import com.chatbot.core.membership.model.TenantRole;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import com.chatbot.shared.utils.DateUtils;

@Service
@Slf4j
public class MessageService {

    private final MessageRepository messageRepo;
    private final ConversationRepository conversationRepo; // Cần inject ConversationRepository để cập nhật lastMessageId
    private final MessageUsageService messageUsageService;
    private final ObjectMapper objectMapper;
    private final TenantMemberService tenantMemberService;

    public MessageService(MessageRepository messageRepo, ConversationRepository conversationRepo, MessageUsageService messageUsageService, TenantMemberService tenantMemberService, ObjectMapper objectMapper) {
        this.messageRepo = messageRepo;
        this.conversationRepo = conversationRepo;
        this.messageUsageService = messageUsageService;
        this.tenantMemberService = tenantMemberService;
        this.objectMapper = objectMapper;
    }

    /**
     * Lưu tin nhắn và cập nhật Conversation tương ứng.
     */
    @Transactional(transactionManager = "messageTransactionManager", rollbackFor = Exception.class)
    public Message saveMessage(Long conversationId, String sender, String content, String messageType, Map<String, Object> raw) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new com.chatbot.shared.exceptions.BaseException(
                    com.chatbot.shared.exceptions.ErrorCode.TENANT_CONTEXT_MISSING,
                    "Tenant ID not found in context");
        }
        conversationRepo.findByIdAndTenantId(conversationId, tenantId)
                .orElseThrow(() -> new ConversationNotFoundException(
                        "Conversation not found for tenant"));

        // Validate message limit for user messages only
        if ("user".equals(sender)) {
            try {
                messageUsageService.validateAndIncrementMessageCount(tenantId);
                    log.debug("✅ Message limit validation passed for tenant: {}", tenantId);
            } catch (MessageUsageService.MessageLimitExceededException e) {
                    log.warn("❌ Message limit exceeded for tenant {}: {}", tenantId, e.getMessage());
                    throw e; // Re-throw to stop message processing
            } catch (Exception e) {
                    // Handle tenant not found or other errors gracefully
                    log.error("❌ Error validating message limit for tenant {}: {}. Skipping validation and allowing message.", 
                        tenantId, e.getMessage());
                    // Continue with message saving even if validation fails
                    // This prevents message loss when tenant configuration is missing
            }
        }
        
        // Kiểm tra nếu người gửi là agent, cho phép gửi message mà không cần takeover
        // Agent có thể gửi message bất cứ lúc nào để hỗ trợ user
        if ("agent".equals(sender)) {
            Conversation conversation = conversationRepo.findByIdAndTenantId(conversationId, tenantId)
                .orElseThrow(() -> new ConversationNotFoundException("Conversation not found with id: " + conversationId));
            
            // Agent có thể gửi message mà không cần takeover
            // Điều này cho phép agent hỗ trợ user mà không cần takeover conversation
            log.info("🤖 [MessageService] Agent sending message to conversation {} without takeover requirement", conversationId);
        }
        
        String rawJson = null;
        String imageUrl = null;
        
        try {
            if (raw != null) {
                rawJson = objectMapper.writeValueAsString(raw);
            }
            
            // Xử lý riêng cho image messages
            if ("image".equals(messageType) && content != null && content.startsWith("http")) {
                imageUrl = content; // Extract URL from content
                log.info("🖼️ [MessageService] Detected image message with URL: {}", imageUrl);
                
                // Lưu URL vào rawPayload để frontend có thể hiển thị
                Map<String, Object> imageRawPayload = new java.util.HashMap<>();
                imageRawPayload.put("imageUrl", imageUrl);
                imageRawPayload.put("messageType", "image");
                rawJson = objectMapper.writeValueAsString(imageRawPayload);
            }
        } catch (Exception e) {
            log.error("Error converting raw payload to JSON: " + e.getMessage());
            // Có thể throw exception hoặc log lại tùy thuộc vào yêu cầu nghiệp vụ
        }

        // Extract externalMessageId from raw Map if present
        String externalMessageId = null;
        if (raw != null && raw.containsKey("externalMessageId")) {
            externalMessageId = (String) raw.get("externalMessageId");
        }
        
        // 1. Lưu Message
        Message m = Message.builder()
                .conversationId(conversationId)
                .sender(sender)
                .content(content)
                .rawPayload(rawJson)
                .messageType(messageType) // <--- Trường mới BẮT BUỘC
                .externalMessageId(externalMessageId) // Set external message ID for idempotency
                .isRead(false) // <--- Trường mới BẮT BUỘC, mặc định là false (cho Agent/Bot)
                .sentTime(DateUtils.nowUtcLocalDateTime()) // Có thể set sentTime ở đây, hoặc lấy từ payload
                .build();
        Message savedMessage = messageRepo.save(m);

        // Increment message usage count in Redis for non-user messages
        if (!"user".equals(sender) && savedMessage.getTenantId() != null) {
            messageUsageService.incrementMessageCount(savedMessage.getTenantId());
        }

        // 2. Cập nhật lastMessageId và updatedAt cho Conversation
        conversationRepo.findByIdAndTenantId(conversationId, tenantId)
                .ifPresent(c -> {
                    c.setLastMessageId(savedMessage.getId());
                    // Cập nhật updatedAt để đảm bảo Conversation đó lên đầu danh sách
                    // @UpdateTimestamp sẽ tự động cập nhật updatedAt, nhưng chúng ta gọi save() để kích hoạt
                    conversationRepo.save(c);
                });

        return savedMessage;
    }

    /**
     * Lấy tin nhắn theo ConversationId.
     * Thêm logic đánh dấu tin nhắn là đã đọc (Mark as Read)
     * Thêm role-based permission check
     */
    @Transactional(transactionManager = "messageTransactionManager", rollbackFor = Exception.class)
    public Page<Message> getMessages(Long conversationId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new com.chatbot.shared.exceptions.BaseException(com.chatbot.shared.exceptions.ErrorCode.TENANT_CONTEXT_MISSING, "Tenant ID not found in context");
        }

        // Check user's role in the tenant
        TenantRole userRole = tenantMemberService.getCurrentUserRole(tenantId);

        // MEMBER role: Only allow access to conversations assigned to them
        // For now, allow MEMBER to see all conversations (will implement assignment check later)
        // TODO: Implement assignment check for MEMBER role - only show conversations where agentAssignedId == currentUserId
        if (userRole == TenantRole.MEMBER) {
            log.debug("MEMBER role accessing conversation {}", conversationId);
        }

        Page<Message> messages = messageRepo.findByConversationIdAndTenantIdOrderByCreatedAtDesc(conversationId, tenantId, pageable);

        // Đánh dấu các tin nhắn chưa đọc của user là đã đọc khi Agent xem conversation
        messages.stream()
                .filter(m -> "user".equals(m.getSender()) && !m.getIsRead())
                .forEach(m -> {
                    m.setIsRead(true);
                    messageRepo.save(m);
                });

        return messages;
    }

    /**
     * Xóa một message theo ID
     * @param messageId ID của message cần xóa
     * @throws RuntimeException nếu không tìm thấy message
     */
    @Transactional(transactionManager = "messageTransactionManager", rollbackFor = Exception.class)
    public void deleteMessage(Long messageId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new com.chatbot.shared.exceptions.BaseException(
                    com.chatbot.shared.exceptions.ErrorCode.TENANT_CONTEXT_MISSING,
                    "Tenant ID not found in context");
        }
        if (messageRepo.findByIdAndTenantId(messageId, tenantId).isEmpty()) {
            throw new ConversationNotFoundException("Message not found with id: " + messageId);
        }
        messageRepo.deleteByIdAndTenantId(messageId, tenantId);
        if (tenantId != null) {
            messageUsageService.evictMessageCountCache(tenantId);
        }
    }

    /**
     * Xóa nhiều message cùng lúc
     * @param messageIds Danh sách ID của các message cần xóa
     * @return Số lượng message đã xóa
     */
    @Transactional(transactionManager = "messageTransactionManager", rollbackFor = Exception.class)
    public int deleteMessages(Iterable<Long> messageIds) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new com.chatbot.shared.exceptions.BaseException(
                    com.chatbot.shared.exceptions.ErrorCode.TENANT_CONTEXT_MISSING,
                    "Tenant ID not found in context");
        }
        int count = 0;
        for (Long id : messageIds) {
            if (messageRepo.findByIdAndTenantId(id, tenantId).isPresent()) {
                messageRepo.deleteByIdAndTenantId(id, tenantId);
                count++;
            }
        }
        if (count > 0) {
            if (tenantId != null) {
                messageUsageService.evictMessageCountCache(tenantId);
            }
        }
        return count;
    }

    /**
     * Xóa tất cả message của một conversation
     * @param conversationId ID của conversation
     * @return Số lượng message đã xóa
     */
    @Transactional(transactionManager = "messageTransactionManager", rollbackFor = Exception.class)
    public int deleteAllMessagesInConversation(Long conversationId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new com.chatbot.shared.exceptions.BaseException(com.chatbot.shared.exceptions.ErrorCode.TENANT_CONTEXT_MISSING, "Tenant ID not found in context");
        }
        List<Message> messages = messageRepo.findByConversationIdAndTenantId(conversationId, tenantId);
        int count = messages.size();
        messageRepo.deleteAll(messages);
        if (count > 0) {
            messageUsageService.evictMessageCountCache(tenantId);
        }
        return count;
    }

    /**
     * Lấy message theo ID
     * @param messageId ID của message
     * @return Optional<Message>
     */
    @Transactional(transactionManager = "messageTransactionManager", readOnly = true, rollbackFor = Exception.class)
    public Optional<Message> getMessageById(Long messageId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new com.chatbot.shared.exceptions.BaseException(com.chatbot.shared.exceptions.ErrorCode.TENANT_CONTEXT_MISSING, "Tenant ID not found in context");
        }
        return messageRepo.findByIdAndTenantId(messageId, tenantId);
    }

    /**
     * Cập nhật message
     * @param message Message cần cập nhật
     * @return Message đã được cập nhật
     */
    @Transactional(transactionManager = "messageTransactionManager", rollbackFor = Exception.class)
    public Message updateMessage(Message message) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new com.chatbot.shared.exceptions.BaseException(com.chatbot.shared.exceptions.ErrorCode.TENANT_CONTEXT_MISSING, "Tenant ID not found in context");
        }
        
        // Validate message exists và thuộc tenant
        Message existingMessage = messageRepo.findByIdAndTenantId(message.getId(), tenantId)
            .orElseThrow(() -> new ConversationNotFoundException("Message not found with id: " + message.getId()));
        
        // Cập nhật các trường cho phép
        existingMessage.setContent(message.getContent());
        existingMessage.setMessageType(message.getMessageType());
        existingMessage.setExternalMessageId(message.getExternalMessageId());
        // Không update sender, conversationId, createdAt để maintain data integrity
        
        return messageRepo.save(existingMessage);
    }
    
    /**
     * Check if message exists by external message ID (for idempotency)
     */
    public boolean messageExists(String externalMessageId) {
        if (externalMessageId == null || externalMessageId.trim().isEmpty()) {
            return false;
        }
        
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            log.warn("Tenant context not found for messageExists check");
            return false;
        }
        
        return messageRepo.findByExternalMessageIdAndTenantId(externalMessageId, tenantId).isPresent();
    }
}