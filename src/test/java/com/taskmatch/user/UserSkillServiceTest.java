package com.taskmatch.user;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserSkillServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @InjectMocks
    private UserSkillService userSkillService;

    @Test
    @DisplayName("addSkill should succeed for valid user, skill, and proficiency")
    void addSkillSucceedsForValidInput() {
        User user = new User("dev@example.com", "hash", Role.EMPLOYEE);
        user.setId(1L);
        Skill skill = new Skill("Java");
        skill.setId(10L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(skillRepository.findById(10L)).thenReturn(Optional.of(skill));
        when(userSkillRepository.existsByUserIdAndSkillId(1L, 10L)).thenReturn(false);
        when(userSkillRepository.save(any(UserSkill.class))).thenAnswer(inv -> inv.getArgument(0));

        UserSkill result = userSkillService.addSkill(1L, 10L, 4);

        assertThat(result).isNotNull();
        assertThat(result.getUser()).isEqualTo(user);
        assertThat(result.getSkill()).isEqualTo(skill);
        assertThat(result.getProficiency()).isEqualTo(4);
        verify(userSkillRepository).save(any(UserSkill.class));
    }

    @Test
    @DisplayName("addSkill should throw ResourceNotFoundException when user does not exist")
    void addSkillFailsWhenUserNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userSkillService.addSkill(99L, 10L, 3))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found with ID: 99");

        verify(userSkillRepository, never()).save(any());
    }

    @Test
    @DisplayName("addSkill should throw ResourceNotFoundException when skill does not exist")
    void addSkillFailsWhenSkillNotFound() {
        User user = new User("dev@example.com", "hash", Role.EMPLOYEE);
        user.setId(1L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(skillRepository.findById(88L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userSkillService.addSkill(1L, 88L, 3))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Skill not found with ID: 88");

        verify(userSkillRepository, never()).save(any());
    }

    @Test
    @DisplayName("addSkill should throw IllegalStateException on duplicate user-skill association")
    void addSkillRejectsDuplicateAssociation() {
        User user = new User("dev@example.com", "hash", Role.EMPLOYEE);
        user.setId(1L);
        Skill skill = new Skill("Java");
        skill.setId(10L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(skillRepository.findById(10L)).thenReturn(Optional.of(skill));
        when(userSkillRepository.existsByUserIdAndSkillId(1L, 10L)).thenReturn(true);

        assertThatThrownBy(() -> userSkillService.addSkill(1L, 10L, 4))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("User already has skill with ID: 10");

        verify(userSkillRepository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6, -1, 10})
    @DisplayName("addSkill should reject invalid proficiency with IllegalArgumentException")
    void addSkillRejectsInvalidProficiency(int invalidProficiency) {
        assertThatThrownBy(() -> userSkillService.addSkill(1L, 10L, invalidProficiency))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Proficiency must be between 1 and 5");

        verify(userRepository, never()).findById(any());
        verify(userSkillRepository, never()).save(any());
    }

    @Test
    @DisplayName("addSkill should reject null proficiency with IllegalArgumentException")
    void addSkillRejectsNullProficiency() {
        assertThatThrownBy(() -> userSkillService.addSkill(1L, 10L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Proficiency must be between 1 and 5");
    }

    @Test
    @DisplayName("getUserSkills should return skills when user exists")
    void getUserSkillsReturnsSkillsWhenUserExists() {
        User user = new User("dev@example.com", "hash", Role.EMPLOYEE);
        user.setId(2L);
        Skill skill1 = new Skill("Java");
        Skill skill2 = new Skill("SQL");

        UserSkill us1 = new UserSkill(user, skill1, 4);
        UserSkill us2 = new UserSkill(user, skill2, 5);

        when(userRepository.existsById(2L)).thenReturn(true);
        when(userSkillRepository.findByUserId(2L)).thenReturn(List.of(us1, us2));

        List<UserSkill> skills = userSkillService.getUserSkills(2L);

        assertThat(skills).hasSize(2).containsExactly(us1, us2);
    }

    @Test
    @DisplayName("getUserSkills should throw ResourceNotFoundException when user does not exist")
    void getUserSkillsThrowsResourceNotFoundExceptionWhenUserAbsent() {
        when(userRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> userSkillService.getUserSkills(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found with ID: 999");
    }

    @Test
    @DisplayName("getUserSkill should return association when present")
    void getUserSkillReturnsAssociation() {
        User user = new User("dev@example.com", "hash", Role.EMPLOYEE);
        Skill skill = new Skill("Spring Boot");
        UserSkill userSkill = new UserSkill(user, skill, 5);

        when(userSkillRepository.findByUserIdAndSkillId(3L, 20L)).thenReturn(Optional.of(userSkill));

        UserSkill result = userSkillService.getUserSkill(3L, 20L);

        assertThat(result).isNotNull();
        assertThat(result.getProficiency()).isEqualTo(5);
    }

    @Test
    @DisplayName("getUserSkill should throw ResourceNotFoundException when association absent")
    void getUserSkillThrowsResourceNotFoundExceptionWhenAbsent() {
        when(userSkillRepository.findByUserIdAndSkillId(3L, 25L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userSkillService.getUserSkill(3L, 25L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User skill not found for user ID: 3 and skill ID: 25");
    }

    @Test
    @DisplayName("updateSkillProficiency should update and save UserSkill for valid proficiency")
    void updateSkillProficiencySucceedsForValidProficiency() {
        User user = new User("dev@example.com", "hash", Role.EMPLOYEE);
        Skill skill = new Skill("Docker");
        UserSkill userSkill = new UserSkill(user, skill, 2);

        when(userSkillRepository.findByUserIdAndSkillId(4L, 30L)).thenReturn(Optional.of(userSkill));
        when(userSkillRepository.save(any(UserSkill.class))).thenAnswer(inv -> inv.getArgument(0));

        UserSkill updated = userSkillService.updateSkillProficiency(4L, 30L, 5);

        assertThat(updated.getProficiency()).isEqualTo(5);
        verify(userSkillRepository).save(userSkill);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6, -1, 10})
    @DisplayName("updateSkillProficiency should reject invalid proficiency with IllegalArgumentException")
    void updateSkillProficiencyRejectsInvalidProficiency(int invalidProficiency) {
        assertThatThrownBy(() -> userSkillService.updateSkillProficiency(4L, 30L, invalidProficiency))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Proficiency must be between 1 and 5");

        verify(userSkillRepository, never()).save(any());
    }

    @Test
    @DisplayName("removeSkill should delete association when present")
    void removeSkillDeletesAssociation() {
        User user = new User("dev@example.com", "hash", Role.EMPLOYEE);
        Skill skill = new Skill("Kubernetes");
        UserSkill userSkill = new UserSkill(user, skill, 3);

        when(userSkillRepository.findByUserIdAndSkillId(5L, 40L)).thenReturn(Optional.of(userSkill));

        userSkillService.removeSkill(5L, 40L);

        verify(userSkillRepository).delete(userSkill);
    }

    @Test
    @DisplayName("removeSkill should throw ResourceNotFoundException when association absent")
    void removeSkillThrowsResourceNotFoundExceptionWhenAbsent() {
        when(userSkillRepository.findByUserIdAndSkillId(5L, 99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userSkillService.removeSkill(5L, 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User skill not found for user ID: 5 and skill ID: 99");

        verify(userSkillRepository, never()).delete(any());
    }
}
