package com.chatbot.config;

import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

public final class RedisCacheTypeValidator {

    private RedisCacheTypeValidator() {
    }

    public static BasicPolymorphicTypeValidator create() {
        return BasicPolymorphicTypeValidator.builder()
                .allowIfBaseType("com.chatbot.")
                .allowIfSubType("com.chatbot.")
                .allowIfSubType("java.util.")
                .allowIfSubType("java.time.")
                .allowIfSubType("java.math.")
                .allowIfSubType("java.lang.String")
                .allowIfSubType("java.lang.Boolean")
                .allowIfSubType("java.lang.Integer")
                .allowIfSubType("java.lang.Long")
                .allowIfSubType("java.lang.Double")
                .allowIfSubType("java.lang.Float")
                .allowIfSubType("java.lang.Short")
                .allowIfSubType("java.lang.Byte")
                .allowIfSubType("java.lang.Character")
                .build();
    }
}
