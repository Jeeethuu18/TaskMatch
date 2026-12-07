package com.taskmatch.admin;

import com.taskmatch.admin.dto.AdminRoleUpdateRequest;
import com.taskmatch.admin.dto.AdminUserDetailsResponse;
import com.taskmatch.admin.dto.AdminUserStatusUpdateRequest;
import com.taskmatch.admin.dto.AdminUserSummaryResponse;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

/**
 * REST controller for administrator-facing user directory, details, role modifications,
 * and account status management.
 * Secured to ADMIN role at both controller mapping and Spring Security filter level.
 */
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of(
            "id", "email", "role", "enabled", "createdAt", "updatedAt"
    );

    private final AdminUserService adminUserService;
    private final UserRepository userRepository;

    @Autowired
    public AdminUserController(AdminUserService adminUserService, UserRepository userRepository) {
        this.adminUserService = adminUserService;
        this.userRepository = userRepository;
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof User user) {
            return user;
        }
        String email;
        if (principal instanceof org.springframework.security.core.userdetails.UserDetails userDetails) {
            email = userDetails.getUsername();
        } else if (principal instanceof String emailStr) {
            email = emailStr;
        } else {
            email = authentication.getName();
        }
        if (email == null) {
            throw new AccessDeniedException("Authentication principal name is null");
        }
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new AccessDeniedException("Authenticated administrator not found: " + email));
    }

    private Pageable createPageable(Integer page, Integer size, String sort) {
        int pageNum = (page != null) ? page : 0;
        int pageSize = (size != null) ? size : 10;

        if (pageNum < 0) {
            throw new IllegalArgumentException("Page index must not be less than zero");
        }
        if (pageSize <= 0 || pageSize > 100) {
            throw new IllegalArgumentException("Page size must be between 1 and 100");
        }

        Sort sortObj = Sort.by(Sort.Direction.ASC, "id");
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",");
            String property = parts[0].trim();
            if (!ALLOWED_SORT_PROPERTIES.contains(property)) {
                throw new IllegalArgumentException("Unsupported sort field: " + property + ". Allowed fields: " + ALLOWED_SORT_PROPERTIES);
            }
            Sort.Direction direction = (parts.length > 1 && parts[1].trim().equalsIgnoreCase("desc"))
                    ? Sort.Direction.DESC
                    : Sort.Direction.ASC;
            sortObj = Sort.by(direction, property);
        }

        return PageRequest.of(pageNum, pageSize, sortObj);
    }

    /**
     * Paginated user directory with search and filtering.
     */
    @GetMapping
    public ResponseEntity<Page<AdminUserSummaryResponse>> getUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(defaultValue = "id,asc") String sort,
            Authentication authentication
    ) {
        getAuthenticatedUser(authentication);

        Boolean effectiveEnabled = enabled;
        if (effectiveEnabled == null && status != null && !status.isBlank()) {
            if (status.equalsIgnoreCase("ACTIVE")) {
                effectiveEnabled = true;
            } else if (status.equalsIgnoreCase("DEACTIVATED") || status.equalsIgnoreCase("INACTIVE")) {
                effectiveEnabled = false;
            }
        }

        Pageable pageable = createPageable(page, size, sort);
        Page<AdminUserSummaryResponse> users = adminUserService.getUsers(search, role, effectiveEnabled, pageable);
        return ResponseEntity.ok(users);
    }

    /**
     * Inspect individual user administrative details.
     */
    @GetMapping("/{id}")
    public ResponseEntity<AdminUserDetailsResponse> getUserDetails(
            @PathVariable Long id,
            Authentication authentication
    ) {
        getAuthenticatedUser(authentication);
        AdminUserDetailsResponse details = adminUserService.getUserDetails(id);
        return ResponseEntity.ok(details);
    }

    /**
     * Change a user's role.
     */
    @PutMapping("/{id}/role")
    public ResponseEntity<AdminUserSummaryResponse> updateUserRole(
            @PathVariable Long id,
            @Valid @RequestBody AdminRoleUpdateRequest request,
            Authentication authentication
    ) {
        User actingAdmin = getAuthenticatedUser(authentication);
        AdminUserSummaryResponse updated = adminUserService.updateUserRole(id, request.getRole(), actingAdmin);
        return ResponseEntity.ok(updated);
    }

    /**
     * Activate or deactivate a user account.
     */
    @PutMapping("/{id}/status")
    public ResponseEntity<AdminUserSummaryResponse> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody AdminUserStatusUpdateRequest request,
            Authentication authentication
    ) {
        User actingAdmin = getAuthenticatedUser(authentication);
        AdminUserSummaryResponse updated = adminUserService.updateUserStatus(id, request.getEnabled(), actingAdmin);
        return ResponseEntity.ok(updated);
    }
}
