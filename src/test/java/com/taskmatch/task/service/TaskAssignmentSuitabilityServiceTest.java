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
import com.taskmatch.task.dto.EmployeeTaskSuitabilityResponse;
import com.taskmatch.task.dto.SkillMatchStatus;
import com.taskmatch.task.dto.TaskAssignmentSuitabilityResponse;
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
class TaskAssignmentSuitabilityServiceTest {

    @Autowired
    private TaskAssignmentSuitabilityService suitabilityService;

    @Autowired
    private TaskSkillMatchService matchService;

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
        userRepository.deleteAll();

        employee1 = userRepository.saveAndFlush(new User("emp1.suit@example.com", passwordEncoder.encode("Pass123!"), Role.EMPLOYEE));
        employee2 = userRepository.saveAndFlush(new User("emp2.suit@example.com", passwordEncoder.encode("Pass123!"), Role.EMPLOYEE));
        manager = userRepository.saveAndFlush(new User("mgr.suit@example.com", passwordEncoder.encode("Pass123!"), Role.MANAGER));

        javaSkill = skillRepository.findByNameIgnoreCase("Java")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("Java")));
        springSkill = skillRepository.findByNameIgnoreCase("Spring Boot")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("Spring Boot")));

        targetTask = new Task("Backend Architecture", "Design service layer", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().plusDays(5));
        targetTask = taskRepository.saveAndFlush(targetTask);
    }

    private Task createActiveTask(String title, int hours) {
        Task t = new Task(title, "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, hours, LocalDate.now().plusDays(3));
        return taskRepository.saveAndFlush(t);
    }

    @Nested
    @DisplayName("Individual Suitability Evaluation Tests")
    class IndividualSuitabilityTests {

        @Test
        @DisplayName("Should evaluate as SUITABLE when fully qualified and within capacity")
        void shouldEvaluateAsSuitableWhenQualifiedAndHasCapacity() {
            // Task requires Java 3
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));

            // Employee1 has Java 4 (MATCHED), current active workload: 20h
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));
            Task t1 = createActiveTask("Active 1", 20);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, employee1));

            TaskAssignmentSuitabilityResponse response = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            assertThat(response.getTaskId()).isEqualTo(targetTask.getId());
            assertThat(response.getEmployeeId()).isEqualTo(employee1.getId());
            assertThat(response.isAlreadyAssigned()).isFalse();
            assertThat(response.isFullyQualified()).isTrue();
            assertThat(response.getMatchPercentage()).isEqualTo(100.0);
            assertThat(response.getCurrentActiveTasks()).isEqualTo(1);
            assertThat(response.getCurrentActiveHours()).isEqualTo(20);
            assertThat(response.getTaskEstimatedHours()).isEqualTo(10);
            assertThat(response.getProjectedActiveHours()).isEqualTo(30);
            assertThat(response.isCurrentlyOverloaded()).isFalse();
            assertThat(response.isProjectedOverloaded()).isFalse();
            assertThat(response.getRemainingCapacityHours()).isEqualTo(20);
            assertThat(response.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);
        }

        @Test
        @DisplayName("Should evaluate as CAPACITY_CONSTRAINED when fully qualified but projected workload exceeds capacity")
        void shouldEvaluateAsCapacityConstrainedWhenQualifiedButExceedsCapacity() {
            // Task requires Java 3 (estimated 10h)
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));

            // Current workload 35h -> projected 45h > threshold 40h
            Task t1 = createActiveTask("Heavy Active", 35);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, employee1));

            TaskAssignmentSuitabilityResponse response = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            assertThat(response.isFullyQualified()).isTrue();
            assertThat(response.getCurrentActiveHours()).isEqualTo(35);
            assertThat(response.getProjectedActiveHours()).isEqualTo(45);
            assertThat(response.isCurrentlyOverloaded()).isFalse();
            assertThat(response.isProjectedOverloaded()).isTrue();
            assertThat(response.getRemainingCapacityHours()).isEqualTo(5);
            assertThat(response.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.CAPACITY_CONSTRAINED);
        }

        @Test
        @DisplayName("Should evaluate as SKILL_DEFICIENT when deficient in skills but has available capacity")
        void shouldEvaluateAsSkillDeficientWhenLacksSkillsButHasCapacity() {
            // Task requires Java 3
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));
            // Employee has Java 2 (DEFICIENT)
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 2));

            // Active workload 15h
            Task t1 = createActiveTask("Light Active", 15);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, employee1));

            TaskAssignmentSuitabilityResponse response = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            assertThat(response.isFullyQualified()).isFalse();
            assertThat(response.getMatchPercentage()).isEqualTo(0.0);
            assertThat(response.getDeficientSkillsCount()).isEqualTo(1);
            assertThat(response.getCurrentActiveHours()).isEqualTo(15);
            assertThat(response.getProjectedActiveHours()).isEqualTo(25);
            assertThat(response.isProjectedOverloaded()).isFalse();
            assertThat(response.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SKILL_DEFICIENT);
        }

        @Test
        @DisplayName("Should evaluate as UNSUITABLE when both deficient in skills and exceeds capacity")
        void shouldEvaluateAsUnsuitableWhenLacksSkillsAndExceedsCapacity() {
            // Task requires Java 3
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));
            // Employee lacks Java completely
            // Active workload 38h -> projected 48h > 40h
            Task t1 = createActiveTask("Heavy Active", 38);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, employee1));

            TaskAssignmentSuitabilityResponse response = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            assertThat(response.isFullyQualified()).isFalse();
            assertThat(response.getMissingSkillsCount()).isEqualTo(1);
            assertThat(response.isProjectedOverloaded()).isTrue();
            assertThat(response.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.UNSUITABLE);
        }

        @Test
        @DisplayName("Should evaluate as ALREADY_ASSIGNED and avoid double-counting active target task hours")
        void shouldEvaluateAsAlreadyAssignedAndAvoidDoubleCounting() {
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));

            // Employee is already assigned to targetTask (10h)
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(targetTask, employee1));

            TaskAssignmentSuitabilityResponse response = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            assertThat(response.isAlreadyAssigned()).isTrue();
            assertThat(response.getCurrentActiveHours()).isEqualTo(10);
            // Because targetTask is already assigned and active (TODO), projectedActiveHours does NOT add another 10h
            assertThat(response.getProjectedActiveHours()).isEqualTo(10);
            assertThat(response.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.ALREADY_ASSIGNED);
        }

        @Test
        @DisplayName("Should evaluate task with 0 required skills as 100% matched and SUITABLE if capacity permits")
        void shouldEvaluateZeroRequiredSkills() {
            // targetTask has 0 TaskSkills
            TaskAssignmentSuitabilityResponse response = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            assertThat(response.getTotalRequiredSkills()).isEqualTo(0);
            assertThat(response.getMatchPercentage()).isEqualTo(100.0);
            assertThat(response.isFullyQualified()).isTrue();
            assertThat(response.getSkillBreakdowns()).isEmpty();
            assertThat(response.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);
        }

        @Test
        @DisplayName("Should handle null estimatedHours on task as 0")
        void shouldHandleNullEstimatedHoursOnTask() {
            targetTask.setEstimatedHours(null);
            targetTask = taskRepository.saveAndFlush(targetTask);

            TaskAssignmentSuitabilityResponse response = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            assertThat(response.getTaskEstimatedHours()).isEqualTo(0);
            assertThat(response.getProjectedActiveHours()).isEqualTo(0);
            assertThat(response.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);
        }

        @Test
        @DisplayName("Should handle null estimatedHours on assigned active tasks as 0")
        void shouldHandleNullEstimatedHoursOnAssignedTask() {
            Task taskNullHours = new Task("No Hours", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.LOW, null, null);
            taskNullHours = taskRepository.saveAndFlush(taskNullHours);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(taskNullHours, employee1));

            TaskAssignmentSuitabilityResponse response = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            assertThat(response.getCurrentActiveTasks()).isEqualTo(1);
            assertThat(response.getCurrentActiveHours()).isEqualTo(0);
            assertThat(response.getProjectedActiveHours()).isEqualTo(10);
            assertThat(response.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);
        }

        @Test
        @DisplayName("Should not consider employee overloaded when exactly at capacity threshold")
        void shouldNotBeOverloadedAtExactCapacity() {
            // Task has 10h. Current workload 30h. Threshold 40h. Projected: exactly 40h.
            Task t1 = createActiveTask("Active 30h", 30);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, employee1));

            TaskAssignmentSuitabilityResponse response = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            assertThat(response.getCurrentActiveHours()).isEqualTo(30);
            assertThat(response.getProjectedActiveHours()).isEqualTo(40);
            assertThat(response.isProjectedOverloaded()).isFalse();
            assertThat(response.getRemainingCapacityHours()).isEqualTo(10);
            assertThat(response.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);
        }

        @Test
        @DisplayName("Should identify currently overloaded employee")
        void shouldIdentifyCurrentlyOverloadedEmployee() {
            // Current workload 45h > 40h
            Task t1 = createActiveTask("Overloaded Task", 45);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, employee1));

            TaskAssignmentSuitabilityResponse response = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            assertThat(response.isCurrentlyOverloaded()).isTrue();
            assertThat(response.isProjectedOverloaded()).isTrue();
            assertThat(response.getRemainingCapacityHours()).isEqualTo(0);
            assertThat(response.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.CAPACITY_CONSTRAINED);
        }
    }

    @Nested
    @DisplayName("Candidate Suitability Ranking & Filtering Tests")
    class CandidateSuitabilityTests {

        @Test
        @DisplayName("Should rank candidates by suitability tier, match percentage, projected hours, and ID")
        void shouldRankCandidatesDeterministically() {
            // Task requires Java 3 (10h)
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));

            // emp1: Java 4 (100% match), active 15h -> projected 25h <= 40 -> SUITABLE
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));
            Task t1 = createActiveTask("T1", 15);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, employee1));

            // emp2: Java 4 (100% match), active 35h -> projected 45h > 40 -> CAPACITY_CONSTRAINED
            userSkillRepository.saveAndFlush(new UserSkill(employee2, javaSkill, 4));
            Task t2 = createActiveTask("T2", 35);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, employee2));

            List<TaskAssignmentSuitabilityResponse> candidates = suitabilityService.assessCandidateSuitability(
                    targetTask.getId(), 40, false, false, null
            );

            assertThat(candidates).hasSize(2);
            // SUITABLE ranks before CAPACITY_CONSTRAINED
            assertThat(candidates.get(0).getEmployeeId()).isEqualTo(employee1.getId());
            assertThat(candidates.get(0).getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);
            assertThat(candidates.get(1).getEmployeeId()).isEqualTo(employee2.getId());
            assertThat(candidates.get(1).getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.CAPACITY_CONSTRAINED);
        }

        @Test
        @DisplayName("Should filter availableOnly=true excluding projectedOverloaded and alreadyAssigned candidates")
        void shouldFilterAvailableOnly() {
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));

            // emp1: SUITABLE (has capacity)
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));

            // emp2: CAPACITY_CONSTRAINED (overloaded)
            userSkillRepository.saveAndFlush(new UserSkill(employee2, javaSkill, 4));
            Task t2 = createActiveTask("Heavy", 35);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, employee2));

            // emp3: ALREADY_ASSIGNED
            User emp3 = userRepository.saveAndFlush(new User("emp3.suit@example.com", passwordEncoder.encode("Pass123!"), Role.EMPLOYEE));
            userSkillRepository.saveAndFlush(new UserSkill(emp3, javaSkill, 4));
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(targetTask, emp3));

            List<TaskAssignmentSuitabilityResponse> all = suitabilityService.assessCandidateSuitability(
                    targetTask.getId(), 40, false, false, null
            );
            assertThat(all).hasSize(3);

            List<TaskAssignmentSuitabilityResponse> availableOnly = suitabilityService.assessCandidateSuitability(
                    targetTask.getId(), 40, true, false, null
            );
            assertThat(availableOnly).hasSize(1);
            assertThat(availableOnly.get(0).getEmployeeId()).isEqualTo(employee1.getId());
            assertThat(availableOnly.get(0).getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);
        }

        @Test
        @DisplayName("Should filter fullyQualifiedOnly=true excluding non-fully-qualified candidates")
        void shouldFilterFullyQualifiedOnly() {
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));

            // emp1: Java 4 (100%)
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));

            // emp2: Java 1 (0% match)
            userSkillRepository.saveAndFlush(new UserSkill(employee2, javaSkill, 1));

            List<TaskAssignmentSuitabilityResponse> fullyQualified = suitabilityService.assessCandidateSuitability(
                    targetTask.getId(), 40, false, true, null
            );

            assertThat(fullyQualified).hasSize(1);
            assertThat(fullyQualified.get(0).getEmployeeId()).isEqualTo(employee1.getId());
        }

        @Test
        @DisplayName("Should filter minMatchPercentage excluding candidates below score")
        void shouldFilterMinMatchPercentage() {
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, springSkill, 3));

            // emp1: Java 4, Spring 4 -> 100%
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));
            userSkillRepository.saveAndFlush(new UserSkill(employee1, springSkill, 4));

            // emp2: Java 4, Spring missing -> 50%
            userSkillRepository.saveAndFlush(new UserSkill(employee2, javaSkill, 4));

            List<TaskAssignmentSuitabilityResponse> filtered = suitabilityService.assessCandidateSuitability(
                    targetTask.getId(), 40, false, false, 75.0
            );

            assertThat(filtered).hasSize(1);
            assertThat(filtered.get(0).getEmployeeId()).isEqualTo(employee1.getId());
        }
    }

    @Nested
    @DisplayName("Validation and Error Handling Tests")
    class ValidationAndErrorTests {

        @Test
        @DisplayName("Should throw 404 when task is not found")
        void shouldThrow404WhenTaskNotFound() {
            assertThatThrownBy(() -> suitabilityService.assessSuitability(99999L, employee1.getId(), 40))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 99999");

            assertThatThrownBy(() -> suitabilityService.assessCandidateSuitability(99999L, 40, false, false, null))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 99999");
        }

        @Test
        @DisplayName("Should throw 404 when employee is not found")
        void shouldThrow404WhenEmployeeNotFound() {
            assertThatThrownBy(() -> suitabilityService.assessSuitability(targetTask.getId(), 99999L, 40))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with ID: 99999");
        }

        @Test
        @DisplayName("Should throw 400 when target user is not an EMPLOYEE")
        void shouldThrow400WhenTargetUserNotEmployee() {
            assertThatThrownBy(() -> suitabilityService.assessSuitability(targetTask.getId(), manager.getId(), 40))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");
        }

        @Test
        @DisplayName("Should throw 400 when capacityThreshold is negative")
        void shouldThrow400WhenCapacityThresholdNegative() {
            assertThatThrownBy(() -> suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), -1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Capacity threshold must be non-negative");

            assertThatThrownBy(() -> suitabilityService.assessCandidateSuitability(targetTask.getId(), -5, false, false, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Capacity threshold must be non-negative");
        }

        @Test
        @DisplayName("Should throw 400 when minMatchPercentage is outside 0-100")
        void shouldThrow400WhenMinMatchPercentageInvalid() {
            assertThatThrownBy(() -> suitabilityService.assessCandidateSuitability(targetTask.getId(), 40, false, false, -10.0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Minimum match percentage must be between 0.0 and 100.0");

            assertThatThrownBy(() -> suitabilityService.assessCandidateSuitability(targetTask.getId(), 40, false, false, 105.0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Minimum match percentage must be between 0.0 and 100.0");
        }

        @Test
        @DisplayName("Should verify consistency of match results with Stage 6.17 calculation")
        void shouldVerifyConsistencyWithStage617() {
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));

            var stage617Match = matchService.assessMatch(targetTask.getId(), employee1.getId());
            var suitabilityMatch = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            assertThat(suitabilityMatch.getMatchPercentage()).isEqualTo(stage617Match.getMatchPercentage());
            assertThat(suitabilityMatch.isFullyQualified()).isEqualTo(stage617Match.isFullyQualified());
            assertThat(suitabilityMatch.getTotalRequiredSkills()).isEqualTo(stage617Match.getTotalRequiredSkills());
            assertThat(suitabilityMatch.getMatchedSkillsCount()).isEqualTo(stage617Match.getMatchedSkillsCount());
            assertThat(suitabilityMatch.getDeficientSkillsCount()).isEqualTo(stage617Match.getDeficientSkillsCount());
            assertThat(suitabilityMatch.getMissingSkillsCount()).isEqualTo(stage617Match.getMissingSkillsCount());
            assertThat(suitabilityMatch.getSkillBreakdowns()).hasSize(stage617Match.getSkillBreakdowns().size());
        }
    }

    @Nested
    @DisplayName("Employee-to-Task Suitability Evaluation Tests (Stage 6.20)")
    class EmployeeTaskSuitabilityTests {

        @Test
        @DisplayName("Should evaluate all 5 suitability statuses correctly for an employee across candidate tasks")
        void shouldEvaluateAllSuitabilityStatuses() {
            // employee1 has Java 4
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));

            // Current workload: 15h
            Task activeWork = createActiveTask("Active Work", 15);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(activeWork, employee1));

            // 1. SUITABLE: requires Java 3 (10h) -> projected 25h <= 40 -> SUITABLE
            Task taskSuitable = taskRepository.saveAndFlush(new Task("Suitable Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().plusDays(5)));
            taskSkillRepository.saveAndFlush(new TaskSkill(taskSuitable, javaSkill, 3));

            // 2. CAPACITY_CONSTRAINED: requires Java 3 (30h) -> projected 45h > 40 -> CAPACITY_CONSTRAINED
            Task taskCapConstrained = taskRepository.saveAndFlush(new Task("Capacity Constrained", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 30, LocalDate.now().plusDays(5)));
            taskSkillRepository.saveAndFlush(new TaskSkill(taskCapConstrained, javaSkill, 3));

            // 3. SKILL_DEFICIENT: requires Spring 3 (missing) (10h) -> projected 25h <= 40 -> SKILL_DEFICIENT
            Task taskSkillDeficient = taskRepository.saveAndFlush(new Task("Skill Deficient", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().plusDays(5)));
            taskSkillRepository.saveAndFlush(new TaskSkill(taskSkillDeficient, springSkill, 3));

            // 4. UNSUITABLE: requires Spring 3 (missing) (30h) -> projected 45h > 40 -> UNSUITABLE
            Task taskUnsuitable = taskRepository.saveAndFlush(new Task("Unsuitable Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 30, LocalDate.now().plusDays(5)));
            taskSkillRepository.saveAndFlush(new TaskSkill(taskUnsuitable, springSkill, 3));

            // 5. ALREADY_ASSIGNED: activeWork is already assigned to employee1
            // Evaluate
            List<EmployeeTaskSuitabilityResponse> results = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, false, false, null
            );

            // Expecting 6 tasks (targetTask + activeWork + 4 new tasks)
            assertThat(results).isNotEmpty();

            EmployeeTaskSuitabilityResponse suitableResp = results.stream()
                    .filter(r -> r.getTaskId().equals(taskSuitable.getId()))
                    .findFirst().orElseThrow();
            assertThat(suitableResp.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);
            assertThat(suitableResp.isFullyQualified()).isTrue();
            assertThat(suitableResp.isProjectedOverloaded()).isFalse();
            assertThat(suitableResp.getCurrentActiveHours()).isEqualTo(15);
            assertThat(suitableResp.getProjectedActiveHours()).isEqualTo(25);
            assertThat(suitableResp.getRemainingCapacityHours()).isEqualTo(25);

            EmployeeTaskSuitabilityResponse capConstrainedResp = results.stream()
                    .filter(r -> r.getTaskId().equals(taskCapConstrained.getId()))
                    .findFirst().orElseThrow();
            assertThat(capConstrainedResp.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.CAPACITY_CONSTRAINED);
            assertThat(capConstrainedResp.isFullyQualified()).isTrue();
            assertThat(capConstrainedResp.isProjectedOverloaded()).isTrue();
            assertThat(capConstrainedResp.getProjectedActiveHours()).isEqualTo(45);

            EmployeeTaskSuitabilityResponse skillDeficientResp = results.stream()
                    .filter(r -> r.getTaskId().equals(taskSkillDeficient.getId()))
                    .findFirst().orElseThrow();
            assertThat(skillDeficientResp.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SKILL_DEFICIENT);
            assertThat(skillDeficientResp.isFullyQualified()).isFalse();
            assertThat(skillDeficientResp.isProjectedOverloaded()).isFalse();

            EmployeeTaskSuitabilityResponse unsuitableResp = results.stream()
                    .filter(r -> r.getTaskId().equals(taskUnsuitable.getId()))
                    .findFirst().orElseThrow();
            assertThat(unsuitableResp.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.UNSUITABLE);
            assertThat(unsuitableResp.isFullyQualified()).isFalse();
            assertThat(unsuitableResp.isProjectedOverloaded()).isTrue();

            EmployeeTaskSuitabilityResponse alreadyAssignedResp = results.stream()
                    .filter(r -> r.getTaskId().equals(activeWork.getId()))
                    .findFirst().orElseThrow();
            assertThat(alreadyAssignedResp.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.ALREADY_ASSIGNED);
            assertThat(alreadyAssignedResp.isAlreadyAssigned()).isTrue();
        }

        @Test
        @DisplayName("Should default to TODO and IN_PROGRESS tasks and exclude COMPLETED and CANCELLED")
        void shouldDefaultToOpenBacklogTasks() {
            Task completedTask = new Task("Completed", "Desc", TaskStatus.COMPLETED, TaskPriority.LOW, 5, null);
            taskRepository.saveAndFlush(completedTask);

            Task cancelledTask = new Task("Cancelled", "Desc", TaskStatus.CANCELLED, TaskPriority.LOW, 5, null);
            taskRepository.saveAndFlush(cancelledTask);

            List<EmployeeTaskSuitabilityResponse> results = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, false, false, null
            );

            List<Long> resultTaskIds = results.stream().map(EmployeeTaskSuitabilityResponse::getTaskId).toList();
            assertThat(resultTaskIds).contains(targetTask.getId());
            assertThat(resultTaskIds).doesNotContain(completedTask.getId(), cancelledTask.getId());
        }

        @Test
        @DisplayName("Should filter by status parameter when explicitly provided")
        void shouldFilterByStatus() {
            Task inProgressTask = new Task("In Progress", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.LOW, 5, null);
            inProgressTask = taskRepository.saveAndFlush(inProgressTask);

            List<EmployeeTaskSuitabilityResponse> todoOnly = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, TaskStatus.TODO, null, false, false, false, null
            );
            assertThat(todoOnly).allMatch(r -> r.getTaskStatus() == TaskStatus.TODO);

            List<EmployeeTaskSuitabilityResponse> inProgressOnly = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, TaskStatus.IN_PROGRESS, null, false, false, false, null
            );
            assertThat(inProgressOnly).allMatch(r -> r.getTaskStatus() == TaskStatus.IN_PROGRESS);
        }

        @Test
        @DisplayName("Should filter by priority parameter")
        void shouldFilterByPriority() {
            Task criticalTask = new Task("Critical Task", "Desc", TaskStatus.TODO, TaskPriority.CRITICAL, 8, null);
            taskRepository.saveAndFlush(criticalTask);

            List<EmployeeTaskSuitabilityResponse> criticalOnly = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, TaskPriority.CRITICAL, false, false, false, null
            );
            assertThat(criticalOnly).hasSize(1);
            assertThat(criticalOnly.get(0).getTaskPriority()).isEqualTo(TaskPriority.CRITICAL);
        }

        @Test
        @DisplayName("Should filter unassignedOnly=true excluding tasks assigned to this employee")
        void shouldFilterUnassignedOnly() {
            // employee1 is assigned to targetTask
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(targetTask, employee1));

            // Another task assigned to employee2 (not employee1)
            Task taskForEmp2 = createActiveTask("For Emp 2", 10);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(taskForEmp2, employee2));

            // Unassigned task (neither employee)
            Task unassignedTask = createActiveTask("Unassigned Task", 10);

            List<EmployeeTaskSuitabilityResponse> results = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, true, false, false, null
            );

            List<Long> resultIds = results.stream().map(EmployeeTaskSuitabilityResponse::getTaskId).toList();
            // Should exclude targetTask (assigned to employee1)
            assertThat(resultIds).doesNotContain(targetTask.getId());
            // Should include taskForEmp2 (employee1 is not assigned to it) and unassignedTask
            assertThat(resultIds).contains(taskForEmp2.getId(), unassignedTask.getId());
        }

        @Test
        @DisplayName("Should filter fitsCapacityOnly=true including exact-capacity tasks and excluding overloaded ones")
        void shouldFilterFitsCapacityOnly() {
            // Employee active hours: 30h
            Task active30 = createActiveTask("Active 30h", 30);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(active30, employee1));

            // Task 1: 10h -> projected 40h <= 40 -> NOT overloaded (fits capacity)
            Task task10h = createActiveTask("Task 10h", 10);

            // Task 2: 15h -> projected 45h > 40 -> overloaded
            Task task15h = createActiveTask("Task 15h", 15);

            List<EmployeeTaskSuitabilityResponse> fitsOnly = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, true, false, null
            );

            List<Long> fitsIds = fitsOnly.stream().map(EmployeeTaskSuitabilityResponse::getTaskId).toList();
            assertThat(fitsIds).contains(task10h.getId());
            assertThat(fitsIds).doesNotContain(task15h.getId());
        }

        @Test
        @DisplayName("Should filter fullyQualifiedOnly=true excluding deficient tasks")
        void shouldFilterFullyQualifiedOnly() {
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4)); // qualified for targetTask

            Task skillHeavyTask = createActiveTask("Needs Spring", 5);
            taskSkillRepository.saveAndFlush(new TaskSkill(skillHeavyTask, springSkill, 3)); // employee lacks Spring

            List<EmployeeTaskSuitabilityResponse> qualifiedOnly = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, false, true, null
            );

            List<Long> qualifiedIds = qualifiedOnly.stream().map(EmployeeTaskSuitabilityResponse::getTaskId).toList();
            assertThat(qualifiedIds).contains(targetTask.getId());
            assertThat(qualifiedIds).doesNotContain(skillHeavyTask.getId());
        }

        @Test
        @DisplayName("Should filter minMatchPercentage correctly")
        void shouldFilterMinMatchPercentage() {
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));

            // Task with 2 skills: Java (matched) and Spring (missing) -> 50%
            Task halfTask = createActiveTask("Half Match", 5);
            taskSkillRepository.saveAndFlush(new TaskSkill(halfTask, javaSkill, 3));
            taskSkillRepository.saveAndFlush(new TaskSkill(halfTask, springSkill, 3));

            // TargetTask requires 0 skills -> 100%

            List<EmployeeTaskSuitabilityResponse> highMatchOnly = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, false, false, 75.0
            );

            List<Long> highMatchIds = highMatchOnly.stream().map(EmployeeTaskSuitabilityResponse::getTaskId).toList();
            assertThat(highMatchIds).contains(targetTask.getId());
            assertThat(highMatchIds).doesNotContain(halfTask.getId());
        }

        @Test
        @DisplayName("Should handle combined filters accurately")
        void shouldHandleCombinedFilters() {
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));

            // Combined: unassignedOnly=true, fitsCapacityOnly=true, fullyQualifiedOnly=true, minMatchPercentage=100.0
            List<EmployeeTaskSuitabilityResponse> combined = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, true, true, true, 100.0
            );

            assertThat(combined).isNotEmpty();
            assertThat(combined).allMatch(r ->
                    !r.isAlreadyAssigned() &&
                    !r.isProjectedOverloaded() &&
                    r.isFullyQualified() &&
                    r.getMatchPercentage() >= 100.0
            );
        }

        @Test
        @DisplayName("Should handle null estimatedHours as 0 without overloading")
        void shouldHandleNullEstimatedHours() {
            targetTask.setEstimatedHours(null);
            taskRepository.saveAndFlush(targetTask);

            List<EmployeeTaskSuitabilityResponse> results = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, false, false, null
            );

            EmployeeTaskSuitabilityResponse resp = results.stream()
                    .filter(r -> r.getTaskId().equals(targetTask.getId()))
                    .findFirst().orElseThrow();
            assertThat(resp.getTaskEstimatedHours()).isEqualTo(0);
            assertThat(resp.getProjectedActiveHours()).isEqualTo(0);
            assertThat(resp.isProjectedOverloaded()).isFalse();
        }

        @Test
        @DisplayName("Should evaluate task with 0 required skills as 100% matched and SUITABLE")
        void shouldEvaluateZeroRequiredSkills() {
            // targetTask has 0 skills required
            List<EmployeeTaskSuitabilityResponse> results = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, false, false, null
            );

            EmployeeTaskSuitabilityResponse resp = results.stream()
                    .filter(r -> r.getTaskId().equals(targetTask.getId()))
                    .findFirst().orElseThrow();
            assertThat(resp.getTotalRequiredSkills()).isEqualTo(0);
            assertThat(resp.getMatchPercentage()).isEqualTo(100.0);
            assertThat(resp.isFullyQualified()).isTrue();
            assertThat(resp.getSkillBreakdowns()).isEmpty();
            assertThat(resp.getSuitabilityStatus()).isEqualTo(AssignmentSuitabilityStatus.SUITABLE);
        }

        @Test
        @DisplayName("Should sort deterministically by Status -> Priority -> DueDate -> MatchPercentage -> TaskId")
        void shouldSortDeterministically() {
            // Clear tasks to test sorting explicitly
            taskAssignmentRepository.deleteAll();
            taskSkillRepository.deleteAll();
            taskRepository.deleteAll();

            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));

            // Task A: SUITABLE, CRITICAL, Due in 5 days, 100% match, ID generated
            Task taskA = new Task("Task A", "Desc", TaskStatus.TODO, TaskPriority.CRITICAL, 5, LocalDate.now().plusDays(5));
            taskA = taskRepository.saveAndFlush(taskA);
            taskSkillRepository.saveAndFlush(new TaskSkill(taskA, javaSkill, 3));

            // Task B: SUITABLE, CRITICAL, Due in 2 days, 100% match -> should rank before Task A because dueDate is earlier!
            Task taskB = new Task("Task B", "Desc", TaskStatus.TODO, TaskPriority.CRITICAL, 5, LocalDate.now().plusDays(2));
            taskB = taskRepository.saveAndFlush(taskB);
            taskSkillRepository.saveAndFlush(new TaskSkill(taskB, javaSkill, 3));

            // Task C: SUITABLE, HIGH, Due in 1 day, 100% match -> should rank after Task B and A because Priority CRITICAL > HIGH!
            Task taskC = new Task("Task C", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 5, LocalDate.now().plusDays(1));
            taskC = taskRepository.saveAndFlush(taskC);
            taskSkillRepository.saveAndFlush(new TaskSkill(taskC, javaSkill, 3));

            // Task D: CAPACITY_CONSTRAINED, CRITICAL -> ranks after SUITABLE tasks
            Task taskD = new Task("Task D", "Desc", TaskStatus.TODO, TaskPriority.CRITICAL, 45, LocalDate.now().plusDays(1));
            taskD = taskRepository.saveAndFlush(taskD);
            taskSkillRepository.saveAndFlush(new TaskSkill(taskD, javaSkill, 3));

            // Task E: SKILL_DEFICIENT, CRITICAL -> ranks after CAPACITY_CONSTRAINED
            Task taskE = new Task("Task E", "Desc", TaskStatus.TODO, TaskPriority.CRITICAL, 5, LocalDate.now().plusDays(1));
            taskE = taskRepository.saveAndFlush(taskE);
            taskSkillRepository.saveAndFlush(new TaskSkill(taskE, springSkill, 3));

            List<EmployeeTaskSuitabilityResponse> sorted = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, false, false, null
            );

            assertThat(sorted).hasSize(5);
            // 1. taskB (SUITABLE, CRITICAL, due in 2 days)
            assertThat(sorted.get(0).getTaskId()).isEqualTo(taskB.getId());
            // 2. taskA (SUITABLE, CRITICAL, due in 5 days)
            assertThat(sorted.get(1).getTaskId()).isEqualTo(taskA.getId());
            // 3. taskC (SUITABLE, HIGH, due in 1 day)
            assertThat(sorted.get(2).getTaskId()).isEqualTo(taskC.getId());
            // 4. taskD (CAPACITY_CONSTRAINED)
            assertThat(sorted.get(3).getTaskId()).isEqualTo(taskD.getId());
            // 5. taskE (SKILL_DEFICIENT)
            assertThat(sorted.get(4).getTaskId()).isEqualTo(taskE.getId());
        }

        @Test
        @DisplayName("Should put null dueDate last among equal priority and status tasks")
        void shouldPutNullDueDateLast() {
            taskAssignmentRepository.deleteAll();
            taskSkillRepository.deleteAll();
            taskRepository.deleteAll();

            // Task 1: No due date
            Task taskNoDate = new Task("No Date", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 5, null);
            taskNoDate = taskRepository.saveAndFlush(taskNoDate);

            // Task 2: Due in 10 days
            Task taskWithDate = new Task("With Date", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 5, LocalDate.now().plusDays(10));
            taskWithDate = taskRepository.saveAndFlush(taskWithDate);

            List<EmployeeTaskSuitabilityResponse> sorted = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, false, false, null
            );

            assertThat(sorted).hasSize(2);
            // With date should come first, null date last
            assertThat(sorted.get(0).getTaskId()).isEqualTo(taskWithDate.getId());
            assertThat(sorted.get(1).getTaskId()).isEqualTo(taskNoDate.getId());
        }

        @Test
        @DisplayName("Should verify consistency with Stage 6.17 match metrics and Stage 6.19 suitability status")
        void shouldVerifyConsistencyWithStage617And619() {
            taskSkillRepository.saveAndFlush(new TaskSkill(targetTask, javaSkill, 3));
            userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));

            var stage617 = matchService.assessMatch(targetTask.getId(), employee1.getId());
            var stage619 = suitabilityService.assessSuitability(targetTask.getId(), employee1.getId(), 40);

            List<EmployeeTaskSuitabilityResponse> results = suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, false, false, null
            );

            EmployeeTaskSuitabilityResponse resp = results.stream()
                    .filter(r -> r.getTaskId().equals(targetTask.getId()))
                    .findFirst().orElseThrow();

            assertThat(resp.getMatchPercentage()).isEqualTo(stage617.getMatchPercentage());
            assertThat(resp.isFullyQualified()).isEqualTo(stage617.isFullyQualified());
            assertThat(resp.getTotalRequiredSkills()).isEqualTo(stage617.getTotalRequiredSkills());
            assertThat(resp.getMatchedSkillsCount()).isEqualTo(stage617.getMatchedSkillsCount());
            assertThat(resp.getDeficientSkillsCount()).isEqualTo(stage617.getDeficientSkillsCount());
            assertThat(resp.getMissingSkillsCount()).isEqualTo(stage617.getMissingSkillsCount());

            assertThat(resp.getSuitabilityStatus()).isEqualTo(stage619.getSuitabilityStatus());
            assertThat(resp.getProjectedActiveHours()).isEqualTo(stage619.getProjectedActiveHours());
            assertThat(resp.isProjectedOverloaded()).isEqualTo(stage619.isProjectedOverloaded());
            assertThat(resp.getRemainingCapacityHours()).isEqualTo(stage619.getRemainingCapacityHours());
        }

        @Test
        @DisplayName("Should throw 404 when employee is not found")
        void shouldThrow404WhenEmployeeNotFound() {
            assertThatThrownBy(() -> suitabilityService.assessEmployeeTaskSuitability(
                    99999L, 40, null, null, false, false, false, null
            )).isInstanceOf(ResourceNotFoundException.class)
              .hasMessageContaining("Employee not found with ID: 99999");
        }

        @Test
        @DisplayName("Should throw 400 when target user is not an EMPLOYEE")
        void shouldThrow400WhenTargetUserNotEmployee() {
            assertThatThrownBy(() -> suitabilityService.assessEmployeeTaskSuitability(
                    manager.getId(), 40, null, null, false, false, false, null
            )).isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("User must have EMPLOYEE role");
        }

        @Test
        @DisplayName("Should throw 400 when capacityThreshold is negative")
        void shouldThrow400WhenCapacityThresholdNegative() {
            assertThatThrownBy(() -> suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), -10, null, null, false, false, false, null
            )).isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("Capacity threshold must be non-negative");
        }

        @Test
        @DisplayName("Should throw 400 when minMatchPercentage is outside 0.0-100.0")
        void shouldThrow400WhenMinMatchPercentageInvalid() {
            assertThatThrownBy(() -> suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, false, false, -5.0
            )).isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("Minimum match percentage must be between 0.0 and 100.0");

            assertThatThrownBy(() -> suitabilityService.assessEmployeeTaskSuitability(
                    employee1.getId(), 40, null, null, false, false, false, 120.0
            )).isInstanceOf(IllegalArgumentException.class)
              .hasMessageContaining("Minimum match percentage must be between 0.0 and 100.0");
        }
    }
}
