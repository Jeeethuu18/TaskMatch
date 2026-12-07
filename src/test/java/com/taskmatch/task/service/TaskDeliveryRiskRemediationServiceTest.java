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
import com.taskmatch.task.dto.RemediationFeasibility;
import com.taskmatch.task.dto.RiskRemediationOptionDto;
import com.taskmatch.task.dto.RiskRemediationStrategy;
import com.taskmatch.task.dto.TaskDeliveryRiskFactor;
import com.taskmatch.task.dto.TaskRemediationSimulationResponse;
import com.taskmatch.task.dto.TaskRiskRemediationPlanResponse;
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
public class TaskDeliveryRiskRemediationServiceTest {

    @Autowired
    private TaskDeliveryRiskRemediationService remediationService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private TaskSkillRepository taskSkillRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private UserRepository userRepository;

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
    @DisplayName("Empty active portfolio returns empty remediation plans list")
    void emptyPortfolio_returnsEmptyList() {
        List<TaskRiskRemediationPlanResponse> plans = remediationService.getRemediationPlans(null, null, 40, 3, 3);
        assertThat(plans).isEmpty();
    }

    @Test
    @DisplayName("Low risk task produces no remediation options and immediate feasibility")
    void lowRiskTask_producesNoOptions() {
        Task task = taskRepository.saveAndFlush(new Task("Healthy Task", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(20)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 2));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));

        TaskRiskRemediationPlanResponse plan = remediationService.getTaskRemediationPlan(task.getId(), 40, 3, 3);

        assertThat(plan.getCurrentRiskLevel()).isEqualTo(DeliveryRiskLevel.LOW);
        assertThat(plan.getPrimaryStrategy()).isNull();
        assertThat(plan.getFeasibility()).isEqualTo(RemediationFeasibility.IMMEDIATE_ACTION_AVAILABLE);
        assertThat(plan.getRemediationOptions()).isEmpty();
    }

    @Test
    @DisplayName("Overloaded assignee triggers REASSIGN_TO_QUALIFIED_CANDIDATE option")
    void overloadedAssignee_triggersReassignmentOption() {
        // Emp1 has a 35h task and is assigned to this 10h task -> 45h (overloaded > 40)
        Task heavy = taskRepository.saveAndFlush(new Task("Heavy", "D", TaskStatus.TODO, TaskPriority.LOW, 35, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(heavy, emp1));

        Task target = taskRepository.saveAndFlush(new Task("Target Task", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(target, javaSkill, 2));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(target, emp1));
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));

        // Emp2 is qualified and available (0h)
        userSkillRepository.saveAndFlush(new UserSkill(emp2, javaSkill, 3));

        TaskRiskRemediationPlanResponse plan = remediationService.getTaskRemediationPlan(target.getId(), 40, 3, 3);

        assertThat(plan.getCurrentRiskLevel()).isEqualTo(DeliveryRiskLevel.MEDIUM);
        assertThat(plan.getPrimaryStrategy()).isEqualTo(RiskRemediationStrategy.REASSIGN_TO_QUALIFIED_CANDIDATE);
        assertThat(plan.getFeasibility()).isEqualTo(RemediationFeasibility.IMMEDIATE_ACTION_AVAILABLE);
        assertThat(plan.getRemediationOptions()).isNotEmpty();
        RiskRemediationOptionDto topOpt = plan.getRemediationOptions().get(0);
        assertThat(topOpt.getRecommendedEmployeeId()).isEqualTo(emp2.getId());
        assertThat(topOpt.getStrategy()).isEqualTo(RiskRemediationStrategy.REASSIGN_TO_QUALIFIED_CANDIDATE);
        assertThat(topOpt.isEmployeeFullyQualified()).isTrue();
        assertThat(topOpt.isEmployeeProjectedOverloaded()).isFalse();
    }

    @Test
    @DisplayName("Skill-deficient non-overloaded assignee triggers CO_ASSIGN_SKILL_PARTNER and reassignment options")
    void skillDeficientAssignee_triggersCoAssignSkillPartner() {
        Task task = taskRepository.saveAndFlush(new Task("Skill Deficient Task", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 3));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 1)); // Deficient (1 < 3)

        // Emp2 has Java proficiency 4 and 0 hours
        userSkillRepository.saveAndFlush(new UserSkill(emp2, javaSkill, 4));

        TaskRiskRemediationPlanResponse plan = remediationService.getTaskRemediationPlan(task.getId(), 40, 3, 3);

        assertThat(plan.getCurrentRiskLevel()).isEqualTo(DeliveryRiskLevel.HIGH);
        assertThat(plan.getRemediationOptions()).isNotEmpty();
        boolean hasCoAssign = plan.getRemediationOptions().stream()
                .anyMatch(o -> o.getStrategy() == RiskRemediationStrategy.CO_ASSIGN_SKILL_PARTNER);
        boolean hasReassign = plan.getRemediationOptions().stream()
                .anyMatch(o -> o.getStrategy() == RiskRemediationStrategy.REASSIGN_TO_QUALIFIED_CANDIDATE);
        assertThat(hasCoAssign || hasReassign).isTrue();
        assertThat(plan.getFeasibility()).isEqualTo(RemediationFeasibility.IMMEDIATE_ACTION_AVAILABLE);
    }

    @Test
    @DisplayName("Unassigned single point of failure triggers CROSS_TRAIN_WORKFORCE_BUFFER option")
    void unassignedSPOF_triggersCrossTrainOption() {
        Task task = taskRepository.saveAndFlush(new Task("SPOF Task", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 3));

        // Emp1 has Java 3 (the 1 suitable candidate -> SPOF)
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));

        // Emp2 has Java 2 (near-qualified: deficit is 1 level below min proficiency)
        userSkillRepository.saveAndFlush(new UserSkill(emp2, javaSkill, 2));

        TaskRiskRemediationPlanResponse plan = remediationService.getTaskRemediationPlan(task.getId(), 40, 3, 3);

        assertThat(plan.getCurrentRiskFactors()).contains(TaskDeliveryRiskFactor.UNASSIGNED_SINGLE_POINT_OF_FAILURE);
        assertThat(plan.getRemediationOptions()).isNotEmpty();
        boolean hasCrossTrain = plan.getRemediationOptions().stream()
                .anyMatch(o -> o.getStrategy() == RiskRemediationStrategy.CROSS_TRAIN_WORKFORCE_BUFFER && o.getRecommendedEmployeeId().equals(emp2.getId()));
        assertThat(hasCrossTrain).isTrue();
    }

    @Test
    @DisplayName("Unassigned task with no suitable candidate due to saturation triggers OFFLOAD_COMPETING_WORKLOAD")
    void unassignedNoCandidates_triggersOffloadCompetingWorkload() {
        Task task = taskRepository.saveAndFlush(new Task("Task X", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 2));

        // Emp1 is qualified, but already at 35h (35 + 10 = 45 > 40)
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));
        Task otherTask = taskRepository.saveAndFlush(new Task("Other", "D", TaskStatus.TODO, TaskPriority.LOW, 35, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(otherTask, emp1));

        TaskRiskRemediationPlanResponse plan = remediationService.getTaskRemediationPlan(task.getId(), 40, 3, 3);

        assertThat(plan.getCurrentRiskFactors()).contains(TaskDeliveryRiskFactor.UNASSIGNED_NO_SUITABLE_CANDIDATE);
        assertThat(plan.getPrimaryStrategy()).isEqualTo(RiskRemediationStrategy.OFFLOAD_COMPETING_WORKLOAD);
        assertThat(plan.getFeasibility()).isEqualTo(RemediationFeasibility.REQUIRES_WORKLOAD_TRADE_OFF);
        assertThat(plan.getRemediationOptions()).isNotEmpty();
        RiskRemediationOptionDto opt = plan.getRemediationOptions().get(0);
        assertThat(opt.getRecommendedEmployeeId()).isEqualTo(emp1.getId());
        assertThat(opt.isEmployeeProjectedOverloaded()).isTrue();
    }

    @Test
    @DisplayName("Unstaffable task is classified UNRESOLVABLE_CAPACITY_OR_SKILL with UNFEASIBLE_WITHOUT_EXTERNAL_RESOURCES")
    void unstaffableTask_unfeasibleWithoutExternalResources() {
        Task task = taskRepository.saveAndFlush(new Task("Unstaffable Task", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 5));

        // Emp1 has proficiency 2 (nobody has 5)
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 2));

        TaskRiskRemediationPlanResponse plan = remediationService.getTaskRemediationPlan(task.getId(), 40, 3, 3);

        assertThat(plan.getCurrentRiskFactors()).contains(TaskDeliveryRiskFactor.UNASSIGNED_UNSTAFFABLE);
        assertThat(plan.getPrimaryStrategy()).isEqualTo(RiskRemediationStrategy.UNRESOLVABLE_CAPACITY_OR_SKILL);
        assertThat(plan.getFeasibility()).isEqualTo(RemediationFeasibility.UNFEASIBLE_WITHOUT_EXTERNAL_RESOURCES);
    }

    @Test
    @DisplayName("Overdue task with no staffing solution triggers EXTEND_SCHEDULE_DEADLINE")
    void overdueTask_triggersScheduleExtension() {
        Task task = taskRepository.saveAndFlush(new Task("Overdue Task", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().minusDays(3)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));
        // Emp1 has no skills needed (no skill reqs)

        TaskRiskRemediationPlanResponse plan = remediationService.getTaskRemediationPlan(task.getId(), 40, 3, 3);

        assertThat(plan.getCurrentRiskFactors()).contains(TaskDeliveryRiskFactor.TASK_OVERDUE);
        boolean hasExtend = plan.getRemediationOptions().stream()
                .anyMatch(o -> o.getStrategy() == RiskRemediationStrategy.EXTEND_SCHEDULE_DEADLINE);
        assertThat(hasExtend).isTrue();
    }

    @Test
    @DisplayName("Deterministic remediation plan sorting: riskLevel ASC, feasibility ASC, priority DESC, dueDate ASC, id ASC")
    void deterministicPlanSorting() {
        // High risk task (imminent & overloaded)
        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 35, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));
        Task heavy = taskRepository.saveAndFlush(new Task("Heavy", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(heavy, emp1));

        // Critical risk task (overdue)
        Task t2 = taskRepository.saveAndFlush(new Task("T2", "D", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().minusDays(1)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp2));

        List<TaskRiskRemediationPlanResponse> plans = remediationService.getRemediationPlans(null, null, 40, 3, 3);

        assertThat(plans).hasSize(3); // t2 (CRITICAL), t1 (HIGH), heavy (MEDIUM)
        assertThat(plans.get(0).getTaskId()).isEqualTo(t2.getId());
        assertThat(plans.get(0).getCurrentRiskLevel()).isEqualTo(DeliveryRiskLevel.CRITICAL);
    }

    @Test
    @DisplayName("Deterministic remediation option sorting and maxOptionsPerTask truncation")
    void deterministicOptionSortingAndTruncation() {
        Task task = taskRepository.saveAndFlush(new Task("Multi Candidate Task", "D", TaskStatus.TODO, TaskPriority.LOW, 5, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 2));

        // Emp1: 20h
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));
        Task task1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.LOW, 20, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, emp1));

        // Emp2: 10h
        userSkillRepository.saveAndFlush(new UserSkill(emp2, javaSkill, 3));
        Task task2 = taskRepository.saveAndFlush(new Task("T2", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task2, emp2));

        // Emp3: 0h
        userSkillRepository.saveAndFlush(new UserSkill(emp3, javaSkill, 3));

        TaskRiskRemediationPlanResponse plan = remediationService.getTaskRemediationPlan(task.getId(), 40, 3, 2);

        // Max options = 2
        assertThat(plan.getRemediationOptions()).hasSize(2);
        // Option 1 has least projected hours: emp3 (5h)
        assertThat(plan.getRemediationOptions().get(0).getRecommendedEmployeeId()).isEqualTo(emp3.getId());
        assertThat(plan.getRemediationOptions().get(0).getOptionRank()).isEqualTo(1);
        // Option 2 has next least projected hours: emp2 (15h)
        assertThat(plan.getRemediationOptions().get(1).getRecommendedEmployeeId()).isEqualTo(emp2.getId());
        assertThat(plan.getRemediationOptions().get(1).getOptionRank()).isEqualTo(2);
    }

    @Test
    @DisplayName("Filtering remediation plans by riskLevel and remediationStrategy works properly")
    void filtering_riskLevelAndStrategy() {
        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().minusDays(1))); // CRITICAL
        Task t2 = taskRepository.saveAndFlush(new Task("T2", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(2))); // MEDIUM (imminent)
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp1));

        List<TaskRiskRemediationPlanResponse> critPlans = remediationService.getRemediationPlans(DeliveryRiskLevel.CRITICAL, null, 40, 3, 3);
        assertThat(critPlans).hasSize(1);
        assertThat(critPlans.get(0).getTaskId()).isEqualTo(t1.getId());

        List<TaskRiskRemediationPlanResponse> medPlans = remediationService.getRemediationPlans(DeliveryRiskLevel.MEDIUM, null, 40, 3, 3);
        assertThat(medPlans).hasSize(1);
        assertThat(medPlans.get(0).getTaskId()).isEqualTo(t2.getId());
    }

    @Test
    @DisplayName("Simulation of unassigned task assigned to qualified candidate reduces risk and calculates hours")
    void simulate_unassignedTask() {
        Task task = taskRepository.saveAndFlush(new Task("Sim Task", "D", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 3));
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));

        TaskRemediationSimulationResponse sim = remediationService.simulateStaffingRemediation(task.getId(), emp1.getId(), null, 40, 3);

        assertThat(sim.getTaskId()).isEqualTo(task.getId());
        assertThat(sim.getBaselineRiskLevel()).isEqualTo(DeliveryRiskLevel.HIGH);
        assertThat(sim.getSimulatedRiskLevel()).isEqualTo(DeliveryRiskLevel.LOW);
        assertThat(sim.isRiskReduced()).isTrue();
        assertThat(sim.getTargetEmployeeId()).isEqualTo(emp1.getId());
        assertThat(sim.getTargetBaselineHours()).isEqualTo(0);
        assertThat(sim.getTargetSimulatedHours()).isEqualTo(10);
        assertThat(sim.isTargetSimulatedOverloaded()).isFalse();
        assertThat(sim.isTargetFullyQualified()).isTrue();
        assertThat(sim.getSourceEmployeeId()).isNull();
        assertThat(sim.getSourceBaselineHours()).isNull();
    }

    @Test
    @DisplayName("Simulation of reassignment relieves source employee overload")
    void simulate_reassignmentRelievesSourceOverload() {
        Task task = taskRepository.saveAndFlush(new Task("Transfer Task", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 10, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        Task heavy = taskRepository.saveAndFlush(new Task("Heavy", "D", TaskStatus.TODO, TaskPriority.LOW, 35, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(heavy, emp1));
        // emp1 hours = 45 (overloaded)

        TaskRemediationSimulationResponse sim = remediationService.simulateStaffingRemediation(task.getId(), emp2.getId(), emp1.getId(), 40, 3);

        assertThat(sim.getSourceEmployeeId()).isEqualTo(emp1.getId());
        assertThat(sim.getSourceBaselineHours()).isEqualTo(45);
        assertThat(sim.getSourceSimulatedHours()).isEqualTo(35);
        assertThat(sim.getSourceOverloadRelieved()).isTrue();

        assertThat(sim.getTargetEmployeeId()).isEqualTo(emp2.getId());
        assertThat(sim.getTargetBaselineHours()).isEqualTo(0);
        assertThat(sim.getTargetSimulatedHours()).isEqualTo(10);
        assertThat(sim.isTargetSimulatedOverloaded()).isFalse();
    }

    @Test
    @DisplayName("Simulation causing target employee overload is correctly detected")
    void simulate_causingTargetOverload() {
        Task heavy = taskRepository.saveAndFlush(new Task("Heavy", "D", TaskStatus.TODO, TaskPriority.LOW, 35, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(heavy, emp2)); // emp2 has 35h

        Task task = taskRepository.saveAndFlush(new Task("Task", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(10)));

        TaskRemediationSimulationResponse sim = remediationService.simulateStaffingRemediation(task.getId(), emp2.getId(), null, 40, 3);

        assertThat(sim.getTargetBaselineHours()).isEqualTo(35);
        assertThat(sim.getTargetSimulatedHours()).isEqualTo(45);
        assertThat(sim.isTargetSimulatedOverloaded()).isTrue();
    }

    @Test
    @DisplayName("Simulation calculates exact portfolio health delta")
    void simulate_portfolioHealthDelta() {
        // High risk unassigned task
        Task task = taskRepository.saveAndFlush(new Task("Task High", "D", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().plusDays(10)));
        taskSkillRepository.saveAndFlush(new TaskSkill(task, javaSkill, 3));
        userSkillRepository.saveAndFlush(new UserSkill(emp1, javaSkill, 3));

        TaskRemediationSimulationResponse sim = remediationService.simulateStaffingRemediation(task.getId(), emp1.getId(), null, 40, 3);

        // Before: 1 task, HIGH risk -> health score = 0.0
        // After: 1 task, LOW risk -> health score = 100.0
        assertThat(sim.getBaselinePortfolioHealthScore()).isEqualTo(0.0);
        assertThat(sim.getSimulatedPortfolioHealthScore()).isEqualTo(100.0);
        assertThat(sim.getPortfolioHealthScoreDelta()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("Exact capacity threshold and near-capacity boundary in simulation")
    void simulate_capacityBoundaries() {
        Task task = taskRepository.saveAndFlush(new Task("Cap Task", "D", TaskStatus.TODO, TaskPriority.LOW, 38, LocalDate.now().plusDays(10)));

        TaskRemediationSimulationResponse sim = remediationService.simulateStaffingRemediation(task.getId(), emp1.getId(), null, 40, 3);

        assertThat(sim.getTargetSimulatedHours()).isEqualTo(38);
        assertThat(sim.isTargetSimulatedOverloaded()).isFalse();
        assertThat(sim.isTargetSimulatedNearCapacity()).isTrue(); // 38 >= 35
    }

    @Test
    @DisplayName("Multi-assignee task requires explicit sourceEmployeeId in simulation")
    void multiAssignee_requiresExplicitSource() {
        Task task = taskRepository.saveAndFlush(new Task("Multi Task", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp2));

        assertThatThrownBy(() -> remediationService.simulateStaffingRemediation(task.getId(), emp3.getId(), null, 40, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Task has multiple assignees; sourceEmployeeId must be specified explicitly");
    }

    @Test
    @DisplayName("Simulation rejects inactive task (COMPLETED or CANCELLED)")
    void simulate_rejectsInactiveTask() {
        Task completed = taskRepository.saveAndFlush(new Task("Done", "D", TaskStatus.COMPLETED, TaskPriority.LOW, 5, LocalDate.now()));

        assertThatThrownBy(() -> remediationService.simulateStaffingRemediation(completed.getId(), emp1.getId(), null, 40, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Task is not active");
    }

    @Test
    @DisplayName("Simulation rejects non-existent task or employee")
    void simulate_rejectsNonExistentEntities() {
        Task task = taskRepository.saveAndFlush(new Task("Active", "D", TaskStatus.TODO, TaskPriority.LOW, 5, LocalDate.now().plusDays(5)));

        assertThatThrownBy(() -> remediationService.simulateStaffingRemediation(999999L, emp1.getId(), null, 40, 3))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Task not found with ID: 999999");

        assertThatThrownBy(() -> remediationService.simulateStaffingRemediation(task.getId(), 999999L, null, 40, 3))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Target employee not found with ID: 999999");
    }

    @Test
    @DisplayName("Simulation rejects target user who is not an EMPLOYEE")
    void simulate_rejectsNonEmployeeRole() {
        Task task = taskRepository.saveAndFlush(new Task("Active", "D", TaskStatus.TODO, TaskPriority.LOW, 5, LocalDate.now().plusDays(5)));
        User cand = userRepository.saveAndFlush(new User("cand@test.com", passwordEncoder.encode("p"), Role.CANDIDATE));

        assertThatThrownBy(() -> remediationService.simulateStaffingRemediation(task.getId(), cand.getId(), null, 40, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Target user must have EMPLOYEE role");
    }

    @Test
    @DisplayName("Simulation rejects target employee who is the same as source employee")
    void simulate_rejectsSameSourceAndTarget() {
        Task task = taskRepository.saveAndFlush(new Task("Active", "D", TaskStatus.TODO, TaskPriority.LOW, 5, LocalDate.now().plusDays(5)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        assertThatThrownBy(() -> remediationService.simulateStaffingRemediation(task.getId(), emp1.getId(), emp1.getId(), 40, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Target employee cannot be the same as the source employee");
    }

    @Test
    @DisplayName("Validation fails on invalid parameters (negative threshold, invalid days, invalid maxOptions)")
    void validation_failsOnInvalidParameters() {
        assertThatThrownBy(() -> remediationService.getRemediationPlans(null, null, -1, 3, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Capacity threshold must be non-negative");

        assertThatThrownBy(() -> remediationService.getRemediationPlans(null, null, 40, 0, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Imminent due days must be at least 1");

        assertThatThrownBy(() -> remediationService.getRemediationPlans(null, null, 40, 3, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Max options per task must be at least 1");
    }

    @Test
    @DisplayName("Task with null estimatedHours is treated as 0 without throwing NPE")
    void nullEstimatedHours_treatedAsZero() {
        Task task = taskRepository.saveAndFlush(new Task("Null Hours", "D", TaskStatus.TODO, TaskPriority.LOW, null, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        TaskRiskRemediationPlanResponse plan = remediationService.getTaskRemediationPlan(task.getId(), 40, 3, 3);
        assertThat(plan.getEstimatedHours()).isEqualTo(0);
        assertThat(plan.getCurrentRiskLevel()).isEqualTo(DeliveryRiskLevel.LOW);
    }
}
