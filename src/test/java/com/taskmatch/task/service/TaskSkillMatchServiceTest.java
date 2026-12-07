package com.taskmatch.task.service;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.EmployeeTaskMatchResponse;
import com.taskmatch.task.dto.SkillMatchStatus;
import com.taskmatch.task.dto.TaskSkillMatchDetailResponse;
import com.taskmatch.task.dto.TaskSkillMatchResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskSkillMatchServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskSkillRepository taskSkillRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private TaskAssignmentRepository taskAssignmentRepository;

    @InjectMocks
    private TaskSkillMatchService matchService;

    private Task sampleTask;
    private User sampleEmployee;
    private Skill skillJava;
    private Skill skillSpring;
    private Skill skillSql;

    @BeforeEach
    void setUp() {
        sampleTask = new Task("Backend Feature", "Implement APIs", TaskStatus.TODO, TaskPriority.HIGH, 8, LocalDate.now().plusDays(5));
        sampleTask.setId(100L);

        sampleEmployee = new User("dev@example.com", "secret123", Role.EMPLOYEE);
        sampleEmployee.setId(200L);

        skillJava = new Skill("Java");
        skillJava.setId(1L);

        skillSpring = new Skill("Spring Boot");
        skillSpring.setId(2L);

        skillSql = new Skill("PostgreSQL");
        skillSql.setId(3L);
    }

    @Nested
    @DisplayName("assessMatch Validation & Error Handling")
    class AssessMatchValidationTests {

        @Test
        @DisplayName("Should throw IllegalArgumentException when taskId is null")
        void shouldThrowWhenTaskIdNull() {
            assertThatThrownBy(() -> matchService.assessMatch(null, 200L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when employeeId is null")
        void shouldThrowWhenEmployeeIdNull() {
            assertThatThrownBy(() -> matchService.assessMatch(100L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when task does not exist")
        void shouldThrowWhenTaskNotFound() {
            when(taskRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> matchService.assessMatch(999L, 200L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 999");
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when employee does not exist")
        void shouldThrowWhenEmployeeNotFound() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> matchService.assessMatch(100L, 999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with ID: 999");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when user is not an EMPLOYEE")
        void shouldThrowWhenUserNotEmployeeRole() {
            User candidate = new User("candidate@example.com", "pw", Role.CANDIDATE);
            candidate.setId(300L);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(userRepository.findById(300L)).thenReturn(Optional.of(candidate));

            assertThatThrownBy(() -> matchService.assessMatch(100L, 300L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");
        }
    }

    @Nested
    @DisplayName("assessMatch Deterministic Scoring Logic")
    class AssessMatchScoringTests {

        @Test
        @DisplayName("Task with 0 required skills yields 100% match and fully qualified")
        void shouldReturn100PercentWhenTaskHasNoRequiredSkills() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserId(200L)).thenReturn(Collections.emptyList());

            TaskSkillMatchResponse response = matchService.assessMatch(100L, 200L);

            assertThat(response.getTaskId()).isEqualTo(100L);
            assertThat(response.getTaskTitle()).isEqualTo("Backend Feature");
            assertThat(response.getEmployeeId()).isEqualTo(200L);
            assertThat(response.getEmployeeEmail()).isEqualTo("dev@example.com");
            assertThat(response.getTotalRequiredSkills()).isEqualTo(0);
            assertThat(response.getMatchedSkillsCount()).isEqualTo(0);
            assertThat(response.getDeficientSkillsCount()).isEqualTo(0);
            assertThat(response.getMissingSkillsCount()).isEqualTo(0);
            assertThat(response.getMatchPercentage()).isEqualTo(100.0);
            assertThat(response.isFullyQualified()).isTrue();
            assertThat(response.getSkillBreakdowns()).isEmpty();
        }

        @Test
        @DisplayName("Should match 100% when employee meets or exceeds all required proficiencies")
        void shouldReturn100PercentWhenAllSkillsMatched() {
            TaskSkill reqJava = new TaskSkill(sampleTask, skillJava, 3);
            TaskSkill reqSpring = new TaskSkill(sampleTask, skillSpring, 4);

            UserSkill userJava = new UserSkill(sampleEmployee, skillJava, 4); // exceeds
            UserSkill userSpring = new UserSkill(sampleEmployee, skillSpring, 4); // meets exact

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava, reqSpring));
            when(userSkillRepository.findByUserId(200L)).thenReturn(List.of(userJava, userSpring));

            TaskSkillMatchResponse response = matchService.assessMatch(100L, 200L);

            assertThat(response.getTotalRequiredSkills()).isEqualTo(2);
            assertThat(response.getMatchedSkillsCount()).isEqualTo(2);
            assertThat(response.getDeficientSkillsCount()).isEqualTo(0);
            assertThat(response.getMissingSkillsCount()).isEqualTo(0);
            assertThat(response.getMatchPercentage()).isEqualTo(100.0);
            assertThat(response.isFullyQualified()).isTrue();

            assertThat(response.getSkillBreakdowns()).hasSize(2);
            TaskSkillMatchDetailResponse detailJava = response.getSkillBreakdowns().get(0);
            assertThat(detailJava.getSkillId()).isEqualTo(1L);
            assertThat(detailJava.getSkillName()).isEqualTo("Java");
            assertThat(detailJava.getRequiredProficiency()).isEqualTo(3);
            assertThat(detailJava.getEmployeeProficiency()).isEqualTo(4);
            assertThat(detailJava.getStatus()).isEqualTo(SkillMatchStatus.MATCHED);
            assertThat(detailJava.getProficiencyGap()).isEqualTo(0);

            TaskSkillMatchDetailResponse detailSpring = response.getSkillBreakdowns().get(1);
            assertThat(detailSpring.getSkillId()).isEqualTo(2L);
            assertThat(detailSpring.getSkillName()).isEqualTo("Spring Boot");
            assertThat(detailSpring.getRequiredProficiency()).isEqualTo(4);
            assertThat(detailSpring.getEmployeeProficiency()).isEqualTo(4);
            assertThat(detailSpring.getStatus()).isEqualTo(SkillMatchStatus.MATCHED);
            assertThat(detailSpring.getProficiencyGap()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should flag DEFICIENT and compute positive gap when employee proficiency is below requirement")
        void shouldFlagDeficientWhenProficiencyBelowRequirement() {
            TaskSkill reqJava = new TaskSkill(sampleTask, skillJava, 4);
            UserSkill userJava = new UserSkill(sampleEmployee, skillJava, 2); // gap = 2

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava));
            when(userSkillRepository.findByUserId(200L)).thenReturn(List.of(userJava));

            TaskSkillMatchResponse response = matchService.assessMatch(100L, 200L);

            assertThat(response.getTotalRequiredSkills()).isEqualTo(1);
            assertThat(response.getMatchedSkillsCount()).isEqualTo(0);
            assertThat(response.getDeficientSkillsCount()).isEqualTo(1);
            assertThat(response.getMissingSkillsCount()).isEqualTo(0);
            assertThat(response.getMatchPercentage()).isEqualTo(0.0);
            assertThat(response.isFullyQualified()).isFalse();

            TaskSkillMatchDetailResponse detail = response.getSkillBreakdowns().get(0);
            assertThat(detail.getStatus()).isEqualTo(SkillMatchStatus.DEFICIENT);
            assertThat(detail.getRequiredProficiency()).isEqualTo(4);
            assertThat(detail.getEmployeeProficiency()).isEqualTo(2);
            assertThat(detail.getProficiencyGap()).isEqualTo(2);
        }

        @Test
        @DisplayName("Should flag MISSING and set employeeProficiency null when employee lacks required skill")
        void shouldFlagMissingWhenSkillNotPossessed() {
            TaskSkill reqSql = new TaskSkill(sampleTask, skillSql, 3);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqSql));
            when(userSkillRepository.findByUserId(200L)).thenReturn(Collections.emptyList());

            TaskSkillMatchResponse response = matchService.assessMatch(100L, 200L);

            assertThat(response.getTotalRequiredSkills()).isEqualTo(1);
            assertThat(response.getMatchedSkillsCount()).isEqualTo(0);
            assertThat(response.getDeficientSkillsCount()).isEqualTo(0);
            assertThat(response.getMissingSkillsCount()).isEqualTo(1);
            assertThat(response.getMatchPercentage()).isEqualTo(0.0);
            assertThat(response.isFullyQualified()).isFalse();

            TaskSkillMatchDetailResponse detail = response.getSkillBreakdowns().get(0);
            assertThat(detail.getStatus()).isEqualTo(SkillMatchStatus.MISSING);
            assertThat(detail.getRequiredProficiency()).isEqualTo(3);
            assertThat(detail.getEmployeeProficiency()).isNull();
            assertThat(detail.getProficiencyGap()).isEqualTo(3);
        }

        @Test
        @DisplayName("Should compute mixed status with 1 MATCHED, 1 DEFICIENT, 1 MISSING and round to 33.3%")
        void shouldComputeMixedStatusWithAccurateRounding() {
            TaskSkill reqJava = new TaskSkill(sampleTask, skillJava, 3);
            TaskSkill reqSpring = new TaskSkill(sampleTask, skillSpring, 4);
            TaskSkill reqSql = new TaskSkill(sampleTask, skillSql, 3);

            UserSkill userJava = new UserSkill(sampleEmployee, skillJava, 3); // MATCHED
            UserSkill userSpring = new UserSkill(sampleEmployee, skillSpring, 2); // DEFICIENT (gap=2)
            // SQL missing

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava, reqSpring, reqSql));
            when(userSkillRepository.findByUserId(200L)).thenReturn(List.of(userJava, userSpring));

            TaskSkillMatchResponse response = matchService.assessMatch(100L, 200L);

            assertThat(response.getTotalRequiredSkills()).isEqualTo(3);
            assertThat(response.getMatchedSkillsCount()).isEqualTo(1);
            assertThat(response.getDeficientSkillsCount()).isEqualTo(1);
            assertThat(response.getMissingSkillsCount()).isEqualTo(1);
            assertThat(response.getMatchPercentage()).isEqualTo(33.3);
            assertThat(response.isFullyQualified()).isFalse();
            assertThat(response.getSkillBreakdowns()).hasSize(3);
        }

        @Test
        @DisplayName("Should round 2/3 matched to 66.7%")
        void shouldRoundTwoThirdsTo66Point7() {
            TaskSkill reqJava = new TaskSkill(sampleTask, skillJava, 3);
            TaskSkill reqSpring = new TaskSkill(sampleTask, skillSpring, 3);
            TaskSkill reqSql = new TaskSkill(sampleTask, skillSql, 3);

            UserSkill userJava = new UserSkill(sampleEmployee, skillJava, 5);
            UserSkill userSpring = new UserSkill(sampleEmployee, skillSpring, 3);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava, reqSpring, reqSql));
            when(userSkillRepository.findByUserId(200L)).thenReturn(List.of(userJava, userSpring));

            TaskSkillMatchResponse response = matchService.assessMatch(100L, 200L);

            assertThat(response.getMatchPercentage()).isEqualTo(66.7);
            assertThat(response.isFullyQualified()).isFalse();
        }
    }

    @Nested
    @DisplayName("findMatchingEmployees Ranking & Filtering")
    class FindMatchingEmployeesTests {

        private User emp1;
        private User emp2;
        private User emp3;

        @BeforeEach
        void initEmployees() {
            emp1 = new User("emp1@example.com", "pw", Role.EMPLOYEE);
            emp1.setId(101L);

            emp2 = new User("emp2@example.com", "pw", Role.EMPLOYEE);
            emp2.setId(102L);

            emp3 = new User("emp3@example.com", "pw", Role.EMPLOYEE);
            emp3.setId(103L);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException if taskId is null")
        void shouldThrowWhenTaskIdNullInRanking() {
            assertThatThrownBy(() -> matchService.findMatchingEmployees(null, null, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException if minMatchPercentage is outside 0.0-100.0")
        void shouldThrowWhenMinMatchPercentageInvalid() {
            assertThatThrownBy(() -> matchService.findMatchingEmployees(100L, -5.0, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Minimum match percentage must be between 0.0 and 100.0");

            assertThatThrownBy(() -> matchService.findMatchingEmployees(100L, 105.0, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Minimum match percentage must be between 0.0 and 100.0");
        }

        @Test
        @DisplayName("Should return empty list when no employees exist")
        void shouldReturnEmptyWhenNoEmployeesExist() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(Collections.emptyList());
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(Collections.emptyList());

            List<TaskSkillMatchResponse> result = matchService.findMatchingEmployees(100L, null, null);

            assertThat(result).isEmpty();
            verify(userSkillRepository, never()).findByUserIdIn(any());
        }

        @Test
        @DisplayName("Should rank candidates deterministically by percentage DESC, matchedCount DESC, employeeId ASC")
        void shouldRankCandidatesDeterministically() {
            TaskSkill reqJava = new TaskSkill(sampleTask, skillJava, 3);
            TaskSkill reqSpring = new TaskSkill(sampleTask, skillSpring, 3);

            // emp1: 2/2 matched (100.0%)
            UserSkill emp1Java = new UserSkill(emp1, skillJava, 4);
            UserSkill emp1Spring = new UserSkill(emp1, skillSpring, 3);

            // emp2: 1/2 matched (50.0%)
            UserSkill emp2Java = new UserSkill(emp2, skillJava, 3);

            // emp3: 0/2 matched (0.0%)
            UserSkill emp3Spring = new UserSkill(emp3, skillSpring, 1); // deficient

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava, reqSpring));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp3, emp1, emp2));
            when(userSkillRepository.findByUserIdIn(List.of(103L, 101L, 102L)))
                    .thenReturn(List.of(emp1Java, emp1Spring, emp2Java, emp3Spring));

            List<TaskSkillMatchResponse> results = matchService.findMatchingEmployees(100L, null, null);

            assertThat(results).hasSize(3);
            assertThat(results.get(0).getEmployeeId()).isEqualTo(101L);
            assertThat(results.get(0).getMatchPercentage()).isEqualTo(100.0);
            assertThat(results.get(1).getEmployeeId()).isEqualTo(102L);
            assertThat(results.get(1).getMatchPercentage()).isEqualTo(50.0);
            assertThat(results.get(2).getEmployeeId()).isEqualTo(103L);
            assertThat(results.get(2).getMatchPercentage()).isEqualTo(0.0);
        }

        @Test
        @DisplayName("Should filter candidates by fullyQualifiedOnly")
        void shouldFilterByFullyQualifiedOnly() {
            TaskSkill reqJava = new TaskSkill(sampleTask, skillJava, 3);

            UserSkill emp1Java = new UserSkill(emp1, skillJava, 4); // fully qualified
            UserSkill emp2Java = new UserSkill(emp2, skillJava, 2); // deficient

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp1, emp2));
            when(userSkillRepository.findByUserIdIn(List.of(101L, 102L)))
                    .thenReturn(List.of(emp1Java, emp2Java));

            List<TaskSkillMatchResponse> results = matchService.findMatchingEmployees(100L, null, true);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getEmployeeId()).isEqualTo(101L);
            assertThat(results.get(0).isFullyQualified()).isTrue();
        }

        @Test
        @DisplayName("Should filter candidates by minMatchPercentage")
        void shouldFilterByMinMatchPercentage() {
            TaskSkill reqJava = new TaskSkill(sampleTask, skillJava, 3);
            TaskSkill reqSpring = new TaskSkill(sampleTask, skillSpring, 3);

            UserSkill emp1Java = new UserSkill(emp1, skillJava, 4);
            UserSkill emp1Spring = new UserSkill(emp1, skillSpring, 3); // 100%

            UserSkill emp2Java = new UserSkill(emp2, skillJava, 3); // 50%

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskSkillRepository.findByTaskId(100L)).thenReturn(List.of(reqJava, reqSpring));
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp1, emp2, emp3));
            when(userSkillRepository.findByUserIdIn(List.of(101L, 102L, 103L)))
                    .thenReturn(List.of(emp1Java, emp1Spring, emp2Java));

            List<TaskSkillMatchResponse> results = matchService.findMatchingEmployees(100L, 60.0, false);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getEmployeeId()).isEqualTo(101L);
        }
    }

    @Nested
    @DisplayName("findMatchingTasksForEmployee Tests")
    class FindMatchingTasksForEmployeeTests {

        private Task task1;
        private Task task2;
        private Task task3;

        @BeforeEach
        void initTasks() {
            task1 = new Task("Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.CRITICAL, 8, LocalDate.now().plusDays(2));
            task1.setId(501L);

            task2 = new Task("Task 2", "Desc 2", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 4, LocalDate.now().plusDays(5));
            task2.setId(502L);

            task3 = new Task("Task 3", "Desc 3", TaskStatus.TODO, TaskPriority.MEDIUM, 6, LocalDate.now().plusDays(1));
            task3.setId(503L);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException if employeeId is null")
        void shouldThrowWhenEmployeeIdNull() {
            assertThatThrownBy(() -> matchService.findMatchingTasksForEmployee(null, null, null, null, null, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException if minMatchPercentage is outside 0.0-100.0")
        void shouldThrowWhenMinMatchPercentageInvalid() {
            assertThatThrownBy(() -> matchService.findMatchingTasksForEmployee(200L, null, null, null, -1.0, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Minimum match percentage must be between 0.0 and 100.0");

            assertThatThrownBy(() -> matchService.findMatchingTasksForEmployee(200L, null, null, null, 101.0, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Minimum match percentage must be between 0.0 and 100.0");
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException if employee does not exist")
        void shouldThrowWhenEmployeeNotFound() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> matchService.findMatchingTasksForEmployee(999L, null, null, null, null, null))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with ID: 999");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException if user is not an EMPLOYEE")
        void shouldThrowWhenUserNotEmployeeRole() {
            User candidate = new User("cand@example.com", "pw", Role.CANDIDATE);
            candidate.setId(300L);
            when(userRepository.findById(300L)).thenReturn(Optional.of(candidate));

            assertThatThrownBy(() -> matchService.findMatchingTasksForEmployee(300L, null, null, null, null, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");
        }

        @Test
        @DisplayName("Should return empty list when no candidate tasks match status")
        void shouldReturnEmptyWhenNoCandidateTasks() {
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(taskRepository.findByStatusIn(List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS))).thenReturn(Collections.emptyList());

            List<EmployeeTaskMatchResponse> results = matchService.findMatchingTasksForEmployee(200L, null, null, null, null, null);

            assertThat(results).isEmpty();
        }

        @Test
        @DisplayName("Should default to open/backlog tasks (TODO and IN_PROGRESS)")
        void shouldDefaultToOpenTasks() {
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(taskRepository.findByStatusIn(List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS))).thenReturn(List.of(task1, task2));
            when(taskAssignmentRepository.findByTaskIdIn(List.of(501L, 502L))).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserId(200L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskIdInWithSkill(List.of(501L, 502L))).thenReturn(Collections.emptyList());

            List<EmployeeTaskMatchResponse> results = matchService.findMatchingTasksForEmployee(200L, null, null, null, null, null);

            assertThat(results).hasSize(2);
            assertThat(results).extracting(EmployeeTaskMatchResponse::getTaskId).containsExactly(501L, 502L);
        }

        @Test
        @DisplayName("Should filter tasks by specific status when provided")
        void shouldFilterBySpecificStatus() {
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(taskRepository.findByStatus(TaskStatus.TODO)).thenReturn(List.of(task1, task3));
            when(taskAssignmentRepository.findByTaskIdIn(List.of(501L, 503L))).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserId(200L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskIdInWithSkill(List.of(501L, 503L))).thenReturn(Collections.emptyList());

            List<EmployeeTaskMatchResponse> results = matchService.findMatchingTasksForEmployee(200L, TaskStatus.TODO, null, null, null, null);

            assertThat(results).hasSize(2);
            assertThat(results).extracting(EmployeeTaskMatchResponse::getTaskId).containsExactly(501L, 503L);
        }

        @Test
        @DisplayName("Should filter tasks by priority when provided")
        void shouldFilterByPriority() {
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(taskRepository.findByStatusIn(List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS))).thenReturn(List.of(task1, task3, task2));
            when(taskAssignmentRepository.findByTaskIdIn(List.of(501L))).thenReturn(Collections.emptyList());
            when(userSkillRepository.findByUserId(200L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskIdInWithSkill(List.of(501L))).thenReturn(Collections.emptyList());

            List<EmployeeTaskMatchResponse> results = matchService.findMatchingTasksForEmployee(200L, null, TaskPriority.CRITICAL, null, null, null);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getTaskId()).isEqualTo(501L);
        }

        @Test
        @DisplayName("Should filter tasks by unassignedOnly=true")
        void shouldFilterByUnassignedOnly() {
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(taskRepository.findByStatusIn(List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS))).thenReturn(List.of(task1, task3));

            // task1 is assigned, task3 is unassigned
            TaskAssignment assignment = new TaskAssignment(task1, sampleEmployee);
            when(taskAssignmentRepository.findByTaskIdIn(List.of(501L, 503L))).thenReturn(List.of(assignment));
            when(userSkillRepository.findByUserId(200L)).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskIdInWithSkill(List.of(503L))).thenReturn(Collections.emptyList());

            List<EmployeeTaskMatchResponse> results = matchService.findMatchingTasksForEmployee(200L, null, null, true, null, null);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getTaskId()).isEqualTo(503L);
            assertThat(results.get(0).isAssigned()).isFalse();
        }

        @Test
        @DisplayName("Should sort tasks deterministically: matchPercentage DESC, priority DESC, dueDate ASC, taskId ASC")
        void shouldSortTasksDeterministically() {
            // Employee has Java 4
            UserSkill empJava = new UserSkill(sampleEmployee, skillJava, 4);
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(userSkillRepository.findByUserId(200L)).thenReturn(List.of(empJava));

            // task1: CRITICAL, requires Java 3 -> 100% match
            TaskSkill ts1 = new TaskSkill(task1, skillJava, 3);

            // task2: HIGH, requires Java 3 and Spring Boot 3 -> 50% match (lacks Spring Boot)
            TaskSkill ts2A = new TaskSkill(task2, skillJava, 3);
            TaskSkill ts2B = new TaskSkill(task2, skillSpring, 3);

            // task3: MEDIUM, requires Java 3 -> 100% match, due sooner than task1
            TaskSkill ts3 = new TaskSkill(task3, skillJava, 3);

            when(taskRepository.findByStatusIn(List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS))).thenReturn(List.of(task1, task3, task2));
            when(taskAssignmentRepository.findByTaskIdIn(List.of(501L, 503L, 502L))).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskIdInWithSkill(List.of(501L, 503L, 502L))).thenReturn(List.of(ts1, ts2A, ts2B, ts3));

            List<EmployeeTaskMatchResponse> results = matchService.findMatchingTasksForEmployee(200L, null, null, false, null, null);

            assertThat(results).hasSize(3);
            // 100% matches come first. Between task1 (CRITICAL) and task3 (MEDIUM), CRITICAL comes first.
            assertThat(results.get(0).getTaskId()).isEqualTo(501L);
            assertThat(results.get(0).getMatchPercentage()).isEqualTo(100.0);

            assertThat(results.get(1).getTaskId()).isEqualTo(503L);
            assertThat(results.get(1).getMatchPercentage()).isEqualTo(100.0);

            // 50% match comes last
            assertThat(results.get(2).getTaskId()).isEqualTo(502L);
            assertThat(results.get(2).getMatchPercentage()).isEqualTo(50.0);
        }

        @Test
        @DisplayName("Should filter by fullyQualifiedOnly and minMatchPercentage")
        void shouldFilterByFullyQualifiedAndMinPercentage() {
            UserSkill empJava = new UserSkill(sampleEmployee, skillJava, 4);
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(userSkillRepository.findByUserId(200L)).thenReturn(List.of(empJava));

            TaskSkill ts1 = new TaskSkill(task1, skillJava, 3); // 100%
            TaskSkill ts2A = new TaskSkill(task2, skillJava, 3);
            TaskSkill ts2B = new TaskSkill(task2, skillSpring, 3); // 50%

            when(taskRepository.findByStatusIn(List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS))).thenReturn(List.of(task1, task2));
            when(taskAssignmentRepository.findByTaskIdIn(List.of(501L, 502L))).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskIdInWithSkill(List.of(501L, 502L))).thenReturn(List.of(ts1, ts2A, ts2B));

            // fullyQualifiedOnly filter
            List<EmployeeTaskMatchResponse> fullyQualified = matchService.findMatchingTasksForEmployee(200L, null, null, false, null, true);
            assertThat(fullyQualified).hasSize(1);
            assertThat(fullyQualified.get(0).getTaskId()).isEqualTo(501L);

            // minMatchPercentage filter
            List<EmployeeTaskMatchResponse> highMatch = matchService.findMatchingTasksForEmployee(200L, null, null, false, 75.0, false);
            assertThat(highMatch).hasSize(1);
            assertThat(highMatch.get(0).getTaskId()).isEqualTo(501L);
        }

        @Test
        @DisplayName("Should populate all task details and skill breakdown fields in EmployeeTaskMatchResponse")
        void shouldPopulateTaskDetailsAndSkillBreakdowns() {
            UserSkill empJava = new UserSkill(sampleEmployee, skillJava, 2); // DEFICIENT (req 3, emp 2, gap 1)
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(userSkillRepository.findByUserId(200L)).thenReturn(List.of(empJava));

            TaskSkill ts1 = new TaskSkill(task1, skillJava, 3);

            when(taskRepository.findByStatusIn(List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS))).thenReturn(List.of(task1));
            when(taskAssignmentRepository.findByTaskIdIn(List.of(501L))).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskIdInWithSkill(List.of(501L))).thenReturn(List.of(ts1));

            List<EmployeeTaskMatchResponse> results = matchService.findMatchingTasksForEmployee(200L, null, null, false, null, false);

            assertThat(results).hasSize(1);
            EmployeeTaskMatchResponse match = results.get(0);
            assertThat(match.getTaskId()).isEqualTo(501L);
            assertThat(match.getTaskTitle()).isEqualTo("Task 1");
            assertThat(match.getTaskDescription()).isEqualTo("Desc 1");
            assertThat(match.getStatus()).isEqualTo(TaskStatus.TODO);
            assertThat(match.getPriority()).isEqualTo(TaskPriority.CRITICAL);
            assertThat(match.getEstimatedHours()).isEqualTo(8);
            assertThat(match.isAssigned()).isFalse();
            assertThat(match.getEmployeeId()).isEqualTo(200L);
            assertThat(match.getEmployeeEmail()).isEqualTo("dev@example.com");
            assertThat(match.getTotalRequiredSkills()).isEqualTo(1);
            assertThat(match.getMatchedSkillsCount()).isEqualTo(0);
            assertThat(match.getDeficientSkillsCount()).isEqualTo(1);
            assertThat(match.getMissingSkillsCount()).isEqualTo(0);
            assertThat(match.getMatchPercentage()).isEqualTo(0.0);
            assertThat(match.isFullyQualified()).isFalse();
            assertThat(match.getSkillBreakdowns()).hasSize(1);
            assertThat(match.getSkillBreakdowns().get(0).getStatus()).isEqualTo(SkillMatchStatus.DEFICIENT);
            assertThat(match.getSkillBreakdowns().get(0).getProficiencyGap()).isEqualTo(1);
        }

        @Test
        @DisplayName("Should scope candidate tasks by managerId when managerId is provided (status null)")
        void shouldScopeCandidateTasksByManagerIdWhenProvided() {
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(userSkillRepository.findByUserId(200L)).thenReturn(Collections.emptyList());

            Long managerId = 99L;
            when(taskRepository.findByProjectManagerIdAndStatusIn(managerId, List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS))).thenReturn(List.of(task1));
            when(taskAssignmentRepository.findByTaskIdIn(List.of(501L))).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskIdInWithSkill(List.of(501L))).thenReturn(Collections.emptyList());

            List<EmployeeTaskMatchResponse> results = matchService.findMatchingTasksForEmployee(
                    200L, managerId, null, null, false, null, false
            );

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getTaskId()).isEqualTo(501L);
            verify(taskRepository, never()).findByStatus(any());
            verify(taskRepository, never()).findByStatusIn(any());
            verify(taskRepository).findByProjectManagerIdAndStatusIn(managerId, List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS));
        }

        @Test
        @DisplayName("Should scope candidate tasks by managerId and specific status when both provided")
        void shouldScopeCandidateTasksByManagerIdAndStatusWhenBothProvided() {
            when(userRepository.findById(200L)).thenReturn(Optional.of(sampleEmployee));
            when(userSkillRepository.findByUserId(200L)).thenReturn(Collections.emptyList());

            Long managerId = 99L;
            when(taskRepository.findByProjectManagerIdAndStatus(managerId, TaskStatus.IN_PROGRESS)).thenReturn(List.of(task2));
            when(taskAssignmentRepository.findByTaskIdIn(List.of(502L))).thenReturn(Collections.emptyList());
            when(taskSkillRepository.findByTaskIdInWithSkill(List.of(502L))).thenReturn(Collections.emptyList());

            List<EmployeeTaskMatchResponse> results = matchService.findMatchingTasksForEmployee(
                    200L, managerId, TaskStatus.IN_PROGRESS, null, false, null, false
            );

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getTaskId()).isEqualTo(502L);
            verify(taskRepository, never()).findByStatus(any());
            verify(taskRepository, never()).findByStatusIn(any());
            verify(taskRepository).findByProjectManagerIdAndStatus(managerId, TaskStatus.IN_PROGRESS);
        }
    }
}
