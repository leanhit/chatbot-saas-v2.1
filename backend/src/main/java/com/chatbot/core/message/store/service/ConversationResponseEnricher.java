package com.chatbot.core.message.store.service;

import com.chatbot.core.message.store.dto.ConversationResponse;
import com.chatbot.core.message.store.mapper.ConversationMapper;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.repository.ConversationUnreadCount;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.message.messenger.ChannelConnectionInfo;
import com.chatbot.core.message.messenger.ChannelMessengerService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ConversationResponseEnricher {

    private final ConversationMapper conversationMapper;
    private final MessageRepository messageRepository;
    private final ChannelMessengerService channelMessengerService;

    public Page<ConversationResponse> toResponsePage(Page<Conversation> conversations) {
        Map<ConversationKey, Enrichment> enrichments = enrich(conversations.getContent());
        return conversations.map(conversation -> {
            Enrichment enrichment = enrichments.get(keyFor(conversation));
            return conversationMapper.toDto(conversation, enrichment.lastMessageContent(),
                    enrichment.hasUnreadMessages(), enrichment.connectionStatus(),
                    enrichment.connectionName());
        });
    }

    public ConversationResponse toResponse(Conversation conversation) {
        Map<ConversationKey, Enrichment> enrichments = enrich(List.of(conversation));
        Enrichment enrichment = enrichments.get(keyFor(conversation));
        return conversationMapper.toDto(conversation, enrichment.lastMessageContent(),
                enrichment.hasUnreadMessages(), enrichment.connectionStatus(),
                enrichment.connectionName());
    }

    private Map<ConversationKey, Enrichment> enrich(List<Conversation> conversations) {
        Map<Long, List<Conversation>> byTenant = new LinkedHashMap<>();
        for (Conversation conversation : conversations) {
            byTenant.computeIfAbsent(tenantIdFor(conversation), ignored -> new ArrayList<>())
                    .add(conversation);
        }

        Map<ConversationKey, Enrichment> result = new HashMap<>();
        Map<UUID, ChannelConnectionInfo> connectionInfoCache = new HashMap<>();
        byTenant.forEach((tenantId, tenantConversations) -> {
            List<Long> conversationIds = tenantConversations.stream()
                    .map(Conversation::getId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            List<Long> lastMessageIds = tenantConversations.stream()
                    .map(Conversation::getLastMessageId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();

            Map<Long, Message> messagesById = lastMessageIds.isEmpty()
                    ? Map.of()
                    : messageRepository.findAllByIdInAndTenantId(lastMessageIds, tenantId).stream()
                            .collect(java.util.stream.Collectors.toMap(Message::getId, message -> message));

            Map<Long, Long> unreadCounts = conversationIds.isEmpty()
                    ? Map.of()
                    : messageRepository.findUnreadCountsByConversationIdsAndTenantId(conversationIds, tenantId)
                            .stream()
                            .collect(java.util.stream.Collectors.toMap(
                                    ConversationUnreadCount::conversationId,
                                    ConversationUnreadCount::unreadCount));

            for (Conversation conversation : tenantConversations) {
                if (conversation.getId() == null) {
                    throw new IllegalStateException("Cannot enrich a conversation without an ID");
                }
                Long lastMessageId = conversation.getLastMessageId();
                Message lastMessage = lastMessageId == null ? null : messagesById.get(lastMessageId);
                String content = lastMessage != null
                        && Objects.equals(lastMessage.getConversationId(), conversation.getId())
                        ? lastMessage.getContent()
                        : null;
                long unreadCount = unreadCounts.getOrDefault(conversation.getId(), 0L);
                ChannelConnectionInfo connectionInfo = connectionInfoFor(
                        conversation.getConnectionId(), connectionInfoCache);
                result.put(
                        new ConversationKey(tenantId, conversation.getId()),
                        new Enrichment(content, unreadCount > 0,
                                connectionInfo.status(), connectionInfo.displayName()));
            }
        });
        return result;
    }

    private Long tenantIdFor(Conversation conversation) {
        Long currentTenantId = TenantContext.getTenantId();
        Long conversationTenantId = conversation.getTenantId();
        if (currentTenantId != null && conversationTenantId != null
                && !currentTenantId.equals(conversationTenantId)) {
            throw new SecurityException("Conversation belongs to another tenant");
        }
        Long tenantId = currentTenantId != null ? currentTenantId : conversationTenantId;
        if (tenantId == null) {
            throw new IllegalStateException("Cannot enrich conversation without tenant scope");
        }
        return tenantId;
    }

    private ChannelConnectionInfo connectionInfoFor(
            UUID connectionId, Map<UUID, ChannelConnectionInfo> cache) {
        if (connectionId == null) {
            return ChannelConnectionInfo.unknown();
        }
        return cache.computeIfAbsent(connectionId, id -> {
            try {
                ChannelConnectionInfo info = channelMessengerService.getConnectionInfo(id);
                return info != null ? info : ChannelConnectionInfo.unknown();
            } catch (Exception e) {
                return ChannelConnectionInfo.unknown();
            }
        });
    }

    private ConversationKey keyFor(Conversation conversation) {
        return new ConversationKey(tenantIdFor(conversation), conversation.getId());
    }

    private record ConversationKey(Long tenantId, Long conversationId) {}

    private record Enrichment(String lastMessageContent, Boolean hasUnreadMessages,
                              String connectionStatus, String connectionName) {}
}
