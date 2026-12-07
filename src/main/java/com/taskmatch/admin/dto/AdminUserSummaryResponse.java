package com.taskmatch.admin.dto;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.user.UserProfile;

import java.time.LocalDateTime;

/**
 * Public administrative projection of a user record.
 * Protects authentication internals: excludes password hashes, JWTs, and secrets.
 */
public record AdminUserSummaryResponse(
        Long id,
        String email,
        Role role,
        boolean enabled,
        String status,
        String displayName,
        String firstName,
        String lastName,
        String phone,
        String location,
        String jobTitle,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static AdminUserSummaryResponse of(User user, UserProfile profile) {
        String firstName = profile != null ? profile.getFirstName() : null;
        String lastName = profile != null ? profile.getLastName() : null;
        String displayName;
        if (firstName != null && !firstName.isBlank()) {
            displayName = firstName + (lastName != null && !lastName.isBlank() ? " " + lastName : "");
        } else {
            displayName = user.getEmail();
        }

        return new AdminUserSummaryResponse(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                user.isEnabled(),
                user.isEnabled() ? "ACTIVE" : "DEACTIVATED",
                displayName,
                firstName,
                lastName,
                profile != null ? profile.getPhone() : null,
                profile != null ? profile.getLocation() : null,
                profile != null ? profile.getCurrentJobTitle() : null,
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
