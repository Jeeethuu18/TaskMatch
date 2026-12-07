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
import com.taskmatch.task.dto.BlockingSkillDto;
import com.taskmatch.task.dto.SkillCoverageDetailResponse;
import com.taskmatch.task.dto.SkillCoverageResponse;
import com.taskmatch.task.dto.SkillCoverageStatus;
import com.taskmatch.task.dto.SkillCoverageSummaryResponse;
import com.taskmatch.task.dto.SkillDemandingTaskDto;
import com.taskmatch.task.dto.SkillSupplyingEmployeeDto;
import com.taskmatch.task.dto.UnstaffableTaskResponse;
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
class TaskSkillCoverageServiceTest {

    @Autowired
    private TaskSkillCoverageService coverageService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskSkillRepository taskSkillRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User employee1;
    private User employee2;
    private User employee3;
    private Skill javaSkill;
    private Skill springSkill;
    private Skill dockerSkill;
    private Skill pythonSkill;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskSkillRepository.deleteAll();
        userSkillRepository.deleteAll();
        taskRepository.deleteAll();
        skillRepository.deleteAll();
        skillRepository.flush();
        userRepository.deleteAll();

        employee1 = userRepository.save(new User("emp1@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        employee2 = userRepository.save(new User("emp2@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        employee3 = userRepository.save(new User("emp3@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));

        javaSkill = skillRepository.save(new Skill("Java"));
        springSkill = skillRepository.save(new Skill("Spring"));
        dockerSkill = skillRepository.save(new Skill("Docker"));
        pythonSkill = skillRepository.save(new Skill("Python"));
    }

    @Nested
    @DisplayName("Skill Coverage Tests")
    class SkillCoverageTests {

        @Test
        @DisplayName("Should return empty list when no active tasks exist")
        void shouldReturnEmptyWhenNoActiveTasks() {
            // Only a completed task
            Task comp = taskRepository.save(new Task("Done", "D", TaskStatus.COMPLETED, TaskPriority.LOW, 10, null));
            taskSkillRepository.save(new TaskSkill(comp, javaSkill, 3));

            List<SkillCoverageResponse> coverage = coverageService.getSkillCoverage(40, null);
            assertThat(coverage).isEmpty();
        }

        @Test
        @DisplayName("Should return empty list when active tasks have no TaskSkills")
        void shouldReturnEmptyWhenActiveTasksHaveNoSkills() {
            taskRepository.save(new Task("Task without skill", "D", TaskStatus.TODO, TaskPriority.LOW, 10, null));

            List<SkillCoverageResponse> coverage = coverageService.getSkillCoverage(40, null);
            assertThat(coverage).isEmpty();
        }

        @Test
        @DisplayName("Should classify skill as UNCOVERED when zero employees possess it")
        void shouldClassifyAsUncovered() {
            Task task = taskRepository.save(new Task("Java Task", "D", TaskStatus.TODO, TaskPriority.HIGH, 15, null));
            taskSkillRepository.save(new TaskSkill(task, javaSkill, 3));

            List<SkillCoverageResponse> coverage = coverageService.getSkillCoverage(40, null);

            assertThat(coverage).hasSize(1);
            SkillCoverageResponse resp = coverage.get(0);
            assertThat(resp.getSkillId()).isEqualTo(javaSkill.getId());
            assertThat(resp.getCoverageStatus()).isEqualTo(SkillCoverageStatus.UNCOVERED);
            assertThat(resp.getTotalSkilledEmployeesCount()).isEqualTo(0);
            assertThat(resp.getQualifiedEmployeesCount()).isEqualTo(0);
            assertThat(resp.getAvailableQualifiedEmployeesCount()).isEqualTo(0);
            assertThat(resp.getTotalAvailableCapacityHours()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should classify skill as SKILL_DEFICIENT when employees possess it but none meet proficiency")
        void shouldClassifyAsSkillDeficient() {
            Task task = taskRepository.save(new Task("Java Task", "D", TaskStatus.TODO, TaskPriority.HIGH, 15, null));
            taskSkillRepository.save(new TaskSkill(task, javaSkill, 4));

            // employee1 and employee2 have Java 2 (< 4)
            userSkillRepository.save(new UserSkill(employee1, javaSkill, 2));
            userSkillRepository.save(new UserSkill(employee2, javaSkill, 2));

            List<SkillCoverageResponse> coverage = coverageService.getSkillCoverage(40, null);

            assertThat(coverage).hasSize(1);
            SkillCoverageResponse resp = coverage.get(0);
            assertThat(resp.getCoverageStatus()).isEqualTo(SkillCoverageStatus.SKILL_DEFICIENT);
            assertThat(resp.getTotalSkilledEmployeesCount()).isEqualTo(2);
            assertThat(resp.getQualifiedEmployeesCount()).isEqualTo(0);
            assertThat(resp.getAvailableQualifiedEmployeesCount()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should classify skill as CAPACITY_CONSTRAINED when qualified employees exist but all are overloaded")
        void shouldClassifyAsCapacityConstrained() {
            Task task = taskRepository.save(new Task("Java Task", "D", TaskStatus.TODO, TaskPriority.HIGH, 15, null));
            taskSkillRepository.save(new TaskSkill(task, javaSkill, 3));

            // employee1 has Java 4 (qualified)
            userSkillRepository.save(new UserSkill(employee1, javaSkill, 4));

            // Overload employee1 with 45 hours
            Task task45 = taskRepository.save(new Task("Big Task", "D", TaskStatus.IN_PROGRESS, TaskPriority.CRITICAL, 45, null));
            taskAssignmentRepository.save(new TaskAssignment(task45, employee1));

            List<SkillCoverageResponse> coverage = coverageService.getSkillCoverage(40, null);

            assertThat(coverage).hasSize(1);
            SkillCoverageResponse resp = coverage.get(0);
            assertThat(resp.getCoverageStatus()).isEqualTo(SkillCoverageStatus.CAPACITY_CONSTRAINED);
            assertThat(resp.getQualifiedEmployeesCount()).isEqualTo(1);
            assertThat(resp.getAvailableQualifiedEmployeesCount()).isEqualTo(0);
            assertThat(resp.getTotalAvailableCapacityHours()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should classify skill as FULL_COVERAGE when qualified employee has available capacity")
        void shouldClassifyAsFullCoverage() {
            Task task = taskRepository.save(new Task("Java Task", "D", TaskStatus.TODO, TaskPriority.HIGH, 15, null));
            taskSkillRepository.save(new TaskSkill(task, javaSkill, 3));

            // employee1 has Java 4 and only 10 hours of active work (threshold 40)
            userSkillRepository.save(new UserSkill(employee1, javaSkill, 4));
            Task task10 = taskRepository.save(new Task("Small Task", "D", TaskStatus.TODO, TaskPriority.LOW, 10, null));
            taskAssignmentRepository.save(new TaskAssignment(task10, employee1));

            List<SkillCoverageResponse> coverage = coverageService.getSkillCoverage(40, null);

            assertThat(coverage).hasSize(1);
            SkillCoverageResponse resp = coverage.get(0);
            assertThat(resp.getCoverageStatus()).isEqualTo(SkillCoverageStatus.FULL_COVERAGE);
            assertThat(resp.getQualifiedEmployeesCount()).isEqualTo(1);
            assertThat(resp.getAvailableQualifiedEmployeesCount()).isEqualTo(1);
            assertThat(resp.getTotalAvailableCapacityHours()).isEqualTo(30); // 40 - 10 = 30
        }

        @Test
        @DisplayName("Should treat exact capacity threshold of 40 as not overloaded")
        void shouldTreatExactThresholdAsNotOverloaded() {
            Task task = taskRepository.save(new Task("Java Task", "D", TaskStatus.TODO, TaskPriority.HIGH, 15, null));
            taskSkillRepository.save(new TaskSkill(task, javaSkill, 3));

            userSkillRepository.save(new UserSkill(employee1, javaSkill, 4));
            Task task40 = taskRepository.save(new Task("40h Task", "D", TaskStatus.TODO, TaskPriority.LOW, 40, null));
            taskAssignmentRepository.save(new TaskAssignment(task40, employee1));

            List<SkillCoverageResponse> coverage = coverageService.getSkillCoverage(40, null);

            assertThat(coverage.get(0).getCoverageStatus()).isEqualTo(SkillCoverageStatus.FULL_COVERAGE);
            assertThat(coverage.get(0).getAvailableQualifiedEmployeesCount()).isEqualTo(1);
            assertThat(coverage.get(0).getTotalAvailableCapacityHours()).isEqualTo(0); // 40 - 40 = 0
        }

        @Test
        @DisplayName("Should handle custom capacityThreshold and throw on negative threshold")
        void shouldHandleCustomThresholdAndValidateNegative() {
            assertThatThrownBy(() -> coverageService.getSkillCoverage(-1, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Capacity threshold must be non-negative");

            Task task = taskRepository.save(new Task("Java Task", "D", TaskStatus.TODO, TaskPriority.HIGH, 15, null));
            taskSkillRepository.save(new TaskSkill(task, javaSkill, 3));
            userSkillRepository.save(new UserSkill(employee1, javaSkill, 3));

            // With custom threshold 20:
            List<SkillCoverageResponse> coverage = coverageService.getSkillCoverage(20, null);
            assertThat(coverage.get(0).getTotalAvailableCapacityHours()).isEqualTo(20);
        }

        @Test
        @DisplayName("Should evaluate multiple tasks requiring same skill with different proficiencies without double-counting")
        void shouldEvaluateMultipleTasksWithDifferentProficiencies() {
            // Task A requires Java 3 (10h)
            Task taskA = taskRepository.save(new Task("Task A", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 10, null));
            taskSkillRepository.save(new TaskSkill(taskA, javaSkill, 3));

            // Task B requires Java 5 (20h)
            Task taskB = taskRepository.save(new Task("Task B", "D", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 20, null));
            taskSkillRepository.save(new TaskSkill(taskB, javaSkill, 5));

            // employee1 has Java 3 -> qualifies for Task A, but NOT Task B
            userSkillRepository.save(new UserSkill(employee1, javaSkill, 3));

            // employee2 has Java 5 -> qualifies for BOTH Task A and Task B
            userSkillRepository.save(new UserSkill(employee2, javaSkill, 5));

            List<SkillCoverageResponse> coverage = coverageService.getSkillCoverage(40, null);

            assertThat(coverage).hasSize(1);
            SkillCoverageResponse resp = coverage.get(0);
            assertThat(resp.getDemandedTaskCount()).isEqualTo(2);
            assertThat(resp.getDemandedEstimatedHours()).isEqualTo(30);
            assertThat(resp.getMinProficiencyDemanded()).isEqualTo(3);
            assertThat(resp.getMaxProficiencyDemanded()).isEqualTo(5);
            assertThat(resp.getTotalSkilledEmployeesCount()).isEqualTo(2);
            // Both employee1 and employee2 qualify for at least one requirement
            assertThat(resp.getQualifiedEmployeesCount()).isEqualTo(2);
            assertThat(resp.getAvailableQualifiedEmployeesCount()).isEqualTo(2);
            // Available capacity: employee1 (40) + employee2 (40) = 80 (not double-counted!)
            assertThat(resp.getTotalAvailableCapacityHours()).isEqualTo(80);
            assertThat(resp.getCoverageStatus()).isEqualTo(SkillCoverageStatus.FULL_COVERAGE);
        }

        @Test
        @DisplayName("Should treat null estimatedHours as 0")
        void shouldTreatNullEstimatedHoursAsZero() {
            Task task = taskRepository.save(new Task("Null Hours", "D", TaskStatus.TODO, TaskPriority.LOW, null, null));
            taskSkillRepository.save(new TaskSkill(task, javaSkill, 2));

            List<SkillCoverageResponse> coverage = coverageService.getSkillCoverage(40, null);
            assertThat(coverage.get(0).getDemandedEstimatedHours()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should sort skills deterministically: UNCOVERED -> SKILL_DEFICIENT -> CAPACITY_CONSTRAINED -> FULL_COVERAGE")
        void shouldSortSkillsDeterministically() {
            Task t1 = taskRepository.save(new Task("T1", "D", TaskStatus.TODO, TaskPriority.LOW, 10, null));
            taskSkillRepository.save(new TaskSkill(t1, javaSkill, 3)); // will be FULL_COVERAGE

            Task t2 = taskRepository.save(new Task("T2", "D", TaskStatus.TODO, TaskPriority.LOW, 10, null));
            taskSkillRepository.save(new TaskSkill(t2, springSkill, 3)); // will be UNCOVERED

            Task t3 = taskRepository.save(new Task("T3", "D", TaskStatus.TODO, TaskPriority.LOW, 10, null));
            taskSkillRepository.save(new TaskSkill(t3, dockerSkill, 5)); // will be SKILL_DEFICIENT

            userSkillRepository.save(new UserSkill(employee1, javaSkill, 4)); // qualifies for Java
            userSkillRepository.save(new UserSkill(employee2, dockerSkill, 2)); // deficient for Docker (2 < 5)

            List<SkillCoverageResponse> coverage = coverageService.getSkillCoverage(40, null);

            assertThat(coverage).hasSize(3);
            assertThat(coverage.get(0).getSkillId()).isEqualTo(springSkill.getId());
            assertThat(coverage.get(0).getCoverageStatus()).isEqualTo(SkillCoverageStatus.UNCOVERED);

            assertThat(coverage.get(1).getSkillId()).isEqualTo(dockerSkill.getId());
            assertThat(coverage.get(1).getCoverageStatus()).isEqualTo(SkillCoverageStatus.SKILL_DEFICIENT);

            assertThat(coverage.get(2).getSkillId()).isEqualTo(javaSkill.getId());
            assertThat(coverage.get(2).getCoverageStatus()).isEqualTo(SkillCoverageStatus.FULL_COVERAGE);
        }
    }

    @Nested
    @DisplayName("Skill Coverage Summary Tests")
    class SkillCoverageSummaryTests {

        @Test
        @DisplayName("Should return 0 percentage when there are 0 active tasks")
        void shouldReturnZeroPercentageWhenNoActiveTasks() {
            SkillCoverageSummaryResponse summary = coverageService.getSkillCoverageSummary(40);

            assertThat(summary.getTotalActiveTasks()).isEqualTo(0);
            assertThat(summary.getUnstaffableTasksCount()).isEqualTo(0);
            assertThat(summary.getUnstaffableTasksPercentage()).isEqualTo(0.0);
        }

        @Test
        @DisplayName("Should accurately summarize active tasks, demanded skills, coverage categories, and unstaffable tasks")
        void shouldAccuratelySummarize() {
            // Task 1: Java 3 (employee1 has Java 4 -> staffable, FULL_COVERAGE)
            Task t1 = taskRepository.save(new Task("T1", "D", TaskStatus.TODO, TaskPriority.LOW, 10, null));
            taskSkillRepository.save(new TaskSkill(t1, javaSkill, 3));
            userSkillRepository.save(new UserSkill(employee1, javaSkill, 4));

            // Task 2: Spring 4 (no one has Spring -> unstaffable, UNCOVERED)
            Task t2 = taskRepository.save(new Task("T2", "D", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 15, null));
            taskSkillRepository.save(new TaskSkill(t2, springSkill, 4));

            // Task 3: No skills (staffable)
            taskRepository.save(new Task("T3", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 5, null));

            SkillCoverageSummaryResponse summary = coverageService.getSkillCoverageSummary(40);

            assertThat(summary.getTotalActiveTasks()).isEqualTo(3);
            assertThat(summary.getTotalActiveTasksWithSkills()).isEqualTo(2);
            assertThat(summary.getTotalUniqueSkillsDemanded()).isEqualTo(2);
            assertThat(summary.getFullyCoveredSkillsCount()).isEqualTo(1);
            assertThat(summary.getUncoveredSkillsCount()).isEqualTo(1);
            assertThat(summary.getUnstaffableTasksCount()).isEqualTo(1); // Task 2 is unstaffable
            assertThat(summary.getUnstaffableTasksPercentage()).isEqualTo(33.33); // 1 / 3 * 100
        }
    }

    @Nested
    @DisplayName("Skill Coverage Detail Tests")
    class SkillCoverageDetailTests {

        @Test
        @DisplayName("Should throw ResourceNotFoundException when skill does not exist")
        void shouldThrowWhenSkillNotFound() {
            assertThatThrownBy(() -> coverageService.getSkillCoverageDetail(99999L, 40))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Skill not found with ID: 99999");
        }

        @Test
        @DisplayName("Should return valid detail response when skill exists but is not demanded by any active task")
        void shouldReturnValidDetailWhenNoActiveDemand() {
            userSkillRepository.save(new UserSkill(employee1, pythonSkill, 3));

            SkillCoverageDetailResponse detail = coverageService.getSkillCoverageDetail(pythonSkill.getId(), 40);

            assertThat(detail.getSkillId()).isEqualTo(pythonSkill.getId());
            assertThat(detail.getDemandedTaskCount()).isEqualTo(0);
            assertThat(detail.getDemandedEstimatedHours()).isEqualTo(0);
            assertThat(detail.getDemandingTasks()).isEmpty();
            assertThat(detail.getSupplyingEmployees()).hasSize(1);
            assertThat(detail.getSupplyingEmployees().get(0).getEmployeeId()).isEqualTo(employee1.getId());
            assertThat(detail.getSupplyingEmployees().get(0).isMeetsRequirement()).isFalse();
        }

        @Test
        @DisplayName("Should sort demanding tasks and supplying employees deterministically")
        void shouldSortDemandingTasksAndSupplyingEmployeesDeterministically() {
            Task taskCritical = taskRepository.save(new Task("Critical Task", "D", TaskStatus.TODO, TaskPriority.CRITICAL, 10, LocalDate.now().plusDays(2)));
            taskSkillRepository.save(new TaskSkill(taskCritical, javaSkill, 3));

            Task taskLow = taskRepository.save(new Task("Low Task", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(1)));
            taskSkillRepository.save(new TaskSkill(taskLow, javaSkill, 2));

            // emp1: Java 4 (meets both)
            userSkillRepository.save(new UserSkill(employee1, javaSkill, 4));
            // emp2: Java 1 (meets neither)
            userSkillRepository.save(new UserSkill(employee2, javaSkill, 1));
            // emp3: Java 3 (meets both)
            userSkillRepository.save(new UserSkill(employee3, javaSkill, 3));

            SkillCoverageDetailResponse detail = coverageService.getSkillCoverageDetail(javaSkill.getId(), 40);

            // Demanding tasks: CRITICAL before LOW
            List<SkillDemandingTaskDto> demandingTasks = detail.getDemandingTasks();
            assertThat(demandingTasks).hasSize(2);
            assertThat(demandingTasks.get(0).getTaskId()).isEqualTo(taskCritical.getId());
            assertThat(demandingTasks.get(1).getTaskId()).isEqualTo(taskLow.getId());

            // Supplying employees: meetsRequirement DESC, proficiency DESC
            List<SkillSupplyingEmployeeDto> supplyingEmployees = detail.getSupplyingEmployees();
            assertThat(supplyingEmployees).hasSize(3);
            assertThat(supplyingEmployees.get(0).getEmployeeId()).isEqualTo(employee1.getId()); // Java 4 (meets)
            assertThat(supplyingEmployees.get(1).getEmployeeId()).isEqualTo(employee3.getId()); // Java 3 (meets)
            assertThat(supplyingEmployees.get(2).getEmployeeId()).isEqualTo(employee2.getId()); // Java 1 (doesn't meet)
        }
    }

    @Nested
    @DisplayName("Unstaffable Tasks Tests")
    class UnstaffableTasksTests {

        @Test
        @DisplayName("Should identify unstaffable task with UNCOVERED blocking skill")
        void shouldIdentifyUnstaffableWithUncoveredSkill() {
            Task task = taskRepository.save(new Task("Unstaffable Task", "D", TaskStatus.TODO, TaskPriority.CRITICAL, 20, LocalDate.now().plusDays(3)));
            taskSkillRepository.save(new TaskSkill(task, springSkill, 3)); // no one has Spring

            List<UnstaffableTaskResponse> unstaffable = coverageService.getUnstaffableTasks(null);

            assertThat(unstaffable).hasSize(1);
            UnstaffableTaskResponse resp = unstaffable.get(0);
            assertThat(resp.getTaskId()).isEqualTo(task.getId());
            assertThat(resp.getBlockingSkills()).hasSize(1);

            BlockingSkillDto blocker = resp.getBlockingSkills().get(0);
            assertThat(blocker.getSkillId()).isEqualTo(springSkill.getId());
            assertThat(blocker.getBlockReason()).isEqualTo(SkillCoverageStatus.UNCOVERED);
            assertThat(blocker.getHighestWorkforceProficiency()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should identify unstaffable task with SKILL_DEFICIENT blocking skill")
        void shouldIdentifyUnstaffableWithSkillDeficientSkill() {
            Task task = taskRepository.save(new Task("High Req Task", "D", TaskStatus.TODO, TaskPriority.HIGH, 15, LocalDate.now().plusDays(5)));
            taskSkillRepository.save(new TaskSkill(task, javaSkill, 5));

            // Workforce only has Java 3
            userSkillRepository.save(new UserSkill(employee1, javaSkill, 3));

            List<UnstaffableTaskResponse> unstaffable = coverageService.getUnstaffableTasks(null);

            assertThat(unstaffable).hasSize(1);
            BlockingSkillDto blocker = unstaffable.get(0).getBlockingSkills().get(0);
            assertThat(blocker.getBlockReason()).isEqualTo(SkillCoverageStatus.SKILL_DEFICIENT);
            assertThat(blocker.getHighestWorkforceProficiency()).isEqualTo(3);
        }

        @Test
        @DisplayName("Should exclude tasks that have all required skills satisfied")
        void shouldExcludeStaffableTasks() {
            Task task = taskRepository.save(new Task("Staffable Task", "D", TaskStatus.TODO, TaskPriority.LOW, 10, null));
            taskSkillRepository.save(new TaskSkill(task, javaSkill, 2));

            userSkillRepository.save(new UserSkill(employee1, javaSkill, 4));

            List<UnstaffableTaskResponse> unstaffable = coverageService.getUnstaffableTasks(null);
            assertThat(unstaffable).isEmpty();
        }

        @Test
        @DisplayName("Should NOT mark task unstaffable merely because qualified employee is overloaded")
        void shouldNotMarkUnstaffableMerelyBecauseOverloaded() {
            Task task = taskRepository.save(new Task("Task", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 10, null));
            taskSkillRepository.save(new TaskSkill(task, javaSkill, 3));

            userSkillRepository.save(new UserSkill(employee1, javaSkill, 4));

            // Overload employee1
            Task big = taskRepository.save(new Task("Big", "D", TaskStatus.TODO, TaskPriority.LOW, 50, null));
            taskAssignmentRepository.save(new TaskAssignment(big, employee1));

            // Task is still staffable skill-wise
            List<UnstaffableTaskResponse> unstaffable = coverageService.getUnstaffableTasks(null);
            assertThat(unstaffable).isEmpty();
        }

        @Test
        @DisplayName("Should filter unstaffable tasks by priority")
        void shouldFilterByPriority() {
            Task taskCritical = taskRepository.save(new Task("Crit", "D", TaskStatus.TODO, TaskPriority.CRITICAL, 10, null));
            taskSkillRepository.save(new TaskSkill(taskCritical, springSkill, 3));

            Task taskLow = taskRepository.save(new Task("Low", "D", TaskStatus.TODO, TaskPriority.LOW, 10, null));
            taskSkillRepository.save(new TaskSkill(taskLow, springSkill, 3));

            List<UnstaffableTaskResponse> filtered = coverageService.getUnstaffableTasks(TaskPriority.CRITICAL);
            assertThat(filtered).hasSize(1);
            assertThat(filtered.get(0).getTaskId()).isEqualTo(taskCritical.getId());
        }

        @Test
        @DisplayName("Should sort unstaffable tasks deterministically: priority -> dueDate -> estimatedHours -> taskId")
        void shouldSortUnstaffableTasksDeterministically() {
            Task t1 = taskRepository.save(new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 30, LocalDate.now().plusDays(5)));
            taskSkillRepository.save(new TaskSkill(t1, springSkill, 3));

            Task t2 = taskRepository.save(new Task("T2", "D", TaskStatus.TODO, TaskPriority.CRITICAL, 10, LocalDate.now().plusDays(2)));
            taskSkillRepository.save(new TaskSkill(t2, springSkill, 3));

            Task t3 = taskRepository.save(new Task("T3", "D", TaskStatus.TODO, TaskPriority.HIGH, 50, LocalDate.now().plusDays(5)));
            taskSkillRepository.save(new TaskSkill(t3, springSkill, 3));

            List<UnstaffableTaskResponse> unstaffable = coverageService.getUnstaffableTasks(null);

            assertThat(unstaffable).hasSize(3);
            assertThat(unstaffable.get(0).getTaskId()).isEqualTo(t2.getId()); // CRITICAL
            assertThat(unstaffable.get(1).getTaskId()).isEqualTo(t3.getId()); // HIGH, same date, 50h > 30h
            assertThat(unstaffable.get(2).getTaskId()).isEqualTo(t1.getId()); // HIGH, same date, 30h
        }
    }
}
