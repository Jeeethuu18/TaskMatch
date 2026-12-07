package com.taskmatch.notification.dto;

import java.time.LocalDateTime;

public class MarkNotificationReadResponse {

    private Long id;
    private boolean read;
    private LocalDateTime readAt;
    private int updatedCount;
    private String message;

    public MarkNotificationReadResponse() {
    }

    public MarkNotificationReadResponse(int updatedCount, String message) {
        this.id = null;
        this.read = true;
        this.readAt = LocalDateTime.now();
        this.updatedCount = updatedCount;
        this.message = message;
    }

    public MarkNotificationReadResponse(Long id, boolean read, LocalDateTime readAt, int updatedCount, String message) {
        this.id = id;
        this.read = read;
        this.readAt = readAt;
        this.updatedCount = updatedCount;
        this.message = message;
    }

    public Long getId() {
        return id;
    }

    public boolean isRead() {
        return read;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public int getUpdatedCount() {
        return updatedCount;
    }

    public String getMessage() {
        return message;
    }
}
