package com.chatbot.core.kernel.messaging;

public final class KafkaTopics {

    public static final String FACEBOOK_EVENT_TOPIC = "facebook-events";
    public static final String FACEBOOK_EVENT_DLT_TOPIC = FACEBOOK_EVENT_TOPIC + ".DLT";
    public static final String MINIO_EVENT_TOPIC = "minio-events";
    public static final String SPOKES_EVENT_TOPIC = "spokes-events";

    private KafkaTopics() {
    }
}
