package com.taskmatch.common;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.logging.logback.StructuredLogEncoder;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ObservabilityLoggingTest {

    private LoggerContext context;
    private Logger logger;
    private StructuredLogEncoder encoder;

    @BeforeEach
    void setUp() {
        context = (LoggerContext) LoggerFactory.getILoggerFactory();
        context.putObject(org.springframework.core.env.Environment.class.getName(), new org.springframework.core.env.StandardEnvironment());
        logger = context.getLogger("com.taskmatch.test.ObservabilityLoggingTest");
        encoder = new StructuredLogEncoder();
        encoder.setContext(context);
        encoder.setFormat("logstash");
        encoder.setCharset(StandardCharsets.UTF_8);
        encoder.start();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        if (encoder != null && encoder.isStarted()) {
            encoder.stop();
        }
        MDC.clear();
    }

    @Test
    @DisplayName("StructuredLogEncoder produces valid single-line JSON logstash records with correlation ID")
    void testStructuredJsonOutputFormat() {
        MDC.put(CorrelationIdHandler.MDC_KEY, "test-corr-id-12345");

        LoggingEvent event = new LoggingEvent(
                "com.taskmatch.common.ObservabilityLoggingTest",
                logger,
                Level.INFO,
                "User authentication successful for userId=42",
                null,
                null
        );

        byte[] encodedBytes = encoder.encode(event);
        String jsonLog = new String(encodedBytes, StandardCharsets.UTF_8).trim();

        // Must start with { and end with }
        assertTrue(jsonLog.startsWith("{"), "JSON log record must start with '{'");
        assertTrue(jsonLog.endsWith("}"), "JSON log record must end with '}'");

        // Must be a single line (no raw line breaks inside the single event)
        assertFalse(jsonLog.contains("\r"), "JSON log record must not contain raw CR");
        long newlineCount = jsonLog.chars().filter(ch -> ch == '\n').count();
        assertEquals(0, newlineCount, "Single JSON log event must be serialized on a single line");

        // Core Logstash fields
        assertTrue(jsonLog.contains("\"@timestamp\""), "JSON log record must contain @timestamp");
        assertTrue(jsonLog.contains("\"message\":\"User authentication successful for userId=42\""), "JSON log record must contain message");
        assertTrue(jsonLog.contains("\"level\":\"INFO\""), "JSON log record must contain level");
        assertTrue(jsonLog.contains("\"correlationId\":\"test-corr-id-12345\""), "JSON log record must contain MDC correlationId");
    }

    @Test
    @DisplayName("StructuredLogEncoder safely escapes special characters, quotes, and newlines")
    void testJsonEscapingAndInjectionPrevention() {
        MDC.put(CorrelationIdHandler.MDC_KEY, "clean-id");

        // Attempt CRLF injection and quote escaping in log message
        String attackMessage = "Attacker payload: \r\n{\"malicious\":\"json\"}\n<script>alert('xss')</script>\\backslash";

        LoggingEvent event = new LoggingEvent(
                "com.taskmatch.common.ObservabilityLoggingTest",
                logger,
                Level.WARN,
                attackMessage,
                null,
                null
        );

        byte[] encodedBytes = encoder.encode(event);
        String jsonLog = new String(encodedBytes, StandardCharsets.UTF_8).trim();

        // Must remain single line
        assertEquals(0, jsonLog.chars().filter(ch -> ch == '\n').count(), "Escaped JSON log must not break into multiple lines");

        // Quotes, newlines, and backslashes must be JSON-escaped
        assertTrue(jsonLog.contains("\\n"), "Raw newlines must be converted to JSON-escaped \\n");
        assertTrue(jsonLog.contains("\\\"malicious\\\""), "Quotes must be JSON-escaped");
        assertTrue(jsonLog.contains("\\\\backslash"), "Backslashes must be JSON-escaped");
    }

    @Test
    @DisplayName("ApiErrorResponse correctly formats and standardizes RFC-compliant error payloads")
    void testApiErrorResponseStandardization() {
        ApiErrorResponse response = ApiErrorResponse.of(
                404,
                "User not found",
                "User with id 99 does not exist",
                "/api/users/99",
                "corr-99-abc"
        );

        assertEquals(404, response.getStatus());
        assertEquals("User not found", response.getError());
        assertEquals("User with id 99 does not exist", response.getMessage());
        assertEquals("/api/users/99", response.getPath());
        assertEquals("corr-99-abc", response.getCorrelationId());
        assertNotNull(response.getTimestamp());
        assertTrue(response.getValidationErrors().isEmpty());
    }

    @Test
    @DisplayName("ApiErrorResponse includes validation error dictionary when present")
    void testApiErrorResponseWithValidationErrors() {
        Map<String, String> fieldErrors = Map.of(
                "email", "must be a well-formed email address",
                "password", "must be at least 8 characters"
        );

        ApiErrorResponse response = ApiErrorResponse.of(
                400,
                "Validation failed",
                "Request validation failed",
                "/api/auth/register",
                "corr-reg-1",
                fieldErrors
        );

        assertEquals(400, response.getStatus());
        assertEquals(fieldErrors, response.getValidationErrors());
        assertEquals("corr-reg-1", response.getCorrelationId());
    }
}
