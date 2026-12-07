package com.taskmatch.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Map;

/**
 * HealthController providing separate liveness and database-aware readiness checks.
 * - Liveness (/api/health/live): Confirms application process is operational without DB dependency.
 * - Readiness (/api/health/ready): Confirms genuine PostgreSQL connectivity with a bounded timeout.
 * - Legacy (/api/health): Preserves existing simple health status for backward compatibility.
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);
    private static final int DB_TIMEOUT_SECONDS = 3;

    private final DataSource dataSource;

    public HealthController(@Autowired(required = false) DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Backward-compatible legacy health endpoint.
     */
    @GetMapping
    public String healthCheck() {
        return "TaskMatch API is running!";
    }

    /**
     * Liveness check: confirms backend process is running and responding.
     * Does NOT depend on PostgreSQL, preventing restart loops during temporary database downtime.
     */
    @GetMapping("/live")
    public ResponseEntity<Map<String, String>> checkLiveness() {
        return ResponseEntity.ok(Map.of("status", "UP"));
    }

    /**
     * Readiness check: confirms backend is ready to accept and process application requests,
     * including successful PostgreSQL connectivity via a bounded-timeout validation check.
     */
    @GetMapping("/ready")
    public ResponseEntity<Map<String, Object>> checkReadiness() {
        boolean dbHealthy = isDatabaseHealthy();
        if (dbHealthy) {
            return ResponseEntity.ok(Map.of(
                    "status", "UP",
                    "components", Map.of("database", "UP")
            ));
        } else {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                    "status", "DOWN",
                    "components", Map.of("database", "DOWN")
            ));
        }
    }

    private boolean isDatabaseHealthy() {
        if (dataSource == null) {
            log.warn("Database readiness probe failed: DataSource bean is not configured");
            return false;
        }
        try (Connection conn = dataSource.getConnection()) {
            boolean valid = false;
            try {
                valid = conn.isValid(DB_TIMEOUT_SECONDS);
            } catch (Exception ex) {
                log.debug("Connection.isValid() check threw exception, falling back to query: {}", ex.getClass().getSimpleName());
            }

            if (valid) {
                return true;
            }

            // Fallback validation query with bounded timeout and verified result
            try (Statement stmt = conn.createStatement()) {
                stmt.setQueryTimeout(DB_TIMEOUT_SECONDS);
                try (ResultSet rs = stmt.executeQuery("SELECT 1")) {
                    return rs.next() && rs.getInt(1) == 1;
                }
            }
        } catch (Exception ex) {
            log.warn("Database readiness probe failed: [exception={}] Database connection or health check query failed",
                    ex.getClass().getSimpleName());
            log.debug("Database readiness failure details", ex);
            return false;
        }
    }
}
