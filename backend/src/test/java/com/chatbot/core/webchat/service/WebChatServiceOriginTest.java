package com.chatbot.core.webchat.service;

import com.chatbot.core.webchat.model.WebWidgetConnection;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebChatServiceOriginTest {

    // isOriginAllowed không dùng dependency nào — truyền null cho các constructor arg
    private final WebChatService service = new WebChatService(
            null, null, null, null, null, null, null, null);

    private WebWidgetConnection connectionWithDomains(String domains) {
        WebWidgetConnection c = new WebWidgetConnection();
        c.setAllowedDomains(domains);
        return c;
    }

    @Test
    void emptyAllowedDomainsPermitsAllOrigins() {
        assertTrue(service.isOriginAllowed(connectionWithDomains(null), "https://evil.com", null));
        assertTrue(service.isOriginAllowed(connectionWithDomains("  "), "https://evil.com", null));
        assertTrue(service.isOriginAllowed(connectionWithDomains(""), "https://evil.com", null));
    }

    @Test
    void exactDomainMatchAllowed() {
        WebWidgetConnection c = connectionWithDomains("example.com, shop.vn");
        assertTrue(service.isOriginAllowed(c, "https://example.com", null));
        assertTrue(service.isOriginAllowed(c, "https://shop.vn", null));
    }

    @Test
    void subdomainAllowed() {
        WebWidgetConnection c = connectionWithDomains("example.com");
        assertTrue(service.isOriginAllowed(c, "https://app.example.com", null));
    }

    @Test
    void differentDomainRejected() {
        WebWidgetConnection c = connectionWithDomains("example.com");
        assertFalse(service.isOriginAllowed(c, "https://evil.com", null));
        assertFalse(service.isOriginAllowed(c, "https://notexample.com", null));
        assertFalse(service.isOriginAllowed(c, "https://example.com.evil.com", null));
    }

    @Test
    void fallsBackToRefererWhenOriginMissing() {
        WebWidgetConnection c = connectionWithDomains("example.com");
        assertTrue(service.isOriginAllowed(c, null, "https://example.com/page"));
        assertFalse(service.isOriginAllowed(c, null, "https://evil.com/page"));
    }

    @Test
    void missingOriginAndRefererAllowed() {
        WebWidgetConnection c = connectionWithDomains("example.com");
        assertTrue(service.isOriginAllowed(c, null, null));
    }

    @Test
    void malformedOriginIsRejectedWhenDomainAllowlistIsConfigured() {
        WebWidgetConnection c = connectionWithDomains("example.com");
        assertFalse(service.isOriginAllowed(c, "not a valid origin", null));
        assertFalse(service.isOriginAllowed(c, "null", "https://example.com/page"));
    }

    @Test
    void caseInsensitiveMatch() {
        WebWidgetConnection c = connectionWithDomains("Example.COM");
        assertTrue(service.isOriginAllowed(c, "https://EXAMPLE.com", null));
    }
}
