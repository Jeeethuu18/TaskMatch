package com.taskmatch.task.service;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.BurnoutRiskLevel;
import com.taskmatch.task.dto.CapacityHorizonPeriod;
import com.taskmatch.task.dto.EmployeeCapacityHorizonResponse;
import com.taskmatch.task.dto.HorizonPeriodBreakdownDto;
import com.taskmatch.task.dto.TeamHorizonBandwidthDto;
import com.taskmatch.task.dto.WorkforceCapacityForecastSummaryResponse;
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
public class WorkforceCapacityForecastServiceTest {

    @Autowired
    private WorkforceCapacityForecastService forecastService;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User emp1;
    private User emp2;
    private User emp3;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        userRepository.deleteAll();

        emp1 = userRepository.saveAndFlush(new User("emp1.forecast@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        emp2 = userRepository.saveAndFlush(new User("emp2.forecast@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        emp3 = userRepository.saveAndFlush(new User("emp3.forecast@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
    }

    // 1. Empty workforce
    @Test
    @DisplayName("Empty workforce returns empty forecast list and zero capacity summary")
    void emptyWorkforce_returnsEmptyForecast() {
        userRepository.deleteAll();
        List<EmployeeCapacityHorizonResponse> forecasts = forecastService.getWorkforceForecast(40, null, null);
        assertThat(forecasts).isEmpty();

        WorkforceCapacityForecastSummaryResponse summary = forecastService.getForecastSummary(40);
        assertThat(summary.getTotalEmployees()).isZero();
        assertThat(summary.getTotalActiveTasks()).isZero();
        assertThat(summary.getTotalActiveHours()).isZero();
        assertThat(summary.getHorizonBandwidths()).hasSize(4);
        assertThat(summary.getHorizonBandwidths().get(0).getTotalWorkforceCapacity()).isZero();
    }

    // 2. Employee with no active tasks
    @Test
    @DisplayName("Employee with no active tasks is underutilized, velocity 0.0, release today, available immediately")
    void employeeWithNoActiveTasks_underutilizedImmediateAvailable() {
        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);

        assertThat(response.getTotalActiveHours()).isZero();
        assertThat(response.getTotalActiveTasks()).isZero();
        assertThat(response.getDailyVelocity()).isEqualTo(0.0);
        assertThat(response.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.UNDERUTILIZED);
        assertThat(response.isHasOverdueTasks()).isFalse();
        assertThat(response.getProjectedReleaseDate()).isEqualTo(LocalDate.now());
        assertThat(response.getDaysUntilRelease()).isZero();
        assertThat(response.isImmediatelyAvailable()).isTrue();
        assertThat(response.getHorizons()).hasSize(4);
        for (HorizonPeriodBreakdownDto h : response.getHorizons()) {
            assertThat(h.getAssignedHours()).isZero();
            assertThat(h.getAssignedTaskCount()).isZero();
            assertThat(h.isOverloaded()).isFalse();
            assertThat(h.getTaskIds()).isEmpty();
        }
    }

    // 3. Employee with active task due today -> IMMEDIATE_7D
    @Test
    @DisplayName("Active task due today is placed in IMMEDIATE_7D")
    void employeeWithActiveTaskDueToday_immediate7d() {
        Task task = taskRepository.saveAndFlush(new Task("Due Today", "D", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now()));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getTotalActiveHours()).isEqualTo(10);
        HorizonPeriodBreakdownDto immediate = response.getHorizons().get(0);
        assertThat(immediate.getPeriod()).isEqualTo(CapacityHorizonPeriod.IMMEDIATE_7D);
        assertThat(immediate.getAssignedHours()).isEqualTo(10);
        assertThat(immediate.getAssignedTaskCount()).isEqualTo(1);
        assertThat(immediate.getTaskIds()).containsExactly(task.getId());
    }

    // 4. Task due in 3 days -> IMMEDIATE_7D
    @Test
    @DisplayName("Task due in 3 days is placed in IMMEDIATE_7D")
    void taskDueIn3Days_immediate7d() {
        Task task = taskRepository.saveAndFlush(new Task("Due 3d", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 8, LocalDate.now().plusDays(3)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(0).getAssignedHours()).isEqualTo(8);
        assertThat(response.getHorizons().get(0).getAssignedTaskCount()).isEqualTo(1);
    }

    // 5. Task due exactly 7 days -> IMMEDIATE_7D
    @Test
    @DisplayName("Task due exactly 7 days is placed in IMMEDIATE_7D")
    void taskDueExactly7Days_immediate7d() {
        Task task = taskRepository.saveAndFlush(new Task("Due 7d", "D", TaskStatus.TODO, TaskPriority.LOW, 12, LocalDate.now().plusDays(7)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(0).getAssignedHours()).isEqualTo(12);
        assertThat(response.getHorizons().get(0).getAssignedTaskCount()).isEqualTo(1);
        assertThat(response.getHorizons().get(1).getAssignedHours()).isZero();
    }

    // 6. Task due exactly 8 days -> SHORT_TERM_14D
    @Test
    @DisplayName("Task due exactly 8 days is placed in SHORT_TERM_14D")
    void taskDueExactly8Days_shortTerm14d() {
        Task task = taskRepository.saveAndFlush(new Task("Due 8d", "D", TaskStatus.TODO, TaskPriority.LOW, 14, LocalDate.now().plusDays(8)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(0).getAssignedHours()).isZero();
        assertThat(response.getHorizons().get(1).getPeriod()).isEqualTo(CapacityHorizonPeriod.SHORT_TERM_14D);
        assertThat(response.getHorizons().get(1).getAssignedHours()).isEqualTo(14);
        assertThat(response.getHorizons().get(1).getAssignedTaskCount()).isEqualTo(1);
    }

    // 7. Task due exactly 14 days -> SHORT_TERM_14D
    @Test
    @DisplayName("Task due exactly 14 days is placed in SHORT_TERM_14D")
    void taskDueExactly14Days_shortTerm14d() {
        Task task = taskRepository.saveAndFlush(new Task("Due 14d", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 15, LocalDate.now().plusDays(14)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(1).getAssignedHours()).isEqualTo(15);
        assertThat(response.getHorizons().get(1).getAssignedTaskCount()).isEqualTo(1);
        assertThat(response.getHorizons().get(2).getAssignedHours()).isZero();
    }

    // 8. Task due exactly 15 days -> MID_TERM_30D
    @Test
    @DisplayName("Task due exactly 15 days is placed in MID_TERM_30D")
    void taskDueExactly15Days_midTerm30d() {
        Task task = taskRepository.saveAndFlush(new Task("Due 15d", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 25, LocalDate.now().plusDays(15)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(1).getAssignedHours()).isZero();
        assertThat(response.getHorizons().get(2).getPeriod()).isEqualTo(CapacityHorizonPeriod.MID_TERM_30D);
        assertThat(response.getHorizons().get(2).getAssignedHours()).isEqualTo(25);
        assertThat(response.getHorizons().get(2).getAssignedTaskCount()).isEqualTo(1);
    }

    // 9. Task due exactly 30 days -> MID_TERM_30D
    @Test
    @DisplayName("Task due exactly 30 days is placed in MID_TERM_30D")
    void taskDueExactly30Days_midTerm30d() {
        Task task = taskRepository.saveAndFlush(new Task("Due 30d", "D", TaskStatus.TODO, TaskPriority.HIGH, 30, LocalDate.now().plusDays(30)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(2).getAssignedHours()).isEqualTo(30);
        assertThat(response.getHorizons().get(2).getAssignedTaskCount()).isEqualTo(1);
        assertThat(response.getHorizons().get(3).getAssignedHours()).isZero();
    }

    // 10. Task due exactly 31 days -> EXTENDED_HORIZON
    @Test
    @DisplayName("Task due exactly 31 days is placed in EXTENDED_HORIZON")
    void taskDueExactly31Days_extendedHorizon() {
        Task task = taskRepository.saveAndFlush(new Task("Due 31d", "D", TaskStatus.TODO, TaskPriority.LOW, 20, LocalDate.now().plusDays(31)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(2).getAssignedHours()).isZero();
        assertThat(response.getHorizons().get(3).getPeriod()).isEqualTo(CapacityHorizonPeriod.EXTENDED_HORIZON);
        assertThat(response.getHorizons().get(3).getAssignedHours()).isEqualTo(20);
        assertThat(response.getHorizons().get(3).getAssignedTaskCount()).isEqualTo(1);
    }

    // 11. Task due 45 days -> EXTENDED_HORIZON
    @Test
    @DisplayName("Task due 45 days is placed in EXTENDED_HORIZON")
    void taskDue45Days_extendedHorizon() {
        Task task = taskRepository.saveAndFlush(new Task("Due 45d", "D", TaskStatus.TODO, TaskPriority.LOW, 50, LocalDate.now().plusDays(45)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(3).getAssignedHours()).isEqualTo(50);
    }

    // 12. Null due date -> EXTENDED_HORIZON
    @Test
    @DisplayName("Task with null due date is placed in EXTENDED_HORIZON")
    void nullDueDate_extendedHorizon() {
        Task task = taskRepository.saveAndFlush(new Task("No due date", "D", TaskStatus.TODO, TaskPriority.LOW, 18, null));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(3).getAssignedHours()).isEqualTo(18);
        assertThat(response.getHorizons().get(3).getAssignedTaskCount()).isEqualTo(1);
    }

    // 13. Overdue task -> IMMEDIATE_7D
    @Test
    @DisplayName("Overdue task is placed in IMMEDIATE_7D")
    void overdueTask_placedInImmediate7d() {
        Task task = taskRepository.saveAndFlush(new Task("Overdue", "D", TaskStatus.TODO, TaskPriority.CRITICAL, 10, LocalDate.now().minusDays(3)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(0).getAssignedHours()).isEqualTo(10);
        assertThat(response.getHorizons().get(0).getAssignedTaskCount()).isEqualTo(1);
        assertThat(response.isHasOverdueTasks()).isTrue();
    }

    // 14. Overdue task -> CRITICAL_CRUNCH precedence
    @Test
    @DisplayName("Overdue task forces CRITICAL_CRUNCH even when daily velocity is low")
    void overdueTask_triggersCriticalCrunchEvenWithLowVelocity() {
        // 5 hours overdue -> velocity = 1.0 (normally UNDERUTILIZED), but overdue forces CRITICAL_CRUNCH
        Task task = taskRepository.saveAndFlush(new Task("Overdue Low", "D", TaskStatus.TODO, TaskPriority.CRITICAL, 5, LocalDate.now().minusDays(1)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getDailyVelocity()).isEqualTo(1.0);
        assertThat(response.isHasOverdueTasks()).isTrue();
        assertThat(response.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.CRITICAL_CRUNCH);
    }

    // 15. 45 immediate hours -> velocity 9.0 -> CRITICAL_CRUNCH
    @Test
    @DisplayName("45 immediate hours produces velocity 9.0 and CRITICAL_CRUNCH")
    void velocity45HoursImmediate_velocity9_criticalCrunch() {
        Task task = taskRepository.saveAndFlush(new Task("Heavy", "D", TaskStatus.TODO, TaskPriority.HIGH, 45, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getDailyVelocity()).isEqualTo(9.0);
        assertThat(response.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.CRITICAL_CRUNCH);
    }

    // 16. 35 immediate hours -> velocity 7.0 -> ELEVATED
    @Test
    @DisplayName("35 immediate hours produces velocity 7.0 and ELEVATED")
    void velocity35HoursImmediate_velocity7_elevated() {
        Task task = taskRepository.saveAndFlush(new Task("MedHeavy", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 35, LocalDate.now().plusDays(4)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getDailyVelocity()).isEqualTo(7.0);
        assertThat(response.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.ELEVATED);
    }

    // 17. 20 immediate hours -> velocity 4.0 -> BALANCED
    @Test
    @DisplayName("20 immediate hours produces velocity 4.0 and BALANCED")
    void velocity20HoursImmediate_velocity4_balanced() {
        Task task = taskRepository.saveAndFlush(new Task("Moderate", "D", TaskStatus.TODO, TaskPriority.LOW, 20, LocalDate.now().plusDays(5)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getDailyVelocity()).isEqualTo(4.0);
        assertThat(response.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.BALANCED);
    }

    // 18. 5 immediate hours -> velocity 1.0 -> UNDERUTILIZED
    @Test
    @DisplayName("5 immediate hours produces velocity 1.0 and UNDERUTILIZED")
    void velocity5HoursImmediate_velocity1_underutilized() {
        Task task = taskRepository.saveAndFlush(new Task("Light", "D", TaskStatus.TODO, TaskPriority.LOW, 5, LocalDate.now().plusDays(6)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getDailyVelocity()).isEqualTo(1.0);
        assertThat(response.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.UNDERUTILIZED);
    }

    // 19. Boundary 2.0 (10h -> 2.0 BALANCED vs 9h -> 1.8 UNDERUTILIZED)
    @Test
    @DisplayName("Velocity boundary 2.0: 10h is BALANCED, 9h is UNDERUTILIZED")
    void velocityBoundary2_0() {
        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        EmployeeCapacityHorizonResponse r1 = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(r1.getDailyVelocity()).isEqualTo(2.0);
        assertThat(r1.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.BALANCED);

        Task t2 = taskRepository.saveAndFlush(new Task("T2", "D", TaskStatus.TODO, TaskPriority.LOW, 9, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp2));

        EmployeeCapacityHorizonResponse r2 = forecastService.getEmployeeForecast(emp2.getId(), 40);
        assertThat(r2.getDailyVelocity()).isEqualTo(1.8);
        assertThat(r2.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.UNDERUTILIZED);
    }

    // 20. Boundary 6.0 (30h -> 6.0 BALANCED vs 31h -> 6.2 ELEVATED)
    @Test
    @DisplayName("Velocity boundary 6.0: 30h is BALANCED, 31h is ELEVATED")
    void velocityBoundary6_0() {
        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.LOW, 30, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        EmployeeCapacityHorizonResponse r1 = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(r1.getDailyVelocity()).isEqualTo(6.0);
        assertThat(r1.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.BALANCED);

        Task t2 = taskRepository.saveAndFlush(new Task("T2", "D", TaskStatus.TODO, TaskPriority.LOW, 31, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp2));

        EmployeeCapacityHorizonResponse r2 = forecastService.getEmployeeForecast(emp2.getId(), 40);
        assertThat(r2.getDailyVelocity()).isEqualTo(6.2);
        assertThat(r2.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.ELEVATED);
    }

    // 21. Boundary 8.0 (40h -> 8.0 ELEVATED vs 41h -> 8.2 CRITICAL_CRUNCH)
    @Test
    @DisplayName("Velocity boundary 8.0: 40h is ELEVATED, 41h is CRITICAL_CRUNCH")
    void velocityBoundary8_0() {
        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.LOW, 40, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        EmployeeCapacityHorizonResponse r1 = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(r1.getDailyVelocity()).isEqualTo(8.0);
        assertThat(r1.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.ELEVATED);

        Task t2 = taskRepository.saveAndFlush(new Task("T2", "D", TaskStatus.TODO, TaskPriority.LOW, 41, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp2));

        EmployeeCapacityHorizonResponse r2 = forecastService.getEmployeeForecast(emp2.getId(), 40);
        assertThat(r2.getDailyVelocity()).isEqualTo(8.2);
        assertThat(r2.getBurnoutRisk()).isEqualTo(BurnoutRiskLevel.CRITICAL_CRUNCH);
    }

    // 22. Horizon capacity scaling
    @Test
    @DisplayName("Horizon capacity scaling: 40, 40, 80, 160 for threshold 40 and 20, 20, 40, 80 for threshold 20")
    void horizonCapacityScaling_defaultAndCustomThreshold() {
        EmployeeCapacityHorizonResponse rDefault = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(rDefault.getHorizons().get(0).getCapacityLimitHours()).isEqualTo(40);
        assertThat(rDefault.getHorizons().get(1).getCapacityLimitHours()).isEqualTo(40);
        assertThat(rDefault.getHorizons().get(2).getCapacityLimitHours()).isEqualTo(80);
        assertThat(rDefault.getHorizons().get(3).getCapacityLimitHours()).isEqualTo(160);

        EmployeeCapacityHorizonResponse rCustom = forecastService.getEmployeeForecast(emp1.getId(), 20);
        assertThat(rCustom.getHorizons().get(0).getCapacityLimitHours()).isEqualTo(20);
        assertThat(rCustom.getHorizons().get(1).getCapacityLimitHours()).isEqualTo(20);
        assertThat(rCustom.getHorizons().get(2).getCapacityLimitHours()).isEqualTo(40);
        assertThat(rCustom.getHorizons().get(3).getCapacityLimitHours()).isEqualTo(80);
    }

    // 23. Horizon overload calculation
    @Test
    @DisplayName("Horizon overload flag is true when assigned hours exceed period limit")
    void horizonOverloadCalculation_detectsOverload() {
        // 45 hours in IMMEDIATE_7D (limit 40)
        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 45, LocalDate.now().plusDays(3)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(0).isOverloaded()).isTrue();
        assertThat(response.getHorizons().get(0).getRemainingCapacityHours()).isZero();
    }

    // 24. Remaining capacity never becomes negative
    @Test
    @DisplayName("Remaining capacity never becomes negative even when overloaded")
    void remainingCapacity_neverNegative() {
        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 100, LocalDate.now().plusDays(3)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getHorizons().get(0).getRemainingCapacityHours()).isZero();
        assertThat(response.getHorizons().get(0).isOverloaded()).isTrue();
    }

    // 25. Zero estimated hours
    @Test
    @DisplayName("Task with zero estimated hours contributes to task count but zero hours")
    void zeroEstimatedHoursTask_contributesCountZeroHours() {
        Task t1 = taskRepository.saveAndFlush(new Task("Zero", "D", TaskStatus.TODO, TaskPriority.LOW, 0, LocalDate.now().plusDays(3)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getTotalActiveHours()).isZero();
        assertThat(response.getTotalActiveTasks()).isEqualTo(1);
        assertThat(response.getHorizons().get(0).getAssignedTaskCount()).isEqualTo(1);
        assertThat(response.getHorizons().get(0).getAssignedHours()).isZero();
    }

    // 26. Multiple assignees preserve existing full-hours-per-assignee convention
    @Test
    @DisplayName("Co-assigned task attributes full hours to each assignee")
    void multipleAssignees_preservesFullHoursPerAssignee() {
        Task shared = taskRepository.saveAndFlush(new Task("Shared", "D", TaskStatus.TODO, TaskPriority.HIGH, 25, LocalDate.now().plusDays(4)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(shared, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(shared, emp2));

        EmployeeCapacityHorizonResponse r1 = forecastService.getEmployeeForecast(emp1.getId(), 40);
        EmployeeCapacityHorizonResponse r2 = forecastService.getEmployeeForecast(emp2.getId(), 40);

        assertThat(r1.getTotalActiveHours()).isEqualTo(25);
        assertThat(r2.getTotalActiveHours()).isEqualTo(25);
        assertThat(r1.getHorizons().get(0).getAssignedHours()).isEqualTo(25);
        assertThat(r2.getHorizons().get(0).getAssignedHours()).isEqualTo(25);
    }

    // 27. Projected release date resolves latest due date
    @Test
    @DisplayName("Projected release date resolves to the latest due date among active tasks")
    void projectedReleaseDate_resolvesLatestDueDate() {
        LocalDate d1 = LocalDate.now().plusDays(5);
        LocalDate d2 = LocalDate.now().plusDays(20);

        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.LOW, 10, d1));
        Task t2 = taskRepository.saveAndFlush(new Task("T2", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 15, d2));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getProjectedReleaseDate()).isEqualTo(d2);
        assertThat(response.getDaysUntilRelease()).isEqualTo(20);
    }

    // 28. Employee with undated active tasks
    @Test
    @DisplayName("Employee with only undated active tasks has null release date and daysUntilRelease 0")
    void employeeWithUndatedActiveTasks_releaseDateNullDaysZero() {
        Task t1 = taskRepository.saveAndFlush(new Task("Undated", "D", TaskStatus.TODO, TaskPriority.LOW, 10, null));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getProjectedReleaseDate()).isNull();
        assertThat(response.getDaysUntilRelease()).isZero();
        assertThat(response.isImmediatelyAvailable()).isFalse();
    }

    // 29. Employee with no active tasks
    @Test
    @DisplayName("Employee with no active tasks has today release date and immediatelyAvailable true")
    void employeeWithNoActiveTasks_releaseDateTodayDaysZero() {
        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(emp1.getId(), 40);
        assertThat(response.getProjectedReleaseDate()).isEqualTo(LocalDate.now());
        assertThat(response.getDaysUntilRelease()).isZero();
        assertThat(response.isImmediatelyAvailable()).isTrue();
    }

    // 30. Burnout filter
    @Test
    @DisplayName("burnoutRisk filter returns only employees matching that burnout risk level")
    void burnoutFilter_returnsOnlyMatchingEmployees() {
        // emp1: 45h immediate -> CRITICAL_CRUNCH
        Task t1 = taskRepository.saveAndFlush(new Task("Heavy", "D", TaskStatus.TODO, TaskPriority.HIGH, 45, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        // emp2: 20h immediate -> BALANCED
        Task t2 = taskRepository.saveAndFlush(new Task("Med", "D", TaskStatus.TODO, TaskPriority.LOW, 20, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp2));

        // emp3: no tasks -> UNDERUTILIZED

        List<EmployeeCapacityHorizonResponse> crunchOnly = forecastService.getWorkforceForecast(40, BurnoutRiskLevel.CRITICAL_CRUNCH, null);
        assertThat(crunchOnly).hasSize(1);
        assertThat(crunchOnly.get(0).getEmployeeId()).isEqualTo(emp1.getId());

        List<EmployeeCapacityHorizonResponse> balancedOnly = forecastService.getWorkforceForecast(40, BurnoutRiskLevel.BALANCED, null);
        assertThat(balancedOnly).hasSize(1);
        assertThat(balancedOnly.get(0).getEmployeeId()).isEqualTo(emp2.getId());

        List<EmployeeCapacityHorizonResponse> underutilizedOnly = forecastService.getWorkforceForecast(40, BurnoutRiskLevel.UNDERUTILIZED, null);
        assertThat(underutilizedOnly).hasSize(1);
        assertThat(underutilizedOnly.get(0).getEmployeeId()).isEqualTo(emp3.getId());
    }

    // 31. Horizon filter
    @Test
    @DisplayName("horizon filter returns employees with tasks or overload in that horizon")
    void horizonFilter_returnsEmployeesWithTasksOrOverloadedInHorizon() {
        // emp1 has task in MID_TERM_30D (due in 20d)
        Task t1 = taskRepository.saveAndFlush(new Task("Mid", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(20)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        // emp2 has task in SHORT_TERM_14D (due in 10d)
        Task t2 = taskRepository.saveAndFlush(new Task("Short", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(10)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp2));

        List<EmployeeCapacityHorizonResponse> midTermForecasts = forecastService.getWorkforceForecast(40, null, CapacityHorizonPeriod.MID_TERM_30D);
        assertThat(midTermForecasts).hasSize(1);
        assertThat(midTermForecasts.get(0).getEmployeeId()).isEqualTo(emp1.getId());
    }

    // 32. Combined filters
    @Test
    @DisplayName("Combined burnout and horizon filters must both match")
    void combinedFilters_bothMustMatch() {
        // emp1: 45h in IMMEDIATE_7D -> CRITICAL_CRUNCH
        Task t1 = taskRepository.saveAndFlush(new Task("Heavy", "D", TaskStatus.TODO, TaskPriority.HIGH, 45, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        // emp2: 10h in IMMEDIATE_7D -> BALANCED
        Task t2 = taskRepository.saveAndFlush(new Task("Light", "D", TaskStatus.TODO, TaskPriority.LOW, 10, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp2));

        List<EmployeeCapacityHorizonResponse> results = forecastService.getWorkforceForecast(
                40,
                BurnoutRiskLevel.CRITICAL_CRUNCH,
                CapacityHorizonPeriod.IMMEDIATE_7D
        );
        assertThat(results).hasSize(1);
        assertThat(results.get(0).getEmployeeId()).isEqualTo(emp1.getId());

        List<EmployeeCapacityHorizonResponse> noMatch = forecastService.getWorkforceForecast(
                40,
                BurnoutRiskLevel.CRITICAL_CRUNCH,
                CapacityHorizonPeriod.MID_TERM_30D
        );
        assertThat(noMatch).isEmpty();
    }

    // 33. Deterministic sorting
    @Test
    @DisplayName("Deterministic sorting orders by burnout risk ASC, velocity DESC, active hours DESC, employee ID ASC")
    void deterministicSorting_burnoutRiskVelocityHoursId() {
        // emp1: 45h immediate -> CRITICAL_CRUNCH, velocity 9.0
        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 45, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        // emp2: 50h immediate -> CRITICAL_CRUNCH, velocity 10.0 (should rank ahead of emp1)
        Task t2 = taskRepository.saveAndFlush(new Task("T2", "D", TaskStatus.TODO, TaskPriority.HIGH, 50, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp2));

        // emp3: 20h immediate -> BALANCED, velocity 4.0
        Task t3 = taskRepository.saveAndFlush(new Task("T3", "D", TaskStatus.TODO, TaskPriority.LOW, 20, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t3, emp3));

        List<EmployeeCapacityHorizonResponse> all = forecastService.getWorkforceForecast(40, null, null);
        assertThat(all).hasSize(3);
        assertThat(all.get(0).getEmployeeId()).isEqualTo(emp2.getId()); // velocity 10.0
        assertThat(all.get(1).getEmployeeId()).isEqualTo(emp1.getId()); // velocity 9.0
        assertThat(all.get(2).getEmployeeId()).isEqualTo(emp3.getId()); // BALANCED
    }

    // 34. Summary aggregation
    @Test
    @DisplayName("Summary aggregation computes accurate counts, active hours, and burnout counts")
    void summaryAggregation_accurateTotalsAndBurnoutCounts() {
        // emp1: 45h immediate -> CRITICAL_CRUNCH
        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 45, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        // emp2: 35h immediate -> ELEVATED
        Task t2 = taskRepository.saveAndFlush(new Task("T2", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 35, LocalDate.now().plusDays(2)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp2));

        // emp3: no tasks -> UNDERUTILIZED

        WorkforceCapacityForecastSummaryResponse summary = forecastService.getForecastSummary(40);
        assertThat(summary.getTotalEmployees()).isEqualTo(3);
        assertThat(summary.getTotalActiveTasks()).isEqualTo(2);
        assertThat(summary.getTotalActiveHours()).isEqualTo(80);
        assertThat(summary.getCriticalCrunchCount()).isEqualTo(1);
        assertThat(summary.getElevatedBurnoutCount()).isEqualTo(1);
        assertThat(summary.getBalancedCount()).isZero();
        assertThat(summary.getUnderutilizedCount()).isEqualTo(1);
        assertThat(summary.getHorizonBandwidths()).hasSize(4);
    }

    // 35. Net bandwidth surplus
    @Test
    @DisplayName("Net bandwidth is positive when workforce capacity exceeds demanded task hours")
    void summaryNetBandwidth_surplusWhenCapacityExceedsDemand() {
        // 3 employees * 40h = 120h capacity in IMMEDIATE_7D
        // 1 task with 20h demanded in IMMEDIATE_7D
        Task t1 = taskRepository.saveAndFlush(new Task("T1", "D", TaskStatus.TODO, TaskPriority.LOW, 20, LocalDate.now().plusDays(3)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));

        WorkforceCapacityForecastSummaryResponse summary = forecastService.getForecastSummary(40);
        TeamHorizonBandwidthDto immediate = summary.getHorizonBandwidths().get(0);

        assertThat(immediate.getTotalWorkforceCapacity()).isEqualTo(120);
        assertThat(immediate.getTotalDemandedHours()).isEqualTo(20);
        assertThat(immediate.getNetBandwidthHours()).isEqualTo(100); // 120 - 20 = 100 surplus
        assertThat(immediate.getUtilizationPercentage()).isEqualTo(16.67);
    }

    // 36. Net bandwidth deficit
    @Test
    @DisplayName("Net bandwidth is negative when demanded task hours exceed workforce capacity")
    void summaryNetBandwidth_deficitWhenDemandExceedsCapacity() {
        // 3 employees * 40h = 120h capacity in IMMEDIATE_7D
        // 140h demanded in IMMEDIATE_7D
        Task t1 = taskRepository.saveAndFlush(new Task("Heavy1", "D", TaskStatus.TODO, TaskPriority.HIGH, 70, LocalDate.now().plusDays(3)));
        Task t2 = taskRepository.saveAndFlush(new Task("Heavy2", "D", TaskStatus.TODO, TaskPriority.HIGH, 70, LocalDate.now().plusDays(3)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t2, emp2));

        WorkforceCapacityForecastSummaryResponse summary = forecastService.getForecastSummary(40);
        TeamHorizonBandwidthDto immediate = summary.getHorizonBandwidths().get(0);

        assertThat(immediate.getTotalWorkforceCapacity()).isEqualTo(120);
        assertThat(immediate.getTotalDemandedHours()).isEqualTo(140);
        assertThat(immediate.getNetBandwidthHours()).isEqualTo(-20); // 120 - 140 = -20 deficit
        assertThat(immediate.getUtilizationPercentage()).isEqualTo(116.67);
    }

    // 37. Zero workforce capacity
    @Test
    @DisplayName("Zero workforce capacity produces 0.0 utilization without division by zero")
    void zeroWorkforceCapacity_summaryHandlesZeroSafely() {
        userRepository.deleteAll();

        Task t1 = taskRepository.saveAndFlush(new Task("Orphan", "D", TaskStatus.TODO, TaskPriority.LOW, 20, LocalDate.now().plusDays(3)));

        WorkforceCapacityForecastSummaryResponse summary = forecastService.getForecastSummary(40);
        TeamHorizonBandwidthDto immediate = summary.getHorizonBandwidths().get(0);

        assertThat(immediate.getTotalWorkforceCapacity()).isZero();
        assertThat(immediate.getTotalDemandedHours()).isEqualTo(20);
        assertThat(immediate.getNetBandwidthHours()).isEqualTo(-20);
        assertThat(immediate.getUtilizationPercentage()).isEqualTo(0.0);
    }

    // 38. Non-existent employee (404)
    @Test
    @DisplayName("getEmployeeForecast throws ResourceNotFoundException for non-existent employee ID")
    void nonExistentEmployee_throws404() {
        assertThatThrownBy(() -> forecastService.getEmployeeForecast(999999L, 40))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Employee not found");
    }

    // 39. Non-employee user (400)
    @Test
    @DisplayName("getEmployeeForecast throws IllegalArgumentException when user has non-EMPLOYEE role")
    void nonEmployeeUser_throws400() {
        User candidate = userRepository.saveAndFlush(new User("cand@test.com", passwordEncoder.encode("p"), Role.CANDIDATE));

        assertThatThrownBy(() -> forecastService.getEmployeeForecast(candidate.getId(), 40))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("User must have EMPLOYEE role");
    }

    // 40. Negative capacity threshold (400)
    @Test
    @DisplayName("Negative capacity threshold throws IllegalArgumentException across all methods")
    void negativeCapacityThreshold_throws400() {
        assertThatThrownBy(() -> forecastService.getWorkforceForecast(-1, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Capacity threshold must be non-negative");

        assertThatThrownBy(() -> forecastService.getForecastSummary(-5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Capacity threshold must be non-negative");

        assertThatThrownBy(() -> forecastService.getEmployeeForecast(emp1.getId(), -10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Capacity threshold must be non-negative");
    }
}
