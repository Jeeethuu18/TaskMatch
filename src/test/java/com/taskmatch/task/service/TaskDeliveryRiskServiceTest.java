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
import com.taskmatch.task.dto.DeliveryRiskLevel;
import com.taskmatch.task.dto.PortfolioDeliveryHealthSummaryResponse;
import com.taskmatch.task.dto.TaskAssigneeStatusDto;
import com.taskmatch.task.dto.TaskDeliveryRiskFactor;
import com.taskmatch.task.dto.TaskDeliveryRiskResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
public class TaskDeliveryRiskServiceTest {

    @Autowired
    private TaskDeliveryRiskService deliveryRiskService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private TaskSkillRepository taskSkillRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User emp1;
    private User emp2;
    private User emp3;
    private Skill javaSkill;
    private Skill springSkill;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskSkillRepository.deleteAll();
        userSkillRepository.deleteAll();
        taskRepository.deleteAll();
        skillRepository.deleteAll();
        userRepository.deleteAll();

        emp1 = userRepository.saveAndFlush(new User("emp1@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        emp2 = userRepository.saveAndFlush(new User("emp2@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        emp3 = userRepository.saveAndFlush(new User("emp3@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));

        javaSkill = skillRepository.saveAndFlush(new Skill("Java"));
        springSkill = skillRepository.saveAndFlush(new Skill("Spring"));
    }

    @Test
    @DisplayName("Empty active portfolio returns empty list and 100.0 health score")
    void emptyPortfolio_returnsEmptyListAnd100HealthScore() {
        List<TaskDeliveryRiskResponse> tasks = deliveryRiskService.getDeliveryRisk(null, null, null, 40, 3);
        assertThat(tasks).isEmpty();

        PortfolioDeliveryHealthSummaryResponse summary = deliveryRiskService.getDeliveryRiskSummary(40, 3);
        assertThat(summary.getTotalActiveTasks()).isEqualTo(0);
        assertThat(summary.getCriticalRiskTasksCount()).isEqualTo(0);
        assertThat(summary.getHighRiskTasksCount()).isEqualTo(0);
        assertThat(summary.getMediumRiskTasksCount()).isEqualTo(0);
        assertThat(summary.getLowRiskTasksCount()).isEqualTo(0);
        assertThat(summary.getHealthIndexScore()).isEqualTo(100.0);
        assertThat(summary.getOverdueTasksCount()).isEqualTo(0);
        assertThat(summary.getUnassignedAtRiskTasksCount()).isEqualTo(0);
        assertThat(summary.getOverloadedAssigneeTasksCount()).isEqualTo(0);
        assertThat(summary.getSkillMismatchedTasksCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Task overdue is classified CRITICAL and includes TASK_OVERDUE factor")
    void taskOverdue_classifiedCritical() {
        Task task = taskRepository.saveAndFlush(new Task("Overdue Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 10, LocalDate.now().minusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.CRITICAL);
        assertThat(response.getRiskFactors()).contains(TaskDeliveryRiskFactor.TASK_OVERDUE);
        assertThat(response.isAssigned()).isTrue();
    }

    @Test
    @DisplayName("Deadline imminent task with qualified non-overloaded assignee is classified MEDIUM")
    void deadlineImminent_classifiedMedium() {
        Task task = taskRepository.saveAndFlush(new Task("Imminent Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.LOW, 5, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.MEDIUM);
        assertThat(response.getRiskFactors()).contains(TaskDeliveryRiskFactor.DEADLINE_IMMINENT);
        assertThat(response.getRiskFactors()).doesNotContain(TaskDeliveryRiskFactor.TASK_OVERDUE);
    }

    @Test
    @DisplayName("Unassigned unstaffable task is classified CRITICAL")
    void unassignedUnstaffable_classifiedCritical() {
        Task task = taskRepository.saveAndFlush(new Task("Unstaffable Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 4));

        // Emp1 only has proficiency 2, no one else has Java
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 2));

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.CRITICAL);
        assertThat(response.getRiskFactors()).contains(TaskDeliveryRiskFactor.UNASSIGNED_UNSTAFFABLE);
        assertThat(response.isAssigned()).isFalse();
        assertThat(response.getSuitableCandidateCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Unassigned task with zero suitable candidates due to overload is classified HIGH")
    void unassignedNoSuitableCandidate_classifiedHigh() {
        Task task = taskRepository.saveAndFlush(new Task("Task 1", "Desc", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 2));

        // Give emp1 the skill, but overload emp1
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));
        Task otherTask = taskRepository.saveAndFlush(new Task("Heavy Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 35, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(otherTask, emp1));
        // emp1 current hours = 35; task hours = 10; projected = 45 > 40 -> overloaded!

        // emp2 and emp3 don't have the skill
        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.HIGH);
        assertThat(response.getRiskFactors()).contains(TaskDeliveryRiskFactor.UNASSIGNED_NO_SUITABLE_CANDIDATE);
        assertThat(response.getSuitableCandidateCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Unassigned single point of failure with MEDIUM priority is classified MEDIUM")
    void unassignedSinglePointOfFailure_mediumPriority_classifiedMedium() {
        Task task = taskRepository.saveAndFlush(new Task("SPOF Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 2));

        // Only emp1 has the skill and available capacity
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.MEDIUM);
        assertThat(response.getRiskFactors()).contains(TaskDeliveryRiskFactor.UNASSIGNED_SINGLE_POINT_OF_FAILURE);
        assertThat(response.getSuitableCandidateCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Unassigned single point of failure with HIGH priority is classified HIGH")
    void unassignedSinglePointOfFailure_highPriority_classifiedHigh() {
        Task task = taskRepository.saveAndFlush(new Task("SPOF High Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 2));

        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.HIGH);
        assertThat(response.getRiskFactors()).contains(
                TaskDeliveryRiskFactor.UNASSIGNED_SINGLE_POINT_OF_FAILURE,
                TaskDeliveryRiskFactor.UNASSIGNED_HIGH_PRIORITY
        );
        assertThat(response.getSuitableCandidateCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Unassigned task with multiple suitable candidates and LOW priority is classified MEDIUM")
    void unassignedMultipleCandidates_lowPriority_classifiedMedium() {
        Task task = taskRepository.saveAndFlush(new Task("Buffer Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 5, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 2));

        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));
        userSkillRepository.saveAndFlush(new UserSkill(emp2, javaSkill, 3));

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.MEDIUM);
        assertThat(response.getSuitableCandidateCount()).isEqualTo(2);
        assertThat(response.getRiskFactors()).isEmpty();
    }

    @Test
    @DisplayName("Assigned task where assignee is overloaded is classified MEDIUM when not skill deficient or imminent")
    void assigneeOverloaded_classifiedMedium() {
        Task task = taskRepository.saveAndFlush(new Task("Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 10, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        Task heavy = taskRepository.saveAndFlush(new Task("Heavy", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.LOW, 35, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(heavy, emp1));
        // emp1 total = 45 > 40

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.MEDIUM);
        assertThat(response.getRiskFactors()).contains(TaskDeliveryRiskFactor.ASSIGNEE_OVERLOADED);
        assertThat(response.getAssignees().get(0).isOverloaded()).isTrue();
    }

    @Test
    @DisplayName("Assigned task where assignee is skill deficient is classified HIGH")
    void assigneeSkillDeficient_classifiedHigh() {
        Task task = taskRepository.saveAndFlush(new Task("Deficient Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 4));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 2)); // deficient

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.HIGH);
        assertThat(response.getRiskFactors()).contains(TaskDeliveryRiskFactor.ASSIGNEE_SKILL_DEFICIENT);
        assertThat(response.getAssignees().get(0).isFullyQualified()).isFalse();
        assertThat(response.getAssignees().get(0).getDeficientSkillsCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Assigned task where assignee is BOTH overloaded and skill deficient is classified CRITICAL")
    void assigneeOverloadedAndSkillDeficient_classifiedCritical() {
        Task task = taskRepository.saveAndFlush(new Task("Dual Issue Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 4));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 2)); // deficient

        Task heavy = taskRepository.saveAndFlush(new Task("Heavy", "Desc", TaskStatus.TODO, TaskPriority.LOW, 35, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(heavy, emp1)); // overloaded (45h)

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.CRITICAL);
        assertThat(response.getRiskFactors()).contains(
                TaskDeliveryRiskFactor.ASSIGNEE_OVERLOADED,
                TaskDeliveryRiskFactor.ASSIGNEE_SKILL_DEFICIENT
        );
    }

    @Test
    @DisplayName("Assignee near capacity (within 5 hours of threshold) triggers ASSIGNEE_NEAR_CAPACITY and MEDIUM risk")
    void assigneeNearCapacity_classifiedMedium() {
        Task task = taskRepository.saveAndFlush(new Task("Near Cap Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 36, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));
        // emp1 active hours = 36 >= (40 - 5 = 35) and not overloaded

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.MEDIUM);
        assertThat(response.getRiskFactors()).contains(TaskDeliveryRiskFactor.ASSIGNEE_NEAR_CAPACITY);
        assertThat(response.getRiskFactors()).doesNotContain(TaskDeliveryRiskFactor.ASSIGNEE_OVERLOADED);
    }

    @Test
    @DisplayName("Critical priority task with overloaded assignee is classified CRITICAL")
    void criticalPriorityWithOverloadedAssignee_classifiedCritical() {
        Task task = taskRepository.saveAndFlush(new Task("Crit Task", "Desc", TaskStatus.TODO, TaskPriority.CRITICAL, 10, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        Task heavy = taskRepository.saveAndFlush(new Task("Heavy", "Desc", TaskStatus.TODO, TaskPriority.LOW, 35, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(heavy, emp1));

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.CRITICAL);
        assertThat(response.getRiskFactors()).contains(TaskDeliveryRiskFactor.ASSIGNEE_OVERLOADED);
    }

    @Test
    @DisplayName("Critical priority task with imminent deadline is classified CRITICAL")
    void criticalPriorityWithImminentDeadline_classifiedCritical() {
        Task task = taskRepository.saveAndFlush(new Task("Crit Imminent", "Desc", TaskStatus.TODO, TaskPriority.CRITICAL, 10, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.CRITICAL);
        assertThat(response.getRiskFactors()).contains(TaskDeliveryRiskFactor.DEADLINE_IMMINENT);
    }

    @Test
    @DisplayName("Assigned task with all assignees fully qualified, ample time, not overloaded or near capacity is LOW risk")
    void healthyAssignedTask_classifiedLow() {
        Task task = taskRepository.saveAndFlush(new Task("Healthy Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(15)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 2));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.LOW);
        assertThat(response.getRiskFactors()).isEmpty();
        assertThat(response.getAssignees().get(0).isFullyQualified()).isTrue();
        assertThat(response.getAssignees().get(0).isOverloaded()).isFalse();
    }

    @Test
    @DisplayName("Exact capacity threshold is not overloaded")
    void exactCapacityThreshold_notOverloaded() {
        Task task = taskRepository.saveAndFlush(new Task("Exact Cap Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 40, LocalDate.now().plusDays(15)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        assertThat(response.getAssignees().get(0).isOverloaded()).isFalse();
        assertThat(response.getRiskFactors()).doesNotContain(TaskDeliveryRiskFactor.ASSIGNEE_OVERLOADED);
        assertThat(response.getRiskFactors()).contains(TaskDeliveryRiskFactor.ASSIGNEE_NEAR_CAPACITY);
    }

    @Test
    @DisplayName("Custom capacityThreshold and imminentDueDays parameters are properly respected")
    void customThresholds_respected() {
        Task task = taskRepository.saveAndFlush(new Task("Custom Params Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 25, LocalDate.now().plusDays(4)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        // Threshold = 20 (emp1 has 25 > 20 -> overloaded!)
        // ImminentDueDays = 5 (dueDate +4 <= +5 -> imminent!)
        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 20, 5);

        assertThat(response.getRiskFactors()).contains(
                TaskDeliveryRiskFactor.ASSIGNEE_OVERLOADED,
                TaskDeliveryRiskFactor.DEADLINE_IMMINENT
        );
        assertThat(response.getRiskLevel()).isEqualTo(DeliveryRiskLevel.HIGH);
    }

    @Test
    @DisplayName("Deterministic task list sorting: riskLevel ASC, priority DESC, dueDate ASC, hours DESC, id ASC")
    void deterministicTaskSorting() {
        Task lowRisk = taskRepository.saveAndFlush(new Task("Low Risk", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(20)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(lowRisk, emp1));

        Task medRisk = taskRepository.saveAndFlush(new Task("Med Risk", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 10, LocalDate.now().plusDays(2))); // imminent
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(medRisk, emp2));

        Task critRisk = taskRepository.saveAndFlush(new Task("Crit Risk", "D", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().minusDays(1))); // overdue

        List<TaskDeliveryRiskResponse> sorted = deliveryRiskService.getDeliveryRisk(null, null, null, 40, 3);

        assertThat(sorted).hasSize(3);
        assertThat(sorted.get(0).getTaskId()).isEqualTo(critRisk.getId());
        assertThat(sorted.get(0).getRiskLevel()).isEqualTo(DeliveryRiskLevel.CRITICAL);
        assertThat(sorted.get(1).getTaskId()).isEqualTo(medRisk.getId());
        assertThat(sorted.get(1).getRiskLevel()).isEqualTo(DeliveryRiskLevel.MEDIUM);
        assertThat(sorted.get(2).getTaskId()).isEqualTo(lowRisk.getId());
        assertThat(sorted.get(2).getRiskLevel()).isEqualTo(DeliveryRiskLevel.LOW);
    }

    @Test
    @DisplayName("Deterministic assignee sorting: overloaded DESC, fullyQualified ASC, employeeId ASC")
    void deterministicAssigneeSorting() {
        Task task = taskRepository.saveAndFlush(new Task("Multi Assignee Task", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 3));

        // Emp1: Qualified, overloaded (45h)
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));
        Task heavy = taskRepository.saveAndFlush(new Task("Heavy", "D", TaskStatus.TODO, TaskPriority.LOW, 35, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(heavy, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        // Emp2: Deficient (no skill), not overloaded (10h)
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp2));

        // Emp3: Qualified, not overloaded (10h)
        userSkillRepository.saveAndFlush(new UserSkill(emp3, javaSkill, 3));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp3));

        TaskDeliveryRiskResponse response = deliveryRiskService.getTaskDeliveryRisk(task.getId(), 40, 3);

        List<TaskAssigneeStatusDto> assignees = response.getAssignees();
        assertThat(assignees).hasSize(3);
        // Overloaded first: emp1
        assertThat(assignees.get(0).getEmployeeId()).isEqualTo(emp1.getId());
        // Deficient next: emp2
        assertThat(assignees.get(1).getEmployeeId()).isEqualTo(emp2.getId());
        // Qualified not overloaded last: emp3
        assertThat(assignees.get(2).getEmployeeId()).isEqualTo(emp3.getId());
    }

    @Test
    @DisplayName("Filters for riskLevel, priority, and assigned work correctly")
    void filtering_riskLevelPriorityAssigned() {
        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().minusDays(1))); // CRITICAL, unassigned
        Task t2 = taskRepository.saveAndFlush(new Task("T2", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(15))); // LOW, assigned
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp1));

        List<TaskDeliveryRiskResponse> criticalOnly = deliveryRiskService.getDeliveryRisk(DeliveryRiskLevel.CRITICAL, null, null, 40, 3);
        assertThat(criticalOnly).hasSize(1);
        assertThat(criticalOnly.get(0).getTaskId()).isEqualTo(t1.getId());

        List<TaskDeliveryRiskResponse> assignedOnly = deliveryRiskService.getDeliveryRisk(null, null, true, 40, 3);
        assertThat(assignedOnly).hasSize(1);
        assertThat(assignedOnly.get(0).getTaskId()).isEqualTo(t2.getId());

        List<TaskDeliveryRiskResponse> highPriorityOnly = deliveryRiskService.getDeliveryRisk(null, TaskPriority.HIGH, null, 40, 3);
        assertThat(highPriorityOnly).hasSize(1);
        assertThat(highPriorityOnly.get(0).getTaskId()).isEqualTo(t1.getId());
    }

    @Test
    @DisplayName("Portfolio summary computes correct counts and healthIndexScore")
    void portfolioSummary_computesCorrectCountsAndScore() {
        // 1 Overdue task -> CRITICAL
        taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().minusDays(1)));

        // 1 Imminent assigned task -> MEDIUM
        Task t2 = taskRepository.saveAndFlush(new Task("T2", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp1));

        // 1 Healthy assigned task -> LOW
        Task t3 = taskRepository.saveAndFlush(new Task("T3", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(15)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t3, emp2));

        PortfolioDeliveryHealthSummaryResponse summary = deliveryRiskService.getDeliveryRiskSummary(40, 3);

        assertThat(summary.getTotalActiveTasks()).isEqualTo(3);
        assertThat(summary.getCriticalRiskTasksCount()).isEqualTo(1);
        assertThat(summary.getHighRiskTasksCount()).isEqualTo(0);
        assertThat(summary.getMediumRiskTasksCount()).isEqualTo(1);
        assertThat(summary.getLowRiskTasksCount()).isEqualTo(1);
        assertThat(summary.getOverdueTasksCount()).isEqualTo(1);

        // health score = ((1 low + 1 med) / 3) * 100 = 66.67
        assertThat(summary.getHealthIndexScore()).isEqualTo(66.67);
    }

    @Test
    @DisplayName("Inactive tasks (COMPLETED, CANCELLED) throw IllegalArgumentException on drilldown")
    void inactiveTasks_throwIllegalArgumentException() {
        Task completed = taskRepository.saveAndFlush(new Task("Comp", "D", TaskStatus.COMPLETED, TaskPriority.LOW, 5, LocalDate.now()));
        Task cancelled = taskRepository.saveAndFlush(new Task("Canc", "D", TaskStatus.CANCELLED, TaskPriority.LOW, 5, LocalDate.now()));

        assertThatThrownBy(() -> deliveryRiskService.getTaskDeliveryRisk(completed.getId(), 40, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Task is not active");

        assertThatThrownBy(() -> deliveryRiskService.getTaskDeliveryRisk(cancelled.getId(), 40, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Task is not active");
    }

    @Test
    @DisplayName("Non-existent task throws ResourceNotFoundException")
    void nonExistentTask_throwsResourceNotFoundException() {
        assertThatThrownBy(() -> deliveryRiskService.getTaskDeliveryRisk(999999L, 40, 3))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Task not found with ID: 999999");
    }

    @Test
    @DisplayName("Validation fails on negative capacity threshold or zero imminent due days")
    void validation_failsOnInvalidArguments() {
        assertThatThrownBy(() -> deliveryRiskService.getDeliveryRisk(null, null, null, -1, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Capacity threshold must be non-negative");

        assertThatThrownBy(() -> deliveryRiskService.getDeliveryRiskSummary(40, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Imminent due days must be at least 1");

        assertThatThrownBy(() -> deliveryRiskService.getTaskDeliveryRisk(null, 40, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Task ID must not be null");
    }
}
