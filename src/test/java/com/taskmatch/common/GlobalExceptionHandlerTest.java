package com.taskmatch.common;

import com.taskmatch.auth.exception.InvalidCredentialsException;
import com.taskmatch.exception.EmailAlreadyExistsException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new TestExceptionController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    @DisplayName("ResourceNotFoundException returns 404 with standardized error body")
    void testResourceNotFound() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-404");

        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Job not found with ID: 999"))
                .andExpect(jsonPath("$.message").value("Job not found with ID: 999"))
                .andExpect(jsonPath("$.path").value("/test/not-found"))
                .andExpect(jsonPath("$.correlationId").value("trace-404"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.stackTrace").doesNotExist())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    @DisplayName("IllegalStateException returns 409 Conflict with standardized error body")
    void testIllegalState() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-409");

        mockMvc.perform(get("/test/illegal-state"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Task assignment is already finalized"))
                .andExpect(jsonPath("$.message").value("Task assignment is already finalized"))
                .andExpect(jsonPath("$.path").value("/test/illegal-state"))
                .andExpect(jsonPath("$.correlationId").value("trace-409"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @DisplayName("IllegalArgumentException returns 400 Bad Request with standardized error body")
    void testIllegalArgument() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-400-arg");

        mockMvc.perform(get("/test/illegal-argument"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Page index must be non-negative"))
                .andExpect(jsonPath("$.message").value("Page index must be non-negative"))
                .andExpect(jsonPath("$.path").value("/test/illegal-argument"))
                .andExpect(jsonPath("$.correlationId").value("trace-400-arg"));
    }

    @Test
    @DisplayName("EmailAlreadyExistsException returns 400 Bad Request matching established auth contract")
    void testEmailAlreadyExists() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-email-exists");

        mockMvc.perform(get("/test/email-exists"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Email is already registered: dup@example.com"))
                .andExpect(jsonPath("$.message").value("Email is already registered: dup@example.com"))
                .andExpect(jsonPath("$.path").value("/test/email-exists"))
                .andExpect(jsonPath("$.correlationId").value("trace-email-exists"));
    }

    @Test
    @DisplayName("InvalidCredentialsException returns 401 Unauthorized with standardized error body")
    void testInvalidCredentials() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-invalid-cred");

        mockMvc.perform(get("/test/invalid-credentials"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Invalid email or password"))
                .andExpect(jsonPath("$.path").value("/test/invalid-credentials"))
                .andExpect(jsonPath("$.correlationId").value("trace-invalid-cred"))
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("BadCredentialsException returns 401 Unauthorized with standardized error body")
    void testBadCredentials() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-bad-cred");

        mockMvc.perform(get("/test/bad-credentials"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Invalid email or password"))
                .andExpect(jsonPath("$.correlationId").value("trace-bad-cred"));
    }

    @Test
    @DisplayName("AccessDeniedException returns 403 Forbidden with standardized error body")
    void testAccessDenied() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-403");

        mockMvc.perform(get("/test/access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("Access denied: insufficient permissions"))
                .andExpect(jsonPath("$.path").value("/test/access-denied"))
                .andExpect(jsonPath("$.correlationId").value("trace-403"));
    }

    @Test
    @DisplayName("MethodArgumentNotValidException returns 400 with field-level validation errors")
    void testMethodArgumentNotValid() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-validation");

        String invalidBody = """
                {
                    "email": "not-valid-email",
                    "password": ""
                }
                """;

        mockMvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Request validation failed"))
                .andExpect(jsonPath("$.validationErrors.email").value("Email must be a valid format"))
                .andExpect(jsonPath("$.validationErrors.password").value("Password is required"))
                .andExpect(jsonPath("$.path").value("/test/validation"))
                .andExpect(jsonPath("$.correlationId").value("trace-validation"))
                // Password value itself must NOT be echoed
                .andExpect(jsonPath("$.validationErrors.passwordValue").doesNotExist());
    }

    @Test
    @DisplayName("MethodArgumentTypeMismatchException returns 400 and sanitizes parameter values")
    void testTypeMismatchSanitization() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-type-mismatch");

        // Send a malicious payload in parameter
        mockMvc.perform(get("/test/type-mismatch?id=<script>alert('xss')</script>"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid value for parameter: id"))
                // Script tags or raw injected value must NOT be reflected
                .andExpect(jsonPath("$.message", not(containsString("<script>"))))
                .andExpect(jsonPath("$.error", not(containsString("<script>"))));
    }

    @Test
    @DisplayName("HttpMessageNotReadableException returns 400 without leaking Jackson internals")
    void testHttpMessageNotReadable() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-not-readable");

        mockMvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ malformed json string :::"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Malformed request body or invalid parameter format"))
                .andExpect(jsonPath("$.message", not(containsString("com.fasterxml.jackson"))));
    }

    @Test
    @DisplayName("DataIntegrityViolationException returns 409 without leaking SQL, tables, or driver details")
    void testDataIntegrityViolation() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-integrity");

        mockMvc.perform(get("/test/integrity-violation"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Database conflict: operation violates a data integrity constraint"))
                // Ensure SQL queries, table names, and constraint names are NOT leaked
                .andExpect(jsonPath("$.message", not(containsString("SELECT"))))
                .andExpect(jsonPath("$.message", not(containsString("uk_users_email"))))
                .andExpect(jsonPath("$.message", not(containsString("users"))));
    }

    @Test
    @DisplayName("DataAccessException returns 500 without leaking SQL statements or database details")
    void testDataAccessException() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-data-access");

        mockMvc.perform(get("/test/data-access-failure"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.message").value("A database error occurred while processing the request"))
                .andExpect(jsonPath("$.message", not(containsString("SELECT"))));
    }

    @Test
    @DisplayName("Unexpected Exception returns 500 without leaking stack traces or internal class names")
    void testUnexpectedException() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-unexpected");

        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(jsonPath("$.path").value("/test/unexpected"))
                .andExpect(jsonPath("$.correlationId").value("trace-unexpected"))
                .andExpect(jsonPath("$.stackTrace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(jsonPath("$.message", not(containsString("NullPointerException"))));
    }

    @Test
    @DisplayName("Request path excludes query parameters")
    void testPathExcludesQueryParameters() throws Exception {
        MDC.put(CorrelationIdHandler.MDC_KEY, "trace-query-strip");

        mockMvc.perform(get("/test/illegal-argument?secretToken=sensitive123&filter=xyz"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.path").value("/test/illegal-argument"))
                .andExpect(jsonPath("$.path", not(containsString("secretToken"))))
                .andExpect(jsonPath("$.path", not(containsString("filter"))));
    }

    // =========================================================================
    // Dummy Controller For Testing Exception Handlers
    // =========================================================================

    @RestController
    @RequestMapping("/test")
    static class TestExceptionController {

        @GetMapping("/not-found")
        public void notFound() {
            throw new ResourceNotFoundException("Job not found with ID: 999");
        }

        @GetMapping("/illegal-state")
        public void illegalState() {
            throw new IllegalStateException("Task assignment is already finalized");
        }

        @GetMapping("/illegal-argument")
        public void illegalArgument() {
            throw new IllegalArgumentException("Page index must be non-negative");
        }

        @GetMapping("/email-exists")
        public void emailExists() {
            throw new EmailAlreadyExistsException("Email is already registered: dup@example.com");
        }

        @GetMapping("/invalid-credentials")
        public void invalidCredentials() {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        @GetMapping("/bad-credentials")
        public void badCredentials() {
            throw new BadCredentialsException("Bad credentials");
        }

        @GetMapping("/access-denied")
        public void accessDenied() {
            throw new AccessDeniedException("Access denied: insufficient permissions");
        }

        @PostMapping("/validation")
        public void validation(@Valid @RequestBody TestValidationDto dto) {
            // No-op
        }

        @GetMapping("/type-mismatch")
        public void typeMismatch(@RequestParam("id") Long id) {
            // No-op
        }

        @GetMapping("/integrity-violation")
        public void integrityViolation() {
            throw new DataIntegrityViolationException(
                    "could not execute statement; SQL [INSERT INTO users (email) VALUES (?)]; constraint [uk_users_email]",
                    new RuntimeException("Detail: Key (email)=(test@example.com) already exists.")
            );
        }

        @GetMapping("/data-access-failure")
        public void dataAccessFailure() {
            throw new DataAccessException("Connection to PostgreSQL failed: connection refused at 10.0.0.1:5432") {};
        }

        @GetMapping("/unexpected")
        public void unexpected() {
            throw new NullPointerException("Simulated unexpected internal null pointer");
        }
    }

    static class TestValidationDto {
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid format")
        private String email;

        @NotBlank(message = "Password is required")
        private String password;

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }
}
