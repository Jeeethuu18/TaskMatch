package com.taskmatch.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import static org.junit.jupiter.api.Assertions.*;

class CorrelationIdHandlerTest {

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    @DisplayName("isValid accepts valid alphanumeric and hyphen strings up to 64 chars")
    void testIsValid_ValidStrings() {
        assertTrue(CorrelationIdHandler.isValid("req-12345-abc"));
        assertTrue(CorrelationIdHandler.isValid("550e8400-e29b-41d4-a716-446655440000"));
        assertTrue(CorrelationIdHandler.isValid("a".repeat(64)));
        assertTrue(CorrelationIdHandler.isValid("1234567890"));
    }

    @Test
    @DisplayName("isValid rejects null, empty, oversized strings, and invalid characters")
    void testIsValid_InvalidStrings() {
        assertFalse(CorrelationIdHandler.isValid(null));
        assertFalse(CorrelationIdHandler.isValid(""));
        assertFalse(CorrelationIdHandler.isValid("a".repeat(65))); // Exceeds 64 chars
        assertFalse(CorrelationIdHandler.isValid("id with spaces"));
        assertFalse(CorrelationIdHandler.isValid("id\r\nCRLF-injection"));
        assertFalse(CorrelationIdHandler.isValid("id\nLF-injection"));
        assertFalse(CorrelationIdHandler.isValid("<script>alert(1)</script>"));
        assertFalse(CorrelationIdHandler.isValid("id;DROP TABLE users;--"));
        assertFalse(CorrelationIdHandler.isValid("id\"quoted\""));
        assertFalse(CorrelationIdHandler.isValid("id'single'"));
        assertFalse(CorrelationIdHandler.isValid("id.with.dots"));
        assertFalse(CorrelationIdHandler.isValid("id_with_underscores")); // Only alphanumeric and hyphens
    }

    @Test
    @DisplayName("generate produces valid unique UUIDs")
    void testGenerate() {
        String id1 = CorrelationIdHandler.generate();
        String id2 = CorrelationIdHandler.generate();

        assertNotNull(id1);
        assertNotNull(id2);
        assertNotEquals(id1, id2);
        assertTrue(CorrelationIdHandler.isValid(id1));
        assertTrue(CorrelationIdHandler.isValid(id2));
    }

    @Test
    @DisplayName("resolveCorrelationId preserves valid client IDs and generates UUID for invalid or missing IDs")
    void testResolveCorrelationId() {
        String validId = "custom-client-id-999";
        assertEquals(validId, CorrelationIdHandler.resolveCorrelationId(validId));

        // Invalid incoming inputs should produce a new valid UUID
        String resolvedNull = CorrelationIdHandler.resolveCorrelationId(null);
        assertTrue(CorrelationIdHandler.isValid(resolvedNull));

        String resolvedEmpty = CorrelationIdHandler.resolveCorrelationId("");
        assertTrue(CorrelationIdHandler.isValid(resolvedEmpty));

        String resolvedInjection = CorrelationIdHandler.resolveCorrelationId("test\r\ninjection");
        assertTrue(CorrelationIdHandler.isValid(resolvedInjection));
        assertNotEquals("test\r\ninjection", resolvedInjection);

        String resolvedOversized = CorrelationIdHandler.resolveCorrelationId("a".repeat(100));
        assertTrue(CorrelationIdHandler.isValid(resolvedOversized));
        assertEquals(36, resolvedOversized.length()); // UUID length
    }

    @Test
    @DisplayName("getCurrentCorrelationId retrieves value bound to MDC")
    void testGetCurrentCorrelationId() {
        assertNull(CorrelationIdHandler.getCurrentCorrelationId());

        MDC.put(CorrelationIdHandler.MDC_KEY, "test-mdc-corr-id");
        assertEquals("test-mdc-corr-id", CorrelationIdHandler.getCurrentCorrelationId());

        MDC.remove(CorrelationIdHandler.MDC_KEY);
        assertNull(CorrelationIdHandler.getCurrentCorrelationId());
    }
}
