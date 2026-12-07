package com.taskmatch.admin;

import com.taskmatch.admin.dto.AdminUserDetailsResponse;
import com.taskmatch.admin.dto.AdminUserSummaryResponse;
import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Service managing administrative user directory, role transitions,
 * account status toggling, and strict last-active-admin safeguards.
 */
@Service
public class AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserService.class);

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;

    @Autowired
    public AdminUserService(UserRepository userRepository, UserProfileRepository userProfileRepository) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository cannot be null");
        this.userProfileRepository = Objects.requireNonNull(userProfileRepository, "userProfileRepository cannot be null");
    }

    /**
     * Retrieves a paginated directory of users matching optional search and filter criteria.
     * Bulk-loads associated profile records to avoid N+1 query patterns.
     */
    @Transactional(readOnly = true)
    public Page<AdminUserSummaryResponse> getUsers(String search, Role role, Boolean enabled, Pageable pageable) {
        String sanitizedSearch = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
        Page<User> usersPage = userRepository.searchUsers(sanitizedSearch, role, enabled, pageable);

        List<Long> userIds = usersPage.getContent().stream()
                .map(User::getId)
                .toList();

        Map<Long, UserProfile> profileMap;
        if (!userIds.isEmpty()) {
            List<UserProfile> profiles = userProfileRepository.findByUserIdIn(userIds);
            profileMap = profiles.stream()
                    .filter(p -> p.getUser() != null)
                    .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (existing, replacement) -> existing));
        } else {
            profileMap = Collections.emptyMap();
        }

        return usersPage.map(user -> AdminUserSummaryResponse.of(user, profileMap.get(user.getId())));
    }

    /**
     * Retrieves comprehensive administrative details for a single user record.
     */
    @Transactional(readOnly = true)
    public AdminUserDetailsResponse getUserDetails(Long userId) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive: " + userId);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        UserProfile profile = userProfileRepository.findByUserId(userId).orElse(null);
        return AdminUserDetailsResponse.of(user, profile);
    }

    /**
     * Updates a user's role with last-active-admin and self-demotion protections.
     * Acquires pessimistic write lock on active administrator rows to prevent concurrent race conditions.
     */
    @Transactional
    public AdminUserSummaryResponse updateUserRole(Long targetUserId, Role newRole, User actingAdmin) {
        if (targetUserId == null || targetUserId <= 0) {
            throw new IllegalArgumentException("Target user ID must be positive: " + targetUserId);
        }
        if (newRole == null) {
            throw new IllegalArgumentException("New role must not be null");
        }
        if (actingAdmin == null) {
            throw new IllegalArgumentException("Acting administrator must not be null");
        }

        User targetUser = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + targetUserId));

        Role previousRole = targetUser.getRole();

        // Self-role-change protection: An admin cannot demote themselves
        if (actingAdmin.getId().equals(targetUserId) && newRole != Role.ADMIN) {
            log.warn("Administrative operation rejected: administrator cannot demote own role: actingAdminId={}, targetUserId={}",
                    actingAdmin.getId(), targetUserId);
            throw new IllegalArgumentException("Administrators cannot modify their own role; another administrator must perform this action");
        }

        // Last-active-admin protection
        if (previousRole == Role.ADMIN && newRole != Role.ADMIN) {
            List<User> activeAdmins = userRepository.findActiveAdminsForUpdate(Role.ADMIN);
            if (activeAdmins.size() <= 1) {
                log.warn("Administrative operation rejected: cannot demote the last active administrator: actingAdminId={}, targetUserId={}, activeAdminCount={}",
                        actingAdmin.getId(), targetUserId, activeAdmins.size());
                throw new IllegalStateException("Cannot demote the last active administrator");
            }
        }

        targetUser.setRole(newRole);
        User savedUser = userRepository.save(targetUser);

        log.info("Administrative audit: user role updated: actingAdminId={}, targetUserId={}, previousRole={}, newRole={}",
                actingAdmin.getId(), targetUserId, previousRole, newRole);

        UserProfile profile = userProfileRepository.findByUserId(targetUserId).orElse(null);
        return AdminUserSummaryResponse.of(savedUser, profile);
    }

    /**
     * Updates a user's enabled status (activation / deactivation).
     * Prevents self-deactivation and ensures the last active administrator cannot be deactivated.
     */
    @Transactional
    public AdminUserSummaryResponse updateUserStatus(Long targetUserId, boolean enabled, User actingAdmin) {
        if (targetUserId == null || targetUserId <= 0) {
            throw new IllegalArgumentException("Target user ID must be positive: " + targetUserId);
        }
        if (actingAdmin == null) {
            throw new IllegalArgumentException("Acting administrator must not be null");
        }

        User targetUser = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + targetUserId));

        boolean previousStatus = targetUser.isEnabled();

        // Self-deactivation protection
        if (actingAdmin.getId().equals(targetUserId) && !enabled) {
            log.warn("Administrative operation rejected: administrator cannot deactivate own account: actingAdminId={}, targetUserId={}",
                    actingAdmin.getId(), targetUserId);
            throw new IllegalArgumentException("Administrators cannot deactivate their own account; another administrator must perform this action");
        }

        // Last-active-admin deactivation protection
        if (targetUser.getRole() == Role.ADMIN && !enabled) {
            List<User> activeAdmins = userRepository.findActiveAdminsForUpdate(Role.ADMIN);
            if (activeAdmins.size() <= 1) {
                log.warn("Administrative operation rejected: cannot deactivate the last active administrator: actingAdminId={}, targetUserId={}, activeAdminCount={}",
                        actingAdmin.getId(), targetUserId, activeAdmins.size());
                throw new IllegalStateException("Cannot deactivate the last active administrator");
            }
        }

        targetUser.setEnabled(enabled);
        User savedUser = userRepository.save(targetUser);

        log.info("Administrative audit: user status updated: actingAdminId={}, targetUserId={}, previousStatus={}, newStatus={}",
                actingAdmin.getId(), targetUserId, previousStatus ? "ACTIVE" : "DEACTIVATED", enabled ? "ACTIVE" : "DEACTIVATED");

        UserProfile profile = userProfileRepository.findByUserId(targetUserId).orElse(null);
        return AdminUserSummaryResponse.of(savedUser, profile);
    }
}
