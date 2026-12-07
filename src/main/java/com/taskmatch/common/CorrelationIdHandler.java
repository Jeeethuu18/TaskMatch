package com.taskmatch.common;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Handles validation and generation of correlation identifiers for end-to-end request tracing.
 * Enforces strict length, character set, and sanitization constraints to prevent log injection.
 */
public final class CorrelationIdHandler {

    public static final String CORRELATION_ID_HEADER = "X-Correlation-ID";
    public static final String MDC_KEY = "correlationId";
    public static final int MAX_CORRELATION_ID_LENGTH = 64;

    /**
     * Safe character set: strictly alphanumeric characters and hyphens.
     * Rejects control characters, CR, LF, spaces, punctuation, and injection attempts.
     */
    private static final Pattern SAFE_CORRELATION_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9-]{1,64}$");

    private CorrelationIdHandler() {
        // Utility class
    }

    /**
     * Validates whether a candidate correlation ID satisfies length and character set constraints.
     *
     * @param correlationId candidate correlation identifier
     * @return true if valid, false otherwise
     */
    public static boolean isValid(String correlationId) {
        if (correlationId == null || correlationId.isEmpty() || correlationId.length() > MAX_CORRELATION_ID_LENGTH) {
            return false;
        }
        return SAFE_CORRELATION_ID_PATTERN.matcher(correlationId).matches();
    }

    /**
     * Generates a new random UUID v4 string.
     *
     * @return freshly generated UUID string
     */
    public static String generate() {
        return UUID.randomUUID().toString();
    }

    /**
     * Resolves the correlation ID for a request.
     * If the incoming header value is valid, it is accepted;
     * otherwise (null, blank, invalid characters, oversized, injection attempts), a fresh UUID is generated.
     *
     * @param incomingHeader value of X-Correlation-ID from the HTTP request
     * @return validated incoming correlation ID or a newly generated UUID
     */
    public static String resolveCorrelationId(String incomingHeader) {
        if (isValid(incomingHeader)) {
            return incomingHeader;
        }
        return generate();
    }

    /**
     * Retrieves the correlation ID from the current thread's MDC context, if set.
     *
     * @return correlation ID or null if none is bound to the thread
     */
    public static String getCurrentCorrelationId() {
        return org.slf4j.MDC.get(MDC_KEY);
    }
}
