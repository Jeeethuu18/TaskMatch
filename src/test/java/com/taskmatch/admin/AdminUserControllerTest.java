package com.taskmatch.admin;

import com.taskmatch.admin.dto.AdminRoleUpdateRequest;
import com.taskmatch.admin.dto.AdminUserDetailsResponse;
import com.taskmatch.admin.dto.AdminUserStatusUpdateRequest;
import com.taskmatch.admin.dto.AdminUserSummaryResponse;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class AdminUserControllerTest {

    @Mock
    private AdminUserService adminUserService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private Authentication authentication;

    private AdminUserController controller;
    private User admin;

    @BeforeEach
    void setUp() {
        controller = new AdminUserController(adminUserService, userRepository);

        admin = new User("admin@test.com", "hash", Role.ADMIN, true);
        admin.setId(1L);
    }

    @Test
    @DisplayName("getUsers throws AccessDeniedException when authentication is missing")
    void getUsers_unauthenticated() {
        assertThatThrownBy(() -> controller.getUsers(null, null, null, null, 0, 10, "id,asc", null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("getUsers rejects unsupported sort properties")
    void getUsers_unsupportedSortField() {
        when(authentication.getPrincipal()).thenReturn(admin);

        assertThatThrownBy(() -> controller.getUsers(null, null, null, null, 0, 10, "password,desc", authentication))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported sort field: password");
    }

    @Test
    @DisplayName("getUsers succeeds with valid parameters")
    void getUsers_success() {
        when(authentication.getPrincipal()).thenReturn(admin);
        AdminUserSummaryResponse summary = new AdminUserSummaryResponse(
                2L, "u@test.com", Role.EMPLOYEE, true, "ACTIVE", "User", null, null, null, null, null,
                LocalDateTime.now(), LocalDateTime.now()
        );
        Page<AdminUserSummaryResponse> page = new PageImpl<>(List.of(summary));
        when(adminUserService.getUsers(eq("search"), eq(Role.EMPLOYEE), eq(true), any(Pageable.class)))
                .thenReturn(page);

        ResponseEntity<Page<AdminUserSummaryResponse>> response = controller.getUsers(
                "search", Role.EMPLOYEE, true, null, 0, 10, "email,desc", authentication
        );

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("updateUserRole passes acting admin and updates role")
    void updateUserRole_success() {
        when(authentication.getPrincipal()).thenReturn(admin);
        AdminUserSummaryResponse summary = new AdminUserSummaryResponse(
                2L, "u@test.com", Role.MANAGER, true, "ACTIVE", "User", null, null, null, null, null,
                LocalDateTime.now(), LocalDateTime.now()
        );
        when(adminUserService.updateUserRole(2L, Role.MANAGER, admin)).thenReturn(summary);

        ResponseEntity<AdminUserSummaryResponse> response = controller.updateUserRole(
                2L, new AdminRoleUpdateRequest(Role.MANAGER), authentication
        );

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().role()).isEqualTo(Role.MANAGER);
    }

    @Test
    @DisplayName("updateUserStatus passes acting admin and updates status")
    void updateUserStatus_success() {
        when(authentication.getPrincipal()).thenReturn(admin);
        AdminUserSummaryResponse summary = new AdminUserSummaryResponse(
                2L, "u@test.com", Role.EMPLOYEE, false, "DEACTIVATED", "User", null, null, null, null, null,
                LocalDateTime.now(), LocalDateTime.now()
        );
        when(adminUserService.updateUserStatus(2L, false, admin)).thenReturn(summary);

        ResponseEntity<AdminUserSummaryResponse> response = controller.updateUserStatus(
                2L, new AdminUserStatusUpdateRequest(false), authentication
        );

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().enabled()).isFalse();
    }
}
