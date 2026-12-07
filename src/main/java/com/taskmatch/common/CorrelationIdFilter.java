package com.taskmatch.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Servlet filter that manages request correlation IDs and HTTP request observability.
 * Executes at HIGHEST_PRECEDENCE before Spring Security and application filters, ensuring
 * that the correlation ID is populated in MDC for all logging (including 401/403 security errors).
 * Clears MDC upon request completion to prevent thread-local leakage.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        long startTime = System.currentTimeMillis();

        String incomingHeader = request.getHeader(CorrelationIdHandler.CORRELATION_ID_HEADER);
        String correlationId = CorrelationIdHandler.resolveCorrelationId(incomingHeader);

        MDC.put(CorrelationIdHandler.MDC_KEY, correlationId);
        request.setAttribute(CorrelationIdHandler.MDC_KEY, correlationId);
        response.setHeader(CorrelationIdHandler.CORRELATION_ID_HEADER, correlationId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            try {
                long duration = System.currentTimeMillis() - startTime;
                int status = response.getStatus();
                String method = request.getMethod();
                String uri = request.getRequestURI();

                if (status >= 500) {
                    log.error("HTTP request completed: method={}, uri={}, status={}, durationMs={}", method, uri, status, duration);
                } else if (status >= 400) {
                    log.warn("HTTP request completed: method={}, uri={}, status={}, durationMs={}", method, uri, status, duration);
                } else {
                    log.info("HTTP request completed: method={}, uri={}, status={}, durationMs={}", method, uri, status, duration);
                }
            } finally {
                MDC.remove(CorrelationIdHandler.MDC_KEY);
            }
        }
    }
}
