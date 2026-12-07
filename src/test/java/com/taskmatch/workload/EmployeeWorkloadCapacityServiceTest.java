package com.taskmatch.workload;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeWorkloadCapacityServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskAssignmentRepository taskAssignmentRepository;

    private EmployeeWorkloadCapacityService service;

    private User employee1;
    private User employee2;
    private User candidateUser;

    @BeforeEach
    void setUp() {
        service = new EmployeeWorkloadCapacityService(userRepository, taskAssignmentRepository);

        employee1 = new User("emp1@taskmatch.com", "hash", Role.EMPLOYEE);
        employee1.setId(10L);

        employee2 = new User("emp2@taskmatch.com", "hash", Role.EMPLOYEE);
        employee2.setId(20L);

        candidateUser = new User("cand@taskmatch.com", "hash", Role.CANDIDATE);
        candidateUser.setId(30L);
    }

    private Task createTask(Long id, String title, TaskStatus status, Integer estimatedHours) {
        Task task = new Task(title, "Description", status, TaskPriority.MEDIUM, estimatedHours, null);
        task.setId(id);
        return task;
    }

    private TaskAssignment createAssignment(Task task, User employee) {
        return new TaskAssignment(task, employee);
    }

    @Test
    @DisplayName("1. Employee with zero active tasks has 0.0 workload, 100% available capacity, and AVAILABLE status")
    void testEmployeeWithZeroActiveTasks() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(Collections.emptyList());

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L);

        assertThat(capacity.getEmployeeId()).isEqualTo(10L);
        assertThat(capacity.getActiveTaskCount()).isEqualTo(0);
        assertThat(capacity.getActiveWorkloadHours()).isEqualTo(0.0);
        assertThat(capacity.getCapacityHours()).isEqualTo(40.0);
        assertThat(capacity.getAvailableCapacityHours()).isEqualTo(40.0);
        assertThat(capacity.getUtilizationPercentage()).isEqualTo(0.0);
        assertThat(capacity.getProjectedWorkloadHours()).isEqualTo(0.0);
        assertThat(capacity.getProjectedUtilizationPercentage()).isEqualTo(0.0);
        assertThat(capacity.getCapacityStatus()).isEqualTo(CapacityStatus.AVAILABLE);
    }

    @Test
    @DisplayName("2. Employee with one active task calculates hours and utilization correctly")
    void testEmployeeWithOneActiveTask() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        Task task = createTask(1L, "Task 1", TaskStatus.IN_PROGRESS, 20);
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(List.of(createAssignment(task, employee1)));

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L);

        assertThat(capacity.getActiveTaskCount()).isEqualTo(1);
        assertThat(capacity.getActiveWorkloadHours()).isEqualTo(20.0);
        assertThat(capacity.getCapacityHours()).isEqualTo(40.0);
        assertThat(capacity.getAvailableCapacityHours()).isEqualTo(20.0);
        assertThat(capacity.getUtilizationPercentage()).isEqualTo(50.0);
        assertThat(capacity.getCapacityStatus()).isEqualTo(CapacityStatus.AVAILABLE);
    }

    @Test
    @DisplayName("3. Employee with multiple active tasks sums hours accurately")
    void testEmployeeWithMultipleActiveTasks() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        Task t1 = createTask(1L, "T1", TaskStatus.TODO, 10);
        Task t2 = createTask(2L, "T2", TaskStatus.IN_PROGRESS, 15);
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(List.of(
                createAssignment(t1, employee1),
                createAssignment(t2, employee1)
        ));

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L);

        assertThat(capacity.getActiveTaskCount()).isEqualTo(2);
        assertThat(capacity.getActiveWorkloadHours()).isEqualTo(25.0);
        assertThat(capacity.getAvailableCapacityHours()).isEqualTo(15.0);
        assertThat(capacity.getUtilizationPercentage()).isEqualTo(62.5);
        assertThat(capacity.getCapacityStatus()).isEqualTo(CapacityStatus.AVAILABLE);
    }

    @Test
    @DisplayName("4. Completed task is excluded from active workload")
    void testCompletedTaskExcluded() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        Task active = createTask(1L, "Active", TaskStatus.IN_PROGRESS, 10);
        Task completed = createTask(2L, "Done", TaskStatus.COMPLETED, 30);
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(List.of(
                createAssignment(active, employee1),
                createAssignment(completed, employee1)
        ));

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L);

        assertThat(capacity.getActiveTaskCount()).isEqualTo(1);
        assertThat(capacity.getActiveWorkloadHours()).isEqualTo(10.0);
        assertThat(capacity.getAvailableCapacityHours()).isEqualTo(30.0);
    }

    @Test
    @DisplayName("5. Cancelled task is excluded from active workload")
    void testCancelledTaskExcluded() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        Task active = createTask(1L, "Active", TaskStatus.TODO, 12);
        Task cancelled = createTask(2L, "Cancelled", TaskStatus.CANCELLED, 20);
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(List.of(
                createAssignment(active, employee1),
                createAssignment(cancelled, employee1)
        ));

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L);

        assertThat(capacity.getActiveTaskCount()).isEqualTo(1);
        assertThat(capacity.getActiveWorkloadHours()).isEqualTo(12.0);
    }

    @Test
    @DisplayName("6. Both TODO and IN_PROGRESS are counted as active tasks")
    void testActiveTasksCounted() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        Task todo = createTask(1L, "Todo", TaskStatus.TODO, 8);
        Task inProgress = createTask(2L, "In Progress", TaskStatus.IN_PROGRESS, 16);
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(List.of(
                createAssignment(todo, employee1),
                createAssignment(inProgress, employee1)
        ));

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L);

        assertThat(capacity.getActiveTaskCount()).isEqualTo(2);
        assertThat(capacity.getActiveWorkloadHours()).isEqualTo(24.0);
    }

    @Test
    @DisplayName("7. Available capacity is never negative")
    void testAvailableCapacityNeverNegative() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        Task heavy = createTask(1L, "Heavy", TaskStatus.IN_PROGRESS, 50);
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(List.of(createAssignment(heavy, employee1)));

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L);

        assertThat(capacity.getActiveWorkloadHours()).isEqualTo(50.0);
        assertThat(capacity.getAvailableCapacityHours()).isEqualTo(0.0);
        assertThat(capacity.getUtilizationPercentage()).isEqualTo(125.0);
        assertThat(capacity.getCapacityStatus()).isEqualTo(CapacityStatus.OVER_CAPACITY);
    }

    @Test
    @DisplayName("8. Projected workload and projected utilization with additional hours")
    void testProjectedWorkload() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        Task task = createTask(1L, "Task", TaskStatus.IN_PROGRESS, 20);
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(List.of(createAssignment(task, employee1)));

        EmployeeWorkloadCapacity projected = service.projectWorkload(10L, 10.0);

        assertThat(projected.getActiveWorkloadHours()).isEqualTo(20.0);
        assertThat(projected.getProjectedWorkloadHours()).isEqualTo(30.0);
        assertThat(projected.getUtilizationPercentage()).isEqualTo(50.0);
        assertThat(projected.getProjectedUtilizationPercentage()).isEqualTo(75.0);
        assertThat(projected.getCapacityStatus()).isEqualTo(CapacityStatus.NEAR_CAPACITY);
    }

    @Test
    @DisplayName("9. Capacity status: NEAR_CAPACITY when 75% <= utilization < 100%")
    void testNearCapacityStatus() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        Task task = createTask(1L, "Task", TaskStatus.IN_PROGRESS, 30); // 30 / 40 = 75.0%
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(List.of(createAssignment(task, employee1)));

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L);

        assertThat(capacity.getUtilizationPercentage()).isEqualTo(75.0);
        assertThat(capacity.getCapacityStatus()).isEqualTo(CapacityStatus.NEAR_CAPACITY);
    }

    @Test
    @DisplayName("10. Capacity status: AT_CAPACITY when utilization == 100.0%")
    void testAtCapacityStatus() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        Task task = createTask(1L, "Task", TaskStatus.IN_PROGRESS, 40); // 40 / 40 = 100.0%
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(List.of(createAssignment(task, employee1)));

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L);

        assertThat(capacity.getUtilizationPercentage()).isEqualTo(100.0);
        assertThat(capacity.getCapacityStatus()).isEqualTo(CapacityStatus.AT_CAPACITY);
    }

    @Test
    @DisplayName("11. Capacity status: OVER_CAPACITY when utilization > 100.0%")
    void testOverCapacityStatus() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        Task task = createTask(1L, "Task", TaskStatus.IN_PROGRESS, 45); // 45 / 40 = 112.5%
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(List.of(createAssignment(task, employee1)));

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L);

        assertThat(capacity.getUtilizationPercentage()).isEqualTo(112.5);
        assertThat(capacity.getCapacityStatus()).isEqualTo(CapacityStatus.OVER_CAPACITY);
    }

    @Test
    @DisplayName("12. Zero capacity safety: does not divide by zero and returns OVER_CAPACITY")
    void testZeroCapacitySafety() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(Collections.emptyList());

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L, 0.0);

        assertThat(capacity.getCapacityHours()).isEqualTo(0.0);
        assertThat(capacity.getUtilizationPercentage()).isEqualTo(100.0);
        assertThat(capacity.getAvailableCapacityHours()).isEqualTo(0.0);
        assertThat(capacity.getCapacityStatus()).isEqualTo(CapacityStatus.OVER_CAPACITY);
    }

    @Test
    @DisplayName("13. Rejects negative additional hours with IllegalArgumentException")
    void testNegativeAdditionalHoursRejected() {
        assertThatThrownBy(() -> service.projectWorkload(10L, -5.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Additional hours must be non-negative");
    }

    @Test
    @DisplayName("14. Unknown employee throws ResourceNotFoundException")
    void testUnknownEmployeeThrowsException() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getWorkloadCapacity(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Employee not found with ID: 999");
    }

    @Test
    @DisplayName("15. Non-EMPLOYEE user (e.g. CANDIDATE) throws ResourceNotFoundException")
    void testNonEmployeeThrowsException() {
        when(userRepository.findById(30L)).thenReturn(Optional.of(candidateUser));

        assertThatThrownBy(() -> service.getWorkloadCapacity(30L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Employee not found with ID: 30");
    }

    @Test
    @DisplayName("16. Bulk employee calculation sorts results deterministically by employeeId ASC")
    void testBulkEmployeeOrdering() {
        when(userRepository.findAllById(anySet())).thenReturn(List.of(employee2, employee1));
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(Collections.emptyList());

        List<EmployeeWorkloadCapacity> list = service.getWorkloadCapacityForEmployees(Set.of(20L, 10L));

        assertThat(list).hasSize(2);
        assertThat(list.get(0).getEmployeeId()).isEqualTo(10L);
        assertThat(list.get(1).getEmployeeId()).isEqualTo(20L);
    }

    @Test
    @DisplayName("17. getAllEmployeeWorkloadCapacity bulk queries without N+1")
    void testGetAllEmployeeWorkloadCapacity() {
        when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(employee1, employee2));
        Task t1 = createTask(1L, "T1", TaskStatus.IN_PROGRESS, 15);
        when(taskAssignmentRepository.findByEmployeeRoleWithEmployeeAndTask(Role.EMPLOYEE))
                .thenReturn(List.of(createAssignment(t1, employee1)));

        List<EmployeeWorkloadCapacity> all = service.getAllEmployeeWorkloadCapacity();

        assertThat(all).hasSize(2);
        assertThat(all.get(0).getEmployeeId()).isEqualTo(10L);
        assertThat(all.get(0).getActiveWorkloadHours()).isEqualTo(15.0);

        assertThat(all.get(1).getEmployeeId()).isEqualTo(20L);
        assertThat(all.get(1).getActiveWorkloadHours()).isEqualTo(0.0);

        verify(taskAssignmentRepository).findByEmployeeRoleWithEmployeeAndTask(Role.EMPLOYEE);
    }

    @Test
    @DisplayName("18. Duplicate assignment to the same task is deduplicated to prevent double counting")
    void testDuplicateTaskDeduplication() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        Task t1 = createTask(1L, "T1", TaskStatus.IN_PROGRESS, 20);
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(anySet())).thenReturn(List.of(
                createAssignment(t1, employee1),
                createAssignment(t1, employee1)
        ));

        EmployeeWorkloadCapacity capacity = service.getWorkloadCapacity(10L);

        assertThat(capacity.getActiveTaskCount()).isEqualTo(1);
        assertThat(capacity.getActiveWorkloadHours()).isEqualTo(20.0);
    }

    @Test
    @DisplayName("19. getWorkloadCapacityForLoadedEmployees reuses preloaded users without re-querying UserRepository")
    void testGetWorkloadCapacityForLoadedEmployeesSkipsUserQuery() {
        Task t1 = createTask(1L, "T1", TaskStatus.TODO, 12);
        when(taskAssignmentRepository.findByEmployeeIdInWithTask(Set.of(10L, 20L)))
                .thenReturn(List.of(createAssignment(t1, employee1)));

        List<EmployeeWorkloadCapacity> results = service.getWorkloadCapacityForLoadedEmployees(
                List.of(employee2, employee1, candidateUser)
        );

        assertThat(results).hasSize(2);
        assertThat(results.get(0).getEmployeeId()).isEqualTo(10L);
        assertThat(results.get(0).getActiveWorkloadHours()).isEqualTo(12.0);
        assertThat(results.get(1).getEmployeeId()).isEqualTo(20L);
        assertThat(results.get(1).getActiveWorkloadHours()).isEqualTo(0.0);

        verify(userRepository, never()).findAllById(anyCollection());
    }
}
