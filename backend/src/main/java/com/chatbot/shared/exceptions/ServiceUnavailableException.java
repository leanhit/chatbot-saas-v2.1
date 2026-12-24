package com.chatbot.shared.exceptions;

/**
 * Exception thrown when a required service dependency is unavailable.
 */
public class ServiceUnavailableException extends BaseException {

    public ServiceUnavailableException(String message) {
        super(ErrorCode.SERVICE_UNAVAILABLE, message);
    }

    public ServiceUnavailableException(String message, Throwable cause) {
        super(ErrorCode.SERVICE_UNAVAILABLE, message, cause);
    }
}
