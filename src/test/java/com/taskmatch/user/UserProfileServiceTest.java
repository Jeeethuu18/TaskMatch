package com.taskmatch.user;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @InjectMocks
    private UserProfileService userProfileService;

    @Test
    @DisplayName("createProfile should succeed for an existing user without a profile")
    void createProfileSucceedsForExistingUserWithoutProfile() {
        User user = new User("candidate@example.com", "hash", Role.CANDIDATE);
        user.setId(1L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userProfileRepository.existsByUserId(1L)).thenReturn(false);
        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfile created = userProfileService.createProfile(1L);

        assertThat(created).isNotNull();
        assertThat(created.getUser()).isEqualTo(user);
        verify(userProfileRepository).save(any(UserProfile.class));
    }

    @Test
    @DisplayName("createProfile should fail with ResourceNotFoundException for nonexistent user")
    void createProfileFailsForNonexistentUser() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userProfileService.createProfile(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found with ID: 99");

        verify(userProfileRepository, never()).save(any());
    }

    @Test
    @DisplayName("createProfile should reject duplicate profile with IllegalStateException")
    void createProfileRejectsDuplicateProfile() {
        User user = new User("candidate@example.com", "hash", Role.CANDIDATE);
        user.setId(2L);

        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(userProfileRepository.existsByUserId(2L)).thenReturn(true);

        assertThatThrownBy(() -> userProfileService.createProfile(2L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("User already has a profile with user ID: 2");

        verify(userProfileRepository, never()).save(any());
    }

    @Test
    @DisplayName("getProfile should return profile when it exists")
    void getProfileReturnsProfile() {
        User user = new User("candidate@example.com", "hash", Role.CANDIDATE);
        user.setId(3L);
        UserProfile profile = new UserProfile(user);

        when(userProfileRepository.findByUserId(3L)).thenReturn(Optional.of(profile));

        UserProfile found = userProfileService.getProfile(3L);

        assertThat(found).isNotNull();
        assertThat(found.getUser()).isEqualTo(user);
    }

    @Test
    @DisplayName("getProfile should throw ResourceNotFoundException when profile does not exist")
    void getProfileThrowsResourceNotFoundExceptionWhenAbsent() {
        when(userProfileRepository.findByUserId(4L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userProfileService.getProfile(4L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Profile not found for user ID: 4");
    }

    @Test
    @DisplayName("updateBasicInfo should update fields and save profile")
    void updateBasicInfoUpdatesFieldsAndSaves() {
        User user = new User("candidate@example.com", "hash", Role.CANDIDATE);
        user.setId(5L);
        UserProfile profile = new UserProfile(user);

        when(userProfileRepository.findByUserId(5L)).thenReturn(Optional.of(profile));
        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfile updated = userProfileService.updateBasicInfo(
                5L, "Alice", "Smith", "+123456789", "Seattle, WA", "Experienced software engineer"
        );

        assertThat(updated.getFirstName()).isEqualTo("Alice");
        assertThat(updated.getLastName()).isEqualTo("Smith");
        assertThat(updated.getPhone()).isEqualTo("+123456789");
        assertThat(updated.getLocation()).isEqualTo("Seattle, WA");
        assertThat(updated.getBio()).isEqualTo("Experienced software engineer");
        verify(userProfileRepository).save(profile);
    }

    @Test
    @DisplayName("updateProfessionalInfo should update professional fields and save profile")
    void updateProfessionalInfoUpdatesFieldsAndSaves() {
        User user = new User("candidate@example.com", "hash", Role.CANDIDATE);
        user.setId(6L);
        UserProfile profile = new UserProfile(user);

        when(userProfileRepository.findByUserId(6L)).thenReturn(Optional.of(profile));
        when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfile updated = userProfileService.updateProfessionalInfo(
                6L, 7, "Principal Architect", "M.S. in Software Engineering"
        );

        assertThat(updated.getYearsOfExperience()).isEqualTo(7);
        assertThat(updated.getCurrentJobTitle()).isEqualTo("Principal Architect");
        assertThat(updated.getEducation()).isEqualTo("M.S. in Software Engineering");
        verify(userProfileRepository).save(profile);
    }

    @Test
    @DisplayName("updateProfessionalInfo should reject negative years of experience with IllegalArgumentException")
    void updateProfessionalInfoRejectsNegativeYearsOfExperience() {
        assertThatThrownBy(() -> userProfileService.updateProfessionalInfo(7L, -3, "Developer", "Degree"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Years of experience must be non-negative");

        verify(userProfileRepository, never()).save(any());
    }
}
