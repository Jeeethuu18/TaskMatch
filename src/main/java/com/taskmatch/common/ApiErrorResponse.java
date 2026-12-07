package com.taskmatch.common;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;

/**
 * Standardized API Error Response DTO for TaskMatch.
 * Guarantees a consistent, predictable JSON error response across all endpoints.
 * Never leaks internal stack traces, SQL queries, database details, Java class names,
 * file paths, JWT secrets, passwords, or infrastructure internals.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiErrorResponse {

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
    private Instant timestamp;

    private int status;
    private String error;
    private String message;
    private String path;
    private String correlationId;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private Map<String, String> validationErrors;

    public ApiErrorResponse() {
        this.timestamp = Instant.now();
    }

    public ApiErrorResponse(int status, String error, String message, String path, String correlationId) {
        this.timestamp = Instant.now();
        this.status = status;
        this.error = error;
        this.message = message;
        this.path = path;
        this.correlationId = correlationId;
    }

    public ApiErrorResponse(int status, String error, String message, String path, String correlationId, Map<String, String> validationErrors) {
        this(status, error, message, path, correlationId);
        this.validationErrors = validationErrors;
    }

    public static ApiErrorResponse of(int status, String error, String message, String path, String correlationId) {
        return new ApiErrorResponse(status, error, message, path, correlationId);
    }

    public static ApiErrorResponse of(int status, String error, String message, String path, String correlationId, Map<String, String> validationErrors) {
        return new ApiErrorResponse(status, error, message, path, correlationId, validationErrors);
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public Map<String, String> getValidationErrors() {
        return validationErrors != null ? validationErrors : Collections.emptyMap();
    }

    public void setValidationErrors(Map<String, String> validationErrors) {
        this.validationErrors = validationErrors;
    }
}
