package com.taskmatch.auth.dto;

import com.taskmatch.entity.Role;

public class LoginResponse {

    private Long id;
    private String email;
    private Role role;
    private String message;
    private String token;

    public LoginResponse() {
    }

    public LoginResponse(Long id, String email, Role role, String message) {
        this(id, email, role, message, null);
    }

    public LoginResponse(Long id, String email, Role role, String message, String token) {
        this.id = id;
        this.email = email;
        this.role = role;
        this.message = message;
        this.token = token;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }
}
