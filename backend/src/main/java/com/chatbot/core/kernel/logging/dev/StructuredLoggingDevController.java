package com.chatbot.core.kernel.logging.dev;

import com.chatbot.core.kernel.logging.util.ConditionalLogger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
  * Dev-only controller to verify structured logging configuration.
 * Access: GET /api/logging/test
 */
@Profile({"development", "dev", "local", "test"})
@RestController
@RequestMapping("/api/logging")
public class StructuredLoggingDevController {

    private static final Logger log = LoggerFactory.getLogger(StructuredLoggingDevController.class);

    @GetMapping("/test")
    public String testStructuredLogging() {
        // Test standard logging
        log.info("Testing structured logging - INFO level");
        log.warn("Testing structured logging - WARN level");
        
        // Test conditional logging (should not execute string concatenation if debug disabled)
        ConditionalLogger.debug(log, () -> "Debug message with lazy evaluation: " + expensiveOperation());
        ConditionalLogger.debug(log, "Debug message with params: {}", "test value");
        
        // Test structured arguments
        log.info("User action: userId={}, action={}, timestamp={}", 
            "user123", "login", System.currentTimeMillis());
        
        // Test error logging
        try {
            throw new RuntimeException("Test exception for logging");
        } catch (Exception e) {
            log.error("Error occurred during logging test", e);
        }
        
        return "Structured logging test completed. Check logs for JSON output.";
    }

    private String expensiveOperation() {
        // Simulate expensive operation that should only execute if debug is enabled
        return "Expensive computation result";
    }
}
