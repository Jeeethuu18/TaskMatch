package com.taskmatch.admin;

import com.taskmatch.admin.dto.AdminUserDetailsResponse;
import com.taskmatch.admin.dto.AdminUserSummaryResponse;
import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class AdminUserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    private AdminUserService adminUserService;

    private User admin1;
    private User admin2;
    private User employee;

    @BeforeEach
    void setUp() {
        adminUserService = new AdminUserService(userRepository, userProfileRepository);

        admin1 = new User("admin1@test.com", "hash", Role.ADMIN, true);
        admin1.setId(1L);

        admin2 = new User("admin2@test.com", "hash", Role.ADMIN, true);
        admin2.setId(2L);

        employee = new User("emp@test.com", "hash", Role.EMPLOYEE, true);
        employee.setId(3L);
    }

    @Test
    @DisplayName("getUsers maps directory and bulk loads user profiles")
    void getUsers_success() {
        PageRequest pageRequest = PageRequest.of(0, 10);
        when(userRepository.searchUsers(null, null, null, pageRequest))
                .thenReturn(new PageImpl<>(List.of(admin1, employee)));

        UserProfile profile = new UserProfile(employee);
        profile.updateBasicInfo("Alice", "Dev", "123", "NYC", "Bio");
        when(userProfileRepository.findByUserIdIn(List.of(1L, 3L)))
                .thenReturn(List.of(profile));

        Page<AdminUserSummaryResponse> page = adminUserService.getUsers(null, null, null, pageRequest);

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent().get(0).email()).isEqualTo("admin1@test.com");
        assertThat(page.getContent().get(1).displayName()).isEqualTo("Alice Dev");
    }

    @Test
    @DisplayName("getUserDetails returns details or throws 404")
    void getUserDetails_successAndNotFound() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(employee));
        when(userProfileRepository.findByUserId(3L)).thenReturn(Optional.empty());

        AdminUserDetailsResponse response = adminUserService.getUserDetails(3L);
        assertThat(response.id()).isEqualTo(3L);
        assertThat(response.email()).isEqualTo("emp@test.com");

        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> adminUserService.getUserDetails(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("updateUserRole prevents self-demotion")
    void updateUserRole_preventsSelfDemotion() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin1));

        assertThatThrownBy(() -> adminUserService.updateUserRole(1L, Role.MANAGER, admin1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Administrators cannot modify their own role");
    }

    @Test
    @DisplayName("updateUserRole throws IllegalStateException if attempting to demote last active admin")
    void updateUserRole_lastAdminDemotionBlocked() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(admin2));
        when(userRepository.findActiveAdminsForUpdate(Role.ADMIN)).thenReturn(List.of(admin2));

        assertThatThrownBy(() -> adminUserService.updateUserRole(2L, Role.MANAGER, admin1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot demote the last active administrator");
    }

    @Test
    @DisplayName("updateUserRole succeeds when multiple active admins exist")
    void updateUserRole_multipleAdminsSucceeds() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(admin2));
        when(userRepository.findActiveAdminsForUpdate(Role.ADMIN)).thenReturn(List.of(admin1, admin2));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userProfileRepository.findByUserId(2L)).thenReturn(Optional.empty());

        AdminUserSummaryResponse result = adminUserService.updateUserRole(2L, Role.MANAGER, admin1);

        assertThat(result.role()).isEqualTo(Role.MANAGER);
        verify(userRepository).save(admin2);
    }

    @Test
    @DisplayName("updateUserStatus prevents self-deactivation")
    void updateUserStatus_preventsSelfDeactivation() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin1));

        assertThatThrownBy(() -> adminUserService.updateUserStatus(1L, false, admin1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Administrators cannot deactivate their own account");
    }

    @Test
    @DisplayName("updateUserStatus throws IllegalStateException if attempting to deactivate last active admin")
    void updateUserStatus_lastAdminDeactivationBlocked() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(admin2));
        when(userRepository.findActiveAdminsForUpdate(Role.ADMIN)).thenReturn(List.of(admin2));

        assertThatThrownBy(() -> adminUserService.updateUserStatus(2L, false, admin1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot deactivate the last active administrator");
    }

    @Test
    @DisplayName("updateUserStatus succeeds for active admin when multiple admins exist")
    void updateUserStatus_multipleAdminsDeactivationSucceeds() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(admin2));
        when(userRepository.findActiveAdminsForUpdate(Role.ADMIN)).thenReturn(List.of(admin1, admin2));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userProfileRepository.findByUserId(2L)).thenReturn(Optional.empty());

        AdminUserSummaryResponse result = adminUserService.updateUserStatus(2L, false, admin1);

        assertThat(result.enabled()).isFalse();
        assertThat(result.status()).isEqualTo("DEACTIVATED");
        verify(userRepository).save(admin2);
    }
}
