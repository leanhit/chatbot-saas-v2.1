package com.chatbot.config;

import com.chatbot.shared.address.dto.AddressDetailResponse;
import com.chatbot.shared.address.model.OwnerType;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.InvalidTypeIdException;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;

import static org.junit.jupiter.api.Assertions.*;

class RedisCacheSerializationSecurityTest {

    @Test
    void roundTripsFinalProjectRecordWithRestrictedTyping() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        mapper.activateDefaultTyping(
                RedisCacheTypeValidator.create(),
                ObjectMapper.DefaultTyping.EVERYTHING,
                JsonTypeInfo.As.PROPERTY);
        GenericJackson2JsonRedisSerializer serializer = new GenericJackson2JsonRedisSerializer(mapper);
        AddressDetailResponse address = AddressDetailResponse.builder()
                .id(4L)
                .ownerType(OwnerType.USER)
                .ownerId(9L)
                .street("Example Street")
                .build();

        Object result = serializer.deserialize(serializer.serialize(address));

        assertEquals(address, result);
    }

    @Test
    void rejectsPolymorphicTypeOutsideRedisAllowlist() {
        BasicPolymorphicTypeValidator validator = RedisCacheTypeValidator.create();
        ObjectMapper mapper = new ObjectMapper();
        mapper.activateDefaultTyping(validator, ObjectMapper.DefaultTyping.EVERYTHING, JsonTypeInfo.As.PROPERTY);

        assertThrows(InvalidTypeIdException.class, () -> mapper.readValue(
                "{\"@class\":\"java.lang.ProcessBuilder\",\"command\":[\"id\"]}", Object.class));
    }
}
