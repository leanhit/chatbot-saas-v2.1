package com.chatbot.core.kernel.messaging;

public final class RedisPubSubTopics {

    public static final String WEBSOCKET_TAKEOVER_TOPIC = "websocket:takeover";
    public static final String WEBSOCKET_NOTIFICATION_TOPIC = "websocket:notification";
    public static final String WEBSOCKET_PRESENCE_TOPIC = "websocket:presence";

    private RedisPubSubTopics() {
    }
}
