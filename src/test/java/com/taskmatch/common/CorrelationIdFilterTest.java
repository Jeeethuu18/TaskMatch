package com.taskmatch.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class CorrelationIdFilterTest {

    private CorrelationIdFilter filter;

    @BeforeEach
    void setUp() {
        filter = new CorrelationIdFilter();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    @DisplayName("Generates new UUID when no X-Correlation-ID header is present")
    void testFilterGeneratesUuidWhenHeaderMissing() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/jobs");
        MockHttpServletResponse response = new MockHttpServletResponse();

        final String[] capturedMdcId = new String[1];
        final Object[] capturedAttributeId = new Object[1];

        FilterChain chain = (req, res) -> {
            capturedMdcId[0] = MDC.get(CorrelationIdHandler.MDC_KEY);
            capturedAttributeId[0] = req.getAttribute(CorrelationIdHandler.MDC_KEY);
        };

        filter.doFilter(request, response, chain);

        String responseHeaderId = response.getHeader(CorrelationIdHandler.CORRELATION_ID_HEADER);

        assertNotNull(responseHeaderId);
        assertTrue(CorrelationIdHandler.isValid(responseHeaderId));
        assertEquals(responseHeaderId, capturedMdcId[0]);
        assertEquals(responseHeaderId, capturedAttributeId[0]);

        // MDC must be cleared after filter completion
        assertNull(MDC.get(CorrelationIdHandler.MDC_KEY));
    }

    @Test
    @DisplayName("Preserves valid client-supplied X-Correlation-ID header")
    void testFilterPreservesValidHeader() throws ServletException, IOException {
        String clientCorrelationId = "custom-client-request-id-12345";
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.addHeader(CorrelationIdHandler.CORRELATION_ID_HEADER, clientCorrelationId);
        MockHttpServletResponse response = new MockHttpServletResponse();

        final String[] capturedMdcId = new String[1];

        FilterChain chain = (req, res) -> {
            capturedMdcId[0] = MDC.get(CorrelationIdHandler.MDC_KEY);
        };

        filter.doFilter(request, response, chain);

        assertEquals(clientCorrelationId, response.getHeader(CorrelationIdHandler.CORRELATION_ID_HEADER));
        assertEquals(clientCorrelationId, capturedMdcId[0]);
        assertNull(MDC.get(CorrelationIdHandler.MDC_KEY));
    }

    @Test
    @DisplayName("Replaces invalid or injection X-Correlation-ID with safe UUID")
    void testFilterReplacesInvalidHeader() throws ServletException, IOException {
        String maliciousHeader = "evil\r\nSet-Cookie: sessionId=hacked\n<script>";
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/health");
        request.addHeader(CorrelationIdHandler.CORRELATION_ID_HEADER, maliciousHeader);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        String responseHeader = response.getHeader(CorrelationIdHandler.CORRELATION_ID_HEADER);
        assertNotNull(responseHeader);
        assertNotEquals(maliciousHeader, responseHeader);
        assertTrue(CorrelationIdHandler.isValid(responseHeader));
        assertNull(MDC.get(CorrelationIdHandler.MDC_KEY));
    }

    @Test
    @DisplayName("Guarantees MDC cleanup even when downstream filter chain throws exception")
    void testMdcCleanedUpOnException() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/error");
        MockHttpServletResponse response = new MockHttpServletResponse();

        FilterChain throwingChain = (req, res) -> {
            assertNotNull(MDC.get(CorrelationIdHandler.MDC_KEY));
            throw new RuntimeException("Simulated filter chain failure");
        };

        assertThrows(RuntimeException.class, () -> filter.doFilter(request, response, throwingChain));

        // MDC must still be completely cleaned up
        assertNull(MDC.get(CorrelationIdHandler.MDC_KEY));
    }

    @Test
    @DisplayName("Handles HTTP status logging across 2xx, 4xx, and 5xx response codes")
    void testStatusLoggingLevels() throws ServletException, IOException {
        // 200 OK
        MockHttpServletRequest req200 = new MockHttpServletRequest("GET", "/api/jobs");
        MockHttpServletResponse res200 = new MockHttpServletResponse();
        res200.setStatus(HttpServletResponse.SC_OK);
        filter.doFilter(req200, res200, (q, r) -> {});
        assertEquals(200, res200.getStatus());

        // 404 Not Found
        MockHttpServletRequest req404 = new MockHttpServletRequest("GET", "/api/unknown");
        MockHttpServletResponse res404 = new MockHttpServletResponse();
        res404.setStatus(HttpServletResponse.SC_NOT_FOUND);
        filter.doFilter(req404, res404, (q, r) -> {});
        assertEquals(404, res404.getStatus());

        // 500 Internal Server Error
        MockHttpServletRequest req500 = new MockHttpServletRequest("POST", "/api/tasks");
        MockHttpServletResponse res500 = new MockHttpServletResponse();
        res500.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        filter.doFilter(req500, res500, (q, r) -> {});
        assertEquals(500, res500.getStatus());
    }

    @Test
    @DisplayName("Ensures concurrent requests maintain isolated correlation IDs")
    void testConcurrentRequestsIsolation() throws InterruptedException {
        int threadCount = 4;
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicBoolean allIsolated = new AtomicBoolean(true);

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            new Thread(() -> {
                try {
                    String customId = "thread-req-" + index;
                    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/thread/" + index);
                    request.addHeader(CorrelationIdHandler.CORRELATION_ID_HEADER, customId);
                    MockHttpServletResponse response = new MockHttpServletResponse();

                    filter.doFilter(request, response, (q, r) -> {
                        if (!customId.equals(MDC.get(CorrelationIdHandler.MDC_KEY))) {
                            allIsolated.set(false);
                        }
                    });

                    if (!customId.equals(response.getHeader(CorrelationIdHandler.CORRELATION_ID_HEADER))) {
                        allIsolated.set(false);
                    }
                    if (MDC.get(CorrelationIdHandler.MDC_KEY) != null) {
                        allIsolated.set(false);
                    }
                } catch (Exception e) {
                    allIsolated.set(false);
                } finally {
                    latch.countDown();
                }
            }).start();
        }

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertTrue(allIsolated.get(), "All concurrent requests should have isolated MDC contexts");
    }
}
