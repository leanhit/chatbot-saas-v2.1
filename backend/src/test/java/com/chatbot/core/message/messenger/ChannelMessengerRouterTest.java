package com.chatbot.core.message.messenger;

import com.chatbot.core.message.store.model.Channel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.UUID;
import java.util.stream.Stream;

import static org.mockito.Mockito.*;

class ChannelMessengerRouterTest {

    @Test
    void routesConnectionToAdapterThatSupportsIt() {
        UUID connectionId = UUID.randomUUID();
        ChannelAdapter facebookAdapter = mock(ChannelAdapter.class);
        ChannelAdapter webAdapter = mock(ChannelAdapter.class);
        when(facebookAdapter.getChannel()).thenReturn(Channel.FACEBOOK);
        when(webAdapter.getChannel()).thenReturn(Channel.WEB);
        when(webAdapter.supportsConnection(connectionId)).thenReturn(true);

        ChannelMessengerRouter router = routerWith(facebookAdapter, webAdapter);
        router.sendMessage(connectionId, "visitor-1", "hello");

        verify(webAdapter).sendMessage(connectionId, "visitor-1", "hello");
        verify(facebookAdapter, never()).sendMessage(connectionId, "visitor-1", "hello");
    }

    @Test
    void routesUnsupportedConnectionToFacebookAdapter() {
        UUID connectionId = UUID.randomUUID();
        ChannelAdapter facebookAdapter = mock(ChannelAdapter.class);
        ChannelAdapter webAdapter = mock(ChannelAdapter.class);
        when(facebookAdapter.getChannel()).thenReturn(Channel.FACEBOOK);
        when(webAdapter.getChannel()).thenReturn(Channel.WEB);

        ChannelMessengerRouter router = routerWith(facebookAdapter, webAdapter);
        router.sendMessage(connectionId, "user-1", "hello");

        verify(facebookAdapter).sendMessage(connectionId, "user-1", "hello");
        verify(webAdapter, never()).sendMessage(connectionId, "user-1", "hello");
    }

    @SafeVarargs
    private static ChannelMessengerRouter routerWith(ChannelMessengerService... adapters) {
        ObjectProvider<ChannelMessengerService> adaptersProvider = mock(ObjectProvider.class);
        when(adaptersProvider.stream()).thenAnswer(invocation -> Stream.of(adapters));
        return new ChannelMessengerRouter(adaptersProvider);
    }
}
