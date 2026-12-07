package com.taskmatch.admin.dto;

import jakarta.validation.constraints.NotNull;

public class AdminUserStatusUpdateRequest {

    @NotNull(message = "Enabled flag must not be null")
    private Boolean enabled;

    public AdminUserStatusUpdateRequest() {
    }

    public AdminUserStatusUpdateRequest(Boolean enabled) {
        this.enabled = enabled;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }
}
