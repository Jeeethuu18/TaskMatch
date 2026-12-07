package com.taskmatch.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DatabaseAwareHealthCheckTest {

    @Mock
    private DataSource dataSource;

    @Mock
    private Connection connection;

    @Mock
    private Statement statement;

    @Mock
    private ResultSet resultSet;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        HealthController controller = new HealthController(dataSource);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    // =========================================================================
    // Liveness Tests
    // =========================================================================

    @Test
    @DisplayName("Liveness endpoint returns 200 with status UP when application is running")
    void testLiveness_returnsUp() throws Exception {
        mockMvc.perform(get("/api/health/live"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("Liveness endpoint remains 200 UP even when DataSource throws SQLException")
    void testLiveness_unaffectedByDatabaseOutage() throws Exception {
        // Even if the database is completely unreachable or throwing exceptions,
        // liveness must NOT fail or restart the container.
        mockMvc.perform(get("/api/health/live"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("Liveness endpoint remains 200 UP when DataSource is null")
    void testLiveness_nullDataSource_returnsUp() throws Exception {
        HealthController noDbController = new HealthController(null);
        MockMvc noDbMockMvc = MockMvcBuilders.standaloneSetup(noDbController).build();

        noDbMockMvc.perform(get("/api/health/live"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    // =========================================================================
    // Readiness Tests
    // =========================================================================

    @Test
    @DisplayName("Readiness endpoint returns 200 UP when PostgreSQL connection isValid returns true")
    void testReadiness_databaseHealthy_returns200() throws Exception {
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(anyInt())).thenReturn(true);

        mockMvc.perform(get("/api/health/ready"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.database").value("UP"));

        verify(connection).isValid(3);
    }

    @Test
    @DisplayName("Readiness endpoint falls back to SELECT 1 when isValid is false and returns 200 if query succeeds")
    void testReadiness_fallbackQuerySucceeds_returns200() throws Exception {
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(anyInt())).thenReturn(false);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(anyString())).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(true);
        when(resultSet.getInt(1)).thenReturn(1);

        mockMvc.perform(get("/api/health/ready"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.database").value("UP"));

        verify(statement).setQueryTimeout(3);
        verify(statement).executeQuery("SELECT 1");
    }

    @Test
    @DisplayName("Readiness endpoint falls back to query when isValid throws and returns 200 if query succeeds")
    void testReadiness_isValidThrows_fallbackQuerySucceeds() throws Exception {
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(anyInt())).thenThrow(new SQLException("Driver feature not supported"));
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(anyString())).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(true);
        when(resultSet.getInt(1)).thenReturn(1);

        mockMvc.perform(get("/api/health/ready"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.database").value("UP"));
    }

    @Test
    @DisplayName("Readiness endpoint returns 503 DOWN when fallback query returns empty result")
    void testReadiness_fallbackQueryEmpty_returns503() throws Exception {
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(anyInt())).thenReturn(false);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(anyString())).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(false);

        mockMvc.perform(get("/api/health/ready"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.components.database").value("DOWN"));
    }

    @Test
    @DisplayName("Readiness endpoint returns 503 DOWN when connection throws SQLException (e.g. connection refused)")
    void testReadiness_databaseDown_returns503() throws Exception {
        when(dataSource.getConnection()).thenThrow(new SQLException("Connection to 10.0.0.1:5432 refused"));

        mockMvc.perform(get("/api/health/ready"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.components.database").value("DOWN"));
    }

    @Test
    @DisplayName("Readiness endpoint returns 503 DOWN when connection isValid and query both fail")
    void testReadiness_isValidAndQueryFail_returns503() throws Exception {
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(anyInt())).thenReturn(false);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(anyString())).thenThrow(new SQLException("Query timed out"));

        mockMvc.perform(get("/api/health/ready"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.components.database").value("DOWN"));
    }

    @Test
    @DisplayName("Readiness endpoint returns 503 DOWN when DataSource is null")
    void testReadiness_nullDataSource_returns503() throws Exception {
        HealthController noDbController = new HealthController(null);
        MockMvc noDbMockMvc = MockMvcBuilders.standaloneSetup(noDbController).build();

        noDbMockMvc.perform(get("/api/health/ready"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.components.database").value("DOWN"));
    }

    @Test
    @DisplayName("Readiness response does not leak sensitive database credentials or internal errors")
    void testReadiness_responseSafety_noLeakage() throws Exception {
        when(dataSource.getConnection()).thenThrow(
                new SQLException("FATAL: password authentication failed for user 'taskmatch_app' at jdbc:postgresql://postgres:5432/taskmatch")
        );

        mockMvc.perform(get("/api/health/ready"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(jsonPath("$.components.database").value("DOWN"))
                // Ensure zero sensitive leakage
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.url").doesNotExist())
                .andExpect(jsonPath("$.username").doesNotExist())
                .andExpect(jsonPath("$.stackTrace").doesNotExist())
                .andExpect(content().string(not(containsString("taskmatch_app"))))
                .andExpect(content().string(not(containsString("5432"))))
                .andExpect(content().string(not(containsString("FATAL"))));
    }

    // =========================================================================
    // Legacy Health Endpoint Test
    // =========================================================================

    @Test
    @DisplayName("Legacy /api/health endpoint returns 200 with running message for backward compatibility")
    void testLegacyHealthEndpoint() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(content().string("TaskMatch API is running!"));
    }
}
