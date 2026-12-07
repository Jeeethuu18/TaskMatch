package com.taskmatch.task.service;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.AssignmentSuitabilityStatus;
import com.taskmatch.task.dto.CurrentAssigneeReliefDto;
import com.taskmatch.task.dto.ReassignmentCandidateDto;
import com.taskmatch.task.dto.TaskOffloadRecommendationDto;
import com.taskmatch.task.dto.TaskReassignmentSuitabilityResponse;
import com.taskmatch.task.dto.WorkloadRebalanceRecommendationResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class TaskRebalanceServiceTest {

    @Autowired
    private TaskRebalanceService rebalanceService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskSkillRepository taskSkillRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User employee1;
    private User employee2;
    private User employee3;
    private User manager;
    private Skill javaSkill;
    private Skill springSkill;
    private Task targetTask;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskSkillRepository.deleteAll();
        userSkillRepository.deleteAll();
        taskRepository.deleteAll();
        skillRepository.deleteAll();
        skillRepository.flush();
        userRepository.deleteAll();

        employee1 = userRepository.save(new User("emp1@test.com", passwordEncoder.encode("password"), Role.EMPLOYEE));
        employee2 = userRepository.save(new User("emp2@test.com", passwordEncoder.encode("password"), Role.EMPLOYEE));
        employee3 = userRepository.save(new User("emp3@test.com", passwordEncoder.encode("password"), Role.EMPLOYEE));
        manager = userRepository.save(new User("mgr@test.com", passwordEncoder.encode("password"), Role.MANAGER));

        javaSkill = skillRepository.save(new Skill("Java"));
        springSkill = skillRepository.save(new Skill("Spring"));

        targetTask = new Task("Backend Microservice", "Develop service", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().plusDays(5));
        targetTask = taskRepository.save(targetTask);
    }

    @Nested
    @DisplayName("Task Reassignment Candidate Evaluation Tests")
    class TaskReassignmentTests {

        @Test
        @DisplayName("Should throw ResourceNotFoundException when task not found")
        void shouldThrowWhenTaskNotFound() {
            assertThatThrownBy(() -> rebalanceService.assessTaskReassignment(99999L, 40, false, false, null))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 99999");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when task is inactive (COMPLETED)")
        void shouldThrowWhenTaskIsCompleted() {
            targetTask.setStatus(TaskStatus.COMPLETED);
            taskRepository.save(targetTask);

            assertThatThrownBy(() -> rebalanceService.assessTaskReassignment(targetTask.getId(), 40, false, false, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Only active tasks");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when task is inactive (CANCELLED)")
        void shouldThrowWhenTaskIsCancelled() {
            targetTask.setStatus(TaskStatus.CANCELLED);
            taskRepository.save(targetTask);

            assertThatThrownBy(() -> rebalanceService.assessTaskReassignment(targetTask.getId(), 40, false, false, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Only active tasks");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException for null task ID")
        void shouldThrowForNullTaskId() {
            assertThatThrownBy(() -> rebalanceService.assessTaskReassignment(null, 40, false, false, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException for negative capacity threshold")
        void shouldThrowForNegativeCapacityThreshold() {
            assertThatThrownBy(() -> rebalanceService.assessTaskReassignment(targetTask.getId(), -5, false, false, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Capacity threshold must be non-negative");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException for invalid minMatchPercentage")
        void shouldThrowForInvalidMinMatchPercentage() {
            assertThatThrownBy(() -> rebalanceService.assessTaskReassignment(targetTask.getId(), 40, false, false, 150.0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Minimum match percentage must be between 0.0 and 100.0");
        }

        @Test
        @DisplayName("Should exclude current assignees and calculate relief accurately")
        void shouldExcludeCurrentAssigneesAndCalculateRelief() {
            // Assign employee1 to targetTask (10 hours)
            taskAssignmentRepository.save(new TaskAssignment(targetTask, employee1));

            // Assign employee1 another task (35 hours) -> total active hours = 45 (> 40 threshold)
            Task anotherTask = taskRepository.save(new Task("Another Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 35, LocalDate.now().plusDays(2)));
            taskAssignmentRepository.save(new TaskAssignment(anotherTask, employee1));

            // Set required skills: Java 3
            taskSkillRepository.save(new TaskSkill(targetTask, javaSkill, 3));

            // Employee2 has Java 4 (fully qualified)
            userSkillRepository.save(new UserSkill(employee2, javaSkill, 4));

            TaskReassignmentSuitabilityResponse response = rebalanceService.assessTaskReassignment(
                    targetTask.getId(), 40, false, false, null
            );

            assertThat(response.getTaskId()).isEqualTo(targetTask.getId());
            assertThat(response.getEstimatedHours()).isEqualTo(10);

            // Current assignee check: employee1
            assertThat(response.getCurrentAssignees()).hasSize(1);
            CurrentAssigneeReliefDto relief = response.getCurrentAssignees().get(0);
            assertThat(relief.getEmployeeId()).isEqualTo(employee1.getId());
            assertThat(relief.getCurrentActiveHours()).isEqualTo(45);
            assertThat(relief.getHoursAfterRelief()).isEqualTo(35);
            assertThat(relief.isCurrentlyOverloaded()).isTrue();
            assertThat(relief.isReliefRelievesOverload()).isTrue(); // 45 -> 35 brings below threshold 40

            // Candidate check: employee1 must NOT be in candidate list
            assertThat(response.getCandidates())
                    .noneMatch(c -> c.getEmployeeId().equals(employee1.getId()));
            assertThat(response.getCandidates())
                    .anyMatch(c -> c.getEmployeeId().equals(employee2.getId()));
        }

        @Test
        @DisplayName("Should support multiple current assignees with individual relief calculations")
        void shouldSupportMultipleCurrentAssignees() {
            // Assign both employee1 and employee2 to targetTask
            taskAssignmentRepository.save(new TaskAssignment(targetTask, employee1));
            taskAssignmentRepository.save(new TaskAssignment(targetTask, employee2));

            TaskReassignmentSuitabilityResponse response = rebalanceService.assessTaskReassignment(
                    targetTask.getId(), 40, false, false, null
            );

            assertThat(response.getCurrentAssignees()).hasSize(2);
            assertThat(response.getCurrentAssignees().stream().map(CurrentAssigneeReliefDto::getEmployeeId))
                    .containsExactly(employee1.getId(), employee2.getId());

            // Both employee1 and employee2 excluded from candidates
            assertThat(response.getCandidates())
                    .noneMatch(c -> c.getEmployeeId().equals(employee1.getId()) || c.getEmployeeId().equals(employee2.getId()));
            // Only employee3 remains as candidate
            assertThat(response.getCandidates()).hasSize(1);
            assertThat(response.getCandidates().get(0).getEmployeeId()).isEqualTo(employee3.getId());
        }

        @Test
        @DisplayName("Should classify suitability correctly: SUITABLE, CAPACITY_CONSTRAINED, SKILL_DEFICIENT, UNSUITABLE")
        void shouldClassifySuitabilityCorrectly() {
            // Target task: Java 3, 10 hours
            taskSkillRepository.save(new TaskSkill(targetTask, javaSkill, 3));

            // employee1 is already assigned to another task of 35 hours
            Task task35 = taskRepository.save(new Task("T35", "Desc", TaskStatus.TODO, TaskPriority.LOW, 35, null));
            taskAssignmentRepository.save(new TaskAssignment(task35, employee1));
            // employee1 has Java 4 -> fully qualified, but 35 + 10 = 45 > 40 -> CAPACITY_CONSTRAINED
            userSkillRepository.save(new UserSkill(employee1, javaSkill, 4));

            // employee2 has 0 hours, has Java 4 -> fully qualified, 0 + 10 = 10 <= 40 -> SUITABLE
            userSkillRepository.save(new UserSkill(employee2, javaSkill, 4));

            // employee3 has 0 hours, has Java 1 -> deficient, 0 + 10 = 10 <= 40 -> SKILL_DEFICIENT
            userSkillRepository.save(new UserSkill(employee3, javaSkill, 1));

            // employee4 has 35 hours and Java 1 -> deficient, 35 + 10 = 45 > 40 -> UNSUITABLE
            User employee4 = userRepository.save(new User("emp4@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
            taskAssignmentRepository.save(new TaskAssignment(task35, employee4));
            userSkillRepository.save(new UserSkill(employee4, javaSkill, 1));

            TaskReassignmentSuitabilityResponse response = rebalanceService.assessTaskReassignment(
                    targetTask.getId(), 40, false, false, null
            );

            List<ReassignmentCandidateDto> candidates = response.getCandidates();
            assertThat(candidates).hasSize(4);

            // Deterministic order: SUITABLE -> CAPACITY_CONSTRAINED -> SKILL_DEFICIENT -> UNSUITABLE
            assertThat(candidates.get(0).getEmployeeId()).isEqualTo(employee2.getId());
            assertThat(candidates.get(0).getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);

            assertThat(candidates.get(1).getEmployeeId()).isEqualTo(employee1.getId());
            assertThat(candidates.get(1).getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.CAPACITY_CONSTRAINED);

            assertThat(candidates.get(2).getEmployeeId()).isEqualTo(employee3.getId());
            assertThat(candidates.get(2).getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SKILL_DEFICIENT);

            assertThat(candidates.get(3).getEmployeeId()).isEqualTo(employee4.getId());
            assertThat(candidates.get(3).getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.UNSUITABLE);
        }

        @Test
        @DisplayName("Should treat exact capacity boundary as not overloaded")
        void shouldTreatExactCapacityBoundaryAsNotOverloaded() {
            // Target task: 10 hours
            taskSkillRepository.save(new TaskSkill(targetTask, javaSkill, 3));
            userSkillRepository.save(new UserSkill(employee1, javaSkill, 4));

            // Assign employee1 30 hours. Projected = 30 + 10 = 40. Capacity threshold = 40.
            Task task30 = taskRepository.save(new Task("T30", "Desc", TaskStatus.TODO, TaskPriority.LOW, 30, null));
            taskAssignmentRepository.save(new TaskAssignment(task30, employee1));

            TaskReassignmentSuitabilityResponse response = rebalanceService.assessTaskReassignment(
                    targetTask.getId(), 40, false, false, null
            );

            ReassignmentCandidateDto cand = response.getCandidates().stream()
                    .filter(c -> c.getEmployeeId().equals(employee1.getId()))
                    .findFirst().orElseThrow();

            assertThat(cand.getProjectedActiveHours()).isEqualTo(40);
            assertThat(cand.isProjectedOverloaded()).isFalse();
            assertThat(cand.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);
        }

        @Test
        @DisplayName("Should treat null estimated hours as 0")
        void shouldTreatNullEstimatedHoursAsZero() {
            targetTask.setEstimatedHours(null);
            taskRepository.save(targetTask);

            TaskReassignmentSuitabilityResponse response = rebalanceService.assessTaskReassignment(
                    targetTask.getId(), 40, false, false, null
            );

            assertThat(response.getEstimatedHours()).isEqualTo(0);
            assertThat(response.getCandidates().get(0).getProjectedActiveHours()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should filter by availableOnly, fullyQualifiedOnly, and minMatchPercentage")
        void shouldFilterProperly() {
            taskSkillRepository.save(new TaskSkill(targetTask, javaSkill, 3));
            taskSkillRepository.save(new TaskSkill(targetTask, springSkill, 3));

            // emp1: Java 4, Spring 4 (100% match), active 35h -> projected 45h (overloaded)
            Task task35 = taskRepository.save(new Task("T35", "D", TaskStatus.TODO, TaskPriority.LOW, 35, null));
            taskAssignmentRepository.save(new TaskAssignment(task35, employee1));
            userSkillRepository.save(new UserSkill(employee1, javaSkill, 4));
            userSkillRepository.save(new UserSkill(employee1, springSkill, 4));

            // emp2: Java 4, Spring 0 (50% match), active 0h -> projected 10h (not overloaded)
            userSkillRepository.save(new UserSkill(employee2, javaSkill, 4));

            // emp3: Java 4, Spring 4 (100% match), active 0h -> projected 10h (SUITABLE)
            userSkillRepository.save(new UserSkill(employee3, javaSkill, 4));
            userSkillRepository.save(new UserSkill(employee3, springSkill, 4));

            // Test availableOnly = true -> excludes emp1
            TaskReassignmentSuitabilityResponse resp1 = rebalanceService.assessTaskReassignment(
                    targetTask.getId(), 40, true, false, null
            );
            assertThat(resp1.getCandidates()).extracting(ReassignmentCandidateDto::getEmployeeId)
                    .doesNotContain(employee1.getId());

            // Test fullyQualifiedOnly = true -> excludes emp2
            TaskReassignmentSuitabilityResponse resp2 = rebalanceService.assessTaskReassignment(
                    targetTask.getId(), 40, false, true, null
            );
            assertThat(resp2.getCandidates()).extracting(ReassignmentCandidateDto::getEmployeeId)
                    .doesNotContain(employee2.getId());

            // Test minMatchPercentage = 75.0 -> excludes emp2 (50%)
            TaskReassignmentSuitabilityResponse resp3 = rebalanceService.assessTaskReassignment(
                    targetTask.getId(), 40, false, false, 75.0
            );
            assertThat(resp3.getCandidates()).extracting(ReassignmentCandidateDto::getEmployeeId)
                    .doesNotContain(employee2.getId());
        }
    }

    @Nested
    @DisplayName("Employee Workload Rebalancing Tests")
    class EmployeeRebalanceTests {

        @Test
        @DisplayName("Should throw ResourceNotFoundException when employee not found")
        void shouldThrowWhenEmployeeNotFound() {
            assertThatThrownBy(() -> rebalanceService.getEmployeeRebalanceRecommendations(99999L, 40, 3))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with ID: 99999");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when user is not an EMPLOYEE")
        void shouldThrowWhenNotEmployee() {
            assertThatThrownBy(() -> rebalanceService.getEmployeeRebalanceRecommendations(manager.getId(), 40, 3))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException for invalid maxCandidatesPerTask")
        void shouldThrowForInvalidMaxCandidates() {
            assertThatThrownBy(() -> rebalanceService.getEmployeeRebalanceRecommendations(employee1.getId(), 40, 0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Maximum candidates per task must be at least 1");
        }

        @Test
        @DisplayName("Should return empty recommendations when employee is not overloaded")
        void shouldReturnEmptyWhenNotOverloaded() {
            // Assign employee1 20 hours of tasks (< 40)
            taskAssignmentRepository.save(new TaskAssignment(targetTask, employee1)); // 10h

            WorkloadRebalanceRecommendationResponse response = rebalanceService.getEmployeeRebalanceRecommendations(
                    employee1.getId(), 40, 3
            );

            assertThat(response.isOverloaded()).isFalse();
            assertThat(response.getOverloadHours()).isEqualTo(0);
            assertThat(response.getCurrentActiveHours()).isEqualTo(10);
            assertThat(response.getOffloadRecommendations()).isEmpty();
        }

        @Test
        @DisplayName("Should recommend offload tasks with viable recipients when employee is overloaded")
        void shouldRecommendOffloadTasksWhenOverloaded() {
            // Overload employee1: 10h + 35h = 45h (threshold 40)
            taskAssignmentRepository.save(new TaskAssignment(targetTask, employee1));

            Task task35 = taskRepository.save(new Task("Big Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.CRITICAL, 35, LocalDate.now().plusDays(10)));
            taskAssignmentRepository.save(new TaskAssignment(task35, employee1));

            // Add skill requirement to targetTask: Java 3
            taskSkillRepository.save(new TaskSkill(targetTask, javaSkill, 3));
            // Employee2 has Java 4 (SUITABLE recipient)
            userSkillRepository.save(new UserSkill(employee2, javaSkill, 4));

            WorkloadRebalanceRecommendationResponse response = rebalanceService.getEmployeeRebalanceRecommendations(
                    employee1.getId(), 40, 3
            );

            assertThat(response.isOverloaded()).isTrue();
            assertThat(response.getCurrentActiveHours()).isEqualTo(45);
            assertThat(response.getOverloadHours()).isEqualTo(5);
            assertThat(response.getOffloadRecommendations()).hasSize(2);

            // Check relief calculation
            TaskOffloadRecommendationDto targetRec = response.getOffloadRecommendations().stream()
                    .filter(r -> r.getTaskId().equals(targetTask.getId()))
                    .findFirst().orElseThrow();

            assertThat(targetRec.getSourceHoursAfterOffload()).isEqualTo(35);
            assertThat(targetRec.isOffloadRelievesOverload()).isTrue(); // 45 - 10 = 35 <= 40
            assertThat(targetRec.getViableCandidateCount()).isGreaterThanOrEqualTo(1);
            assertThat(targetRec.getTopRecipients()).isNotEmpty();
            assertThat(targetRec.getTopRecipients().get(0).getEmployeeId()).isEqualTo(employee2.getId());
            assertThat(targetRec.getTopRecipients().get(0).getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);
        }

        @Test
        @DisplayName("Should rank offload tasks deterministically: viableCandidateCount DESC, offloadRelievesOverload DESC, priority DESC, dueDate ASC, taskId ASC")
        void shouldRankOffloadTasksDeterministically() {
            // Overload employee1 with 50h total (threshold 40)
            // Task A: 15h, HIGH, due tomorrow, has viable recipient
            Task taskA = taskRepository.save(new Task("Task A", "D", TaskStatus.TODO, TaskPriority.HIGH, 15, LocalDate.now().plusDays(1)));
            taskAssignmentRepository.save(new TaskAssignment(taskA, employee1));
            taskSkillRepository.save(new TaskSkill(taskA, javaSkill, 3));

            // Task B: 20h, CRITICAL, due in 5 days, has 0 viable recipients
            Task taskB = taskRepository.save(new Task("Task B", "D", TaskStatus.TODO, TaskPriority.CRITICAL, 20, LocalDate.now().plusDays(5)));
            taskAssignmentRepository.save(new TaskAssignment(taskB, employee1));
            taskSkillRepository.save(new TaskSkill(taskB, springSkill, 5)); // employee2/3 do not have spring

            // Task C: 15h, LOW, due in 2 days, has 0 viable recipients
            Task taskC = taskRepository.save(new Task("Task C", "D", TaskStatus.TODO, TaskPriority.LOW, 15, LocalDate.now().plusDays(2)));
            taskAssignmentRepository.save(new TaskAssignment(taskC, employee1));
            taskSkillRepository.save(new TaskSkill(taskC, springSkill, 5));

            // employee2 has Java 4 (viable for Task A only)
            userSkillRepository.save(new UserSkill(employee2, javaSkill, 4));

            WorkloadRebalanceRecommendationResponse response = rebalanceService.getEmployeeRebalanceRecommendations(
                    employee1.getId(), 40, 3
            );

            List<TaskOffloadRecommendationDto> recs = response.getOffloadRecommendations();
            assertThat(recs).hasSize(3);

            // Task A has viableCandidateCount = 1 -> must be FIRST!
            assertThat(recs.get(0).getTaskId()).isEqualTo(taskA.getId());

            // Between Task B and C (both have viableCount = 0):
            // Task B (20h) relieves overload: 50 - 20 = 30 <= 40 -> offloadRelievesOverload = true
            // Task C (15h) relieves overload: 50 - 15 = 35 <= 40 -> offloadRelievesOverload = true
            // Priority: Task B is CRITICAL, Task C is LOW -> Task B must be SECOND!
            assertThat(recs.get(1).getTaskId()).isEqualTo(taskB.getId());
            assertThat(recs.get(2).getTaskId()).isEqualTo(taskC.getId());
        }

        @Test
        @DisplayName("Should put null due dates last in offload ranking")
        void shouldPutNullDueDateLast() {
            // Task 1 with null due date, Task 2 with specific due date, both same priority and 0 viable
            Task taskNullDate = taskRepository.save(new Task("Task Null", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 25, null));
            taskAssignmentRepository.save(new TaskAssignment(taskNullDate, employee1));

            Task taskWithDate = taskRepository.save(new Task("Task With Date", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 25, LocalDate.now().plusDays(3)));
            taskAssignmentRepository.save(new TaskAssignment(taskWithDate, employee1));

            WorkloadRebalanceRecommendationResponse response = rebalanceService.getEmployeeRebalanceRecommendations(
                    employee1.getId(), 40, 3
            );

            List<TaskOffloadRecommendationDto> recs = response.getOffloadRecommendations();
            assertThat(recs).hasSize(2);
            assertThat(recs.get(0).getTaskId()).isEqualTo(taskWithDate.getId());
            assertThat(recs.get(1).getTaskId()).isEqualTo(taskNullDate.getId());
        }
    }

    @Nested
    @DisplayName("Team-Wide Overload Rebalancing Summary Tests")
    class TeamWideRebalanceTests {

        @Test
        @DisplayName("Should return only overloaded employees and exclude non-overloaded ones")
        void shouldReturnOnlyOverloadedEmployees() {
            // Overload employee1: 45h
            Task task45 = taskRepository.save(new Task("T45", "D", TaskStatus.TODO, TaskPriority.HIGH, 45, null));
            taskAssignmentRepository.save(new TaskAssignment(task45, employee1));

            // employee2: 20h (not overloaded)
            Task task20 = taskRepository.save(new Task("T20", "D", TaskStatus.TODO, TaskPriority.LOW, 20, null));
            taskAssignmentRepository.save(new TaskAssignment(task20, employee2));

            // Overload employee3: 50h
            Task task50 = taskRepository.save(new Task("T50", "D", TaskStatus.TODO, TaskPriority.CRITICAL, 50, null));
            taskAssignmentRepository.save(new TaskAssignment(task50, employee3));

            List<WorkloadRebalanceRecommendationResponse> summary = rebalanceService.getTeamOverloadRebalanceSummary(40, 3);

            assertThat(summary).hasSize(2);
            // Deterministic order: overloadHours DESC (emp3 has 10h overload, emp1 has 5h overload)
            assertThat(summary.get(0).getEmployeeId()).isEqualTo(employee3.getId());
            assertThat(summary.get(0).getOverloadHours()).isEqualTo(10);

            assertThat(summary.get(1).getEmployeeId()).isEqualTo(employee1.getId());
            assertThat(summary.get(1).getOverloadHours()).isEqualTo(5);

            // employee2 excluded
            assertThat(summary).noneMatch(r -> r.getEmployeeId().equals(employee2.getId()));
        }

        @Test
        @DisplayName("Should return empty list when no employees are overloaded")
        void shouldReturnEmptyWhenNobodyOverloaded() {
            List<WorkloadRebalanceRecommendationResponse> summary = rebalanceService.getTeamOverloadRebalanceSummary(40, 3);
            assertThat(summary).isEmpty();
        }
    }
}
