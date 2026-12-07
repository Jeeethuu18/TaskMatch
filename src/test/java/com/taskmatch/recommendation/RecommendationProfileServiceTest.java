package com.taskmatch.recommendation;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationProfileServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private TaskAssignmentRepository taskAssignmentRepository;

    private RecommendationProfileService profileService;

    @BeforeEach
    void setUp() {
        profileService = new RecommendationProfileService(
                userRepository,
                userProfileRepository,
                userSkillRepository,
                taskAssignmentRepository
        );
    }

    @Test
    @DisplayName("getCandidateProfile successfully aggregates candidate profile and skills")
    void getCandidateProfileSuccess() {
        User candidate = new User("cand@example.com", "pass", Role.CANDIDATE);
        candidate.setId(10L);

        UserProfile up = new UserProfile(candidate);
        up.updateBasicInfo("Alice", "Candidate", "12345", "Berlin", "Senior Engineer");
        up.updateProfessionalInfo(5, "Java Lead", "M.S. CS");

        Skill skillJava = new Skill("Java");
        UserSkill userSkill = new UserSkill(candidate, skillJava, 5);

        when(userRepository.findById(10L)).thenReturn(Optional.of(candidate));
        when(userProfileRepository.findByUserId(10L)).thenReturn(Optional.of(up));
        when(userSkillRepository.findByUserId(10L)).thenReturn(List.of(userSkill));

        RecommendationProfile profile = profileService.getCandidateProfile(10L);

        assertThat(profile.getUserId()).isEqualTo(10L);
        assertThat(profile.getEmail()).isEqualTo("cand@example.com");
        assertThat(profile.getRole()).isEqualTo(Role.CANDIDATE);
        assertThat(profile.getFullName()).isEqualTo("Alice Candidate");
        assertThat(profile.getCurrentJobTitle()).isEqualTo("Java Lead");
        assertThat(profile.getYearsOfExperience()).isEqualTo(5);
        assertThat(profile.getSkills()).containsEntry("Java", 5);
        assertThat(profile.getActiveTasksCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("getCandidateProfile throws ResourceNotFoundException when user does not exist")
    void getCandidateProfileNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.getCandidateProfile(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Candidate not found with ID: 99");
    }

    @Test
    @DisplayName("getCandidateProfile throws IllegalArgumentException when user is not a CANDIDATE")
    void getCandidateProfileWrongRole() {
        User emp = new User("emp@example.com", "pass", Role.EMPLOYEE);
        emp.setId(11L);
        when(userRepository.findById(11L)).thenReturn(Optional.of(emp));

        assertThatThrownBy(() -> profileService.getCandidateProfile(11L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("User with ID 11 does not have CANDIDATE role");
    }

    @Test
    @DisplayName("getCandidateProfile throws IllegalArgumentException when candidateId is null")
    void getCandidateProfileNullId() {
        assertThatThrownBy(() -> profileService.getCandidateProfile(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Candidate ID must not be null");
    }

    @Test
    @DisplayName("getEmployeeProfile successfully aggregates employee profile, skills, and task workload")
    void getEmployeeProfileSuccess() {
        User employee = new User("emp@example.com", "pass", Role.EMPLOYEE);
        employee.setId(20L);

        UserProfile up = new UserProfile(employee);
        up.updateBasicInfo("Bob", "Employee", "54321", "London", "Dev");
        up.updateProfessionalInfo(3, "Software Engineer", "B.S.");

        Skill skillSql = new Skill("SQL");
        UserSkill userSkill = new UserSkill(employee, skillSql, 4);

        Task activeTask1 = new Task("Task 1", "Desc 1", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 10, null);
        Task activeTask2 = new Task("Task 2", "Desc 2", TaskStatus.TODO, TaskPriority.MEDIUM, 15, null);
        Task completedTask = new Task("Task 3", "Desc 3", TaskStatus.COMPLETED, TaskPriority.LOW, 8, null);

        TaskAssignment ta1 = new TaskAssignment(activeTask1, employee);
        TaskAssignment ta2 = new TaskAssignment(activeTask2, employee);
        TaskAssignment ta3 = new TaskAssignment(completedTask, employee);

        when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
        when(userProfileRepository.findByUserId(20L)).thenReturn(Optional.of(up));
        when(userSkillRepository.findByUserId(20L)).thenReturn(List.of(userSkill));
        when(taskAssignmentRepository.findByEmployeeId(20L)).thenReturn(List.of(ta1, ta2, ta3));

        RecommendationProfile profile = profileService.getEmployeeProfile(20L);

        assertThat(profile.getUserId()).isEqualTo(20L);
        assertThat(profile.getEmail()).isEqualTo("emp@example.com");
        assertThat(profile.getRole()).isEqualTo(Role.EMPLOYEE);
        assertThat(profile.getFullName()).isEqualTo("Bob Employee");
        assertThat(profile.getSkills()).containsEntry("SQL", 4);
        assertThat(profile.getActiveTasksCount()).isEqualTo(2);
        assertThat(profile.getActiveEstimatedHours()).isEqualTo(25);
    }

    @Test
    @DisplayName("getEmployeeProfile throws IllegalArgumentException when user is not an EMPLOYEE")
    void getEmployeeProfileWrongRole() {
        User cand = new User("cand@example.com", "pass", Role.CANDIDATE);
        cand.setId(30L);
        when(userRepository.findById(30L)).thenReturn(Optional.of(cand));

        assertThatThrownBy(() -> profileService.getEmployeeProfile(30L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("User with ID 30 does not have EMPLOYEE role");
    }

    @Test
    @DisplayName("getAllCandidateProfiles retrieves all candidates in bulk without N+1 queries")
    void getAllCandidateProfiles() {
        User c1 = new User("c1@example.com", "pass", Role.CANDIDATE);
        c1.setId(1L);
        User c2 = new User("c2@example.com", "pass", Role.CANDIDATE);
        c2.setId(2L);

        UserProfile p1 = new UserProfile(c1);
        p1.updateBasicInfo("Alice", "One", null, "Berlin", "Bio");
        p1.updateProfessionalInfo(4, "Backend Dev", "B.S.");

        UserSkill s1 = new UserSkill(c1, new Skill("Java"), 5);

        when(userRepository.findByRole(Role.CANDIDATE)).thenReturn(List.of(c1, c2));
        when(userProfileRepository.findByUserIdIn(List.of(1L, 2L))).thenReturn(List.of(p1));
        when(userSkillRepository.findByUserIdInWithSkill(List.of(1L, 2L))).thenReturn(List.of(s1));

        List<RecommendationProfile> candidates = profileService.getAllCandidateProfiles();

        assertThat(candidates).hasSize(2);
        assertThat(candidates.get(0).getEmail()).isEqualTo("c1@example.com");
        assertThat(candidates.get(0).getYearsOfExperience()).isEqualTo(4);
        assertThat(candidates.get(0).getSkills()).containsEntry("Java", 5);
        assertThat(candidates.get(1).getEmail()).isEqualTo("c2@example.com");
        assertThat(candidates.get(1).getYearsOfExperience()).isNull();
        assertThat(candidates.get(1).getSkills()).isEmpty();

        verify(userProfileRepository).findByUserIdIn(List.of(1L, 2L));
        verify(userSkillRepository).findByUserIdInWithSkill(List.of(1L, 2L));
        verify(userProfileRepository, never()).findByUserId(any());
        verify(userSkillRepository, never()).findByUserId(any());
        verify(taskAssignmentRepository, never()).findByEmployeeIdInWithTask(anyCollection());
    }

    @Test
    @DisplayName("getAllCandidateProfiles returns empty list without querying profiles or skills when no candidates exist")
    void getAllCandidateProfilesEmpty() {
        when(userRepository.findByRole(Role.CANDIDATE)).thenReturn(List.of());

        List<RecommendationProfile> candidates = profileService.getAllCandidateProfiles();

        assertThat(candidates).isEmpty();
        verify(userProfileRepository, never()).findByUserIdIn(anyCollection());
        verify(userSkillRepository, never()).findByUserIdInWithSkill(anyCollection());
    }

    @Test
    @DisplayName("getAllEmployeeProfiles retrieves all employees and workloads in bulk without N+1 queries")
    void getAllEmployeeProfiles() {
        User e1 = new User("e1@example.com", "pass", Role.EMPLOYEE);
        e1.setId(101L);

        Task t1 = new Task("Active Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 12, null);
        TaskAssignment ta1 = new TaskAssignment(t1, e1);

        when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(e1));
        when(userProfileRepository.findByUserIdIn(List.of(101L))).thenReturn(List.of());
        when(userSkillRepository.findByUserIdInWithSkill(List.of(101L))).thenReturn(List.of());
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(101L))).thenReturn(List.of(ta1));

        List<RecommendationProfile> employees = profileService.getAllEmployeeProfiles();

        assertThat(employees).hasSize(1);
        assertThat(employees.get(0).getEmail()).isEqualTo("e1@example.com");
        assertThat(employees.get(0).getActiveTasksCount()).isEqualTo(1);
        assertThat(employees.get(0).getActiveEstimatedHours()).isEqualTo(12);

        verify(userProfileRepository).findByUserIdIn(List.of(101L));
        verify(userSkillRepository).findByUserIdInWithSkill(List.of(101L));
        verify(taskAssignmentRepository).findByEmployeeIdInWithTask(List.of(101L));
        verify(userProfileRepository, never()).findByUserId(any());
        verify(userSkillRepository, never()).findByUserId(any());
        verify(taskAssignmentRepository, never()).findByEmployeeId(any());
    }
}
