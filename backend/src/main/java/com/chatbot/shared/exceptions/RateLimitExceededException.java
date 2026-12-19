package com.chatbot.shared.exceptions;

/**
 * Exception thrown when a client exceeds the allowed request rate.
 * Maps to HTTP 429 via {@link ErrorCode#RATE_LIMIT_EXCEEDED}.
 */
public class RateLimitExceededException extends BaseException {

    public RateLimitExceededException(String message) {
        super(ErrorCode.RATE_LIMIT_EXCEEDED, message);
    }

    public RateLimitExceededException(String message, Throwable cause) {
        super(ErrorCode.RATE_LIMIT_EXCEEDED, message, cause);
    }
}
