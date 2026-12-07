package com.taskmatch.admin.dto;

import com.taskmatch.entity.Role;
import jakarta.validation.constraints.NotNull;

public class AdminRoleUpdateRequest {

    @NotNull(message = "Role must not be null")
    private Role role;

    public AdminRoleUpdateRequest() {
    }

    public AdminRoleUpdateRequest(Role role) {
        this.role = role;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }
}
