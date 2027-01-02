package com.chatbot.core.message.messenger;

import com.chatbot.core.message.store.model.Channel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Router cho ChannelMessengerService: dispatch tới adapter đúng kênh
 * dựa trên connectionId (tra cứu repository của từng spoke).
 * Facebook là fallback mặc định để giữ backward compatibility.
 */
@Service
@Primary
@Slf4j
public class ChannelMessengerRouter implements ChannelMessengerService {

    private final ObjectProvider<ChannelMessengerService> adaptersProvider;

    public ChannelMessengerRouter(ObjectProvider<ChannelMessengerService> adaptersProvider) {
        this.adaptersProvider = adaptersProvider;
    }

    private List<ChannelMessengerService> adapters() {
        return adaptersProvider.stream()
                .filter(a -> !(a instanceof ChannelMessengerRouter))
                .toList();
    }

    @Override
    public boolean sendMessage(UUID connectionId, String recipientExternalId, String content) {
        return adapterFor(connectionId).sendMessage(connectionId, recipientExternalId, content);
    }

    @Override
    public long countActiveConnections(Long tenantId) {
        return adapters().stream().mapToLong(a -> a.countActiveConnections(tenantId)).sum();
    }

    @Override
    public String getOwnerIdForConnection(UUID connectionId) {
        return adapterFor(connectionId).getOwnerIdForConnection(connectionId);
    }

    @Override
    public ChannelUserInfo getUserInfo(UUID connectionId, String externalUserId) {
        return adapterFor(connectionId).getUserInfo(connectionId, externalUserId);
    }

    @Override
    public ChannelConnectionInfo getConnectionInfo(UUID connectionId) {
        if (connectionId == null) {
            return ChannelConnectionInfo.unknown();
        }
        return adapterFor(connectionId).getConnectionInfo(connectionId);
    }

    @Override
    public java.util.Set<UUID> findConnectionIdsByStatus(Long tenantId, String status) {
        java.util.Set<UUID> result = new java.util.HashSet<>();
        for (ChannelMessengerService adapter : adapters()) {
            result.addAll(adapter.findConnectionIdsByStatus(tenantId, status));
        }
        return result;
    }

    private ChannelMessengerService adapterFor(UUID connectionId) {
        List<ChannelMessengerService> all = adapters();
        if (connectionId != null) {
            var matchingAdapter = all.stream()
                    .filter(a -> a instanceof ChannelAdapter channelAdapter
                            && channelAdapter.supportsConnection(connectionId))
                    .findFirst();
            if (matchingAdapter.isPresent()) {
                return matchingAdapter.get();
            }
        }
        return all.stream()
                .filter(a -> channelOf(a) == Channel.FACEBOOK)
                .findFirst()
                .orElseGet(() -> {
                    log.warn("⚠️ [ChannelRouter] No Facebook adapter for connection {}, falling back to first adapter",
                            connectionId);
                    return all.get(0);
                });
    }

    private Channel channelOf(ChannelMessengerService adapter) {
        if (adapter instanceof ChannelAdapter channelAdapter) {
            return channelAdapter.getChannel();
        }
        // Legacy fallback cho adapter chưa implement ChannelAdapter
        return Channel.FACEBOOK;
    }
}
