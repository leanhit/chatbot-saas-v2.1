package com.chatbot.core.contracts;

import com.chatbot.core.app.registry.dto.RegisterAppRequest;
import com.chatbot.core.app.subscription.dto.SubscribeAppRequest;
import com.chatbot.core.config.runtime.dto.ConfigRequest;
import com.chatbot.spokes.facebook.connection.dto.CreateFacebookConnectionRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestRecordDefaultsTest {

    @Test
    void configRequestPreservesExplicitBooleanValuesAndDefaultsMissingValues() {
        ConfigRequest explicit = new ConfigRequest(
                "key", null, null, null, null, null, null, true, true, null);
        ConfigRequest defaults = new ConfigRequest(
                "key", null, null, null, null, null, null, null, null, null);

        assertTrue(explicit.isEncrypted());
        assertTrue(explicit.isReadonly());
        assertFalse(defaults.isEncrypted());
        assertFalse(defaults.isReadonly());
    }

    @Test
    void appRequestsPreserveExplicitBooleanValuesAndDefaultMissingValues() {
        assertTrue(SubscribeAppRequest.builder().autoRenew(true).build().autoRenew());
        assertFalse(SubscribeAppRequest.builder().autoRenew(null).build().autoRenew());
        assertTrue(RegisterAppRequest.builder().isPublic(true).build().isPublic());
        assertFalse(RegisterAppRequest.builder().isPublic(null).build().isPublic());
    }

    @Test
    void facebookConnectionRequestCanExplicitlyDisableConnection() {
        assertFalse(CreateFacebookConnectionRequest.builder().isEnabled(false).build().isEnabled());
        assertTrue(CreateFacebookConnectionRequest.builder().isEnabled(null).build().isEnabled());
    }
}
