package com.taskmatch.admin.dto;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.user.UserProfile;

import java.time.LocalDateTime;

/**
 * Detailed administrative view of an individual user record.
 * Protects authentication internals: excludes password hashes, JWTs, and credentials.
 */
public record AdminUserDetailsResponse(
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
        String bio,
        Integer yearsOfExperience,
        String currentJobTitle,
        String education,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static AdminUserDetailsResponse of(User user, UserProfile profile) {
        String firstName = profile != null ? profile.getFirstName() : null;
        String lastName = profile != null ? profile.getLastName() : null;
        String displayName;
        if (firstName != null && !firstName.isBlank()) {
            displayName = firstName + (lastName != null && !lastName.isBlank() ? " " + lastName : "");
        } else {
            displayName = user.getEmail();
        }

        return new AdminUserDetailsResponse(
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
                profile != null ? profile.getBio() : null,
                profile != null ? profile.getYearsOfExperience() : null,
                profile != null ? profile.getCurrentJobTitle() : null,
                profile != null ? profile.getEducation() : null,
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
