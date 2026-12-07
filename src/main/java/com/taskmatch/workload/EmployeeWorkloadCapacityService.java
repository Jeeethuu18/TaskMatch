package com.taskmatch.workload;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Foundation service providing read-only employee workload and capacity analytics.
 *
 * <p>Derives dynamic workload snapshots, capacity utilization rates, and prospective
 * capacity projections directly from existing task assignments without persistent side-effects.</p>
 */
@Service
@Transactional(readOnly = true)
public class EmployeeWorkloadCapacityService {

    /**
     * Standard baseline weekly capacity in hours for workforce planning.
     */
    public static final double DEFAULT_WEEKLY_CAPACITY_HOURS = 40.0;

    private final UserRepository userRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    public EmployeeWorkloadCapacityService(
            UserRepository userRepository,
            TaskAssignmentRepository taskAssignmentRepository) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository cannot be null");
        this.taskAssignmentRepository = Objects.requireNonNull(taskAssignmentRepository, "taskAssignmentRepository cannot be null");
    }

    /**
     * Calculates current workload and capacity metrics for a single employee using standard capacity (40h).
     *
     * @param employeeId unique identifier of the employee
     * @return current workload and capacity snapshot
     * @throws ResourceNotFoundException if the employee does not exist or does not hold {@code Role.EMPLOYEE}
     */
    public EmployeeWorkloadCapacity getWorkloadCapacity(Long employeeId) {
        return getWorkloadCapacity(employeeId, DEFAULT_WEEKLY_CAPACITY_HOURS);
    }

    /**
     * Calculates current workload and capacity metrics for a single employee with custom capacity hours.
     *
     * @param employeeId unique identifier of the employee
     * @param capacityHours baseline capacity threshold in hours
     * @return current workload and capacity snapshot
     * @throws ResourceNotFoundException if the employee does not exist or does not hold {@code Role.EMPLOYEE}
     */
    public EmployeeWorkloadCapacity getWorkloadCapacity(Long employeeId, double capacityHours) {
        return projectWorkload(employeeId, 0.0, capacityHours);
    }

    /**
     * Projects workload and capacity utilization if additional task hours are allocated to the employee.
     *
     * @param employeeId unique identifier of the employee
     * @param additionalHours additional prospective task hours (must be non-negative)
     * @return prospective workload and capacity projection
     */
    public EmployeeWorkloadCapacity projectWorkload(Long employeeId, double additionalHours) {
        return projectWorkload(employeeId, additionalHours, DEFAULT_WEEKLY_CAPACITY_HOURS);
    }

    /**
     * Projects workload and capacity utilization with custom capacity hours.
     *
     * @param employeeId unique identifier of the employee
     * @param additionalHours additional prospective task hours (must be non-negative)
     * @param capacityHours baseline capacity threshold in hours
     * @return prospective workload and capacity projection
     */
    public EmployeeWorkloadCapacity projectWorkload(Long employeeId, double additionalHours, double capacityHours) {
        if (employeeId == null || employeeId <= 0) {
            throw new IllegalArgumentException("Employee ID must be positive: " + employeeId);
        }
        if (additionalHours < 0.0) {
            throw new IllegalArgumentException("Additional hours must be non-negative: " + additionalHours);
        }

        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new ResourceNotFoundException("Employee not found with ID: " + employeeId);
        }

        List<TaskAssignment> assignments = taskAssignmentRepository.findByEmployeeIdInWithTask(Collections.singleton(employeeId));
        return buildWorkloadCapacity(employeeId, assignments, additionalHours, capacityHours);
    }

    /**
     * Computes bulk workload capacity snapshots for a specific set of employee IDs.
     * Results are deterministically sorted by employee ID ascending.
     *
     * @param employeeIds collection of employee IDs
     * @return sorted list of workload capacity snapshots
     */
    public List<EmployeeWorkloadCapacity> getWorkloadCapacityForEmployees(Set<Long> employeeIds) {
        return getWorkloadCapacityForEmployees(employeeIds, DEFAULT_WEEKLY_CAPACITY_HOURS);
    }

    /**
     * Computes bulk workload capacity snapshots for a specific set of employee IDs with custom capacity.
     * Results are deterministically sorted by employee ID ascending.
     *
     * @param employeeIds collection of employee IDs
     * @param capacityHours baseline capacity threshold in hours
     * @return sorted list of workload capacity snapshots
     */
    public List<EmployeeWorkloadCapacity> getWorkloadCapacityForEmployees(Set<Long> employeeIds, double capacityHours) {
        if (employeeIds == null || employeeIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<User> employees = userRepository.findAllById(employeeIds);
        return getWorkloadCapacityForLoadedEmployees(employees, capacityHours);
    }

    /**
     * Computes bulk workload capacity snapshots directly from preloaded {@link User} entities,
     * avoiding a redundant {@code users} table query when callers already loaded authorized users.
     * Results are deterministically sorted by employee ID ascending.
     */
    public List<EmployeeWorkloadCapacity> getWorkloadCapacityForLoadedEmployees(Collection<User> employees) {
        return getWorkloadCapacityForLoadedEmployees(employees, DEFAULT_WEEKLY_CAPACITY_HOURS);
    }

    /**
     * Computes bulk workload capacity snapshots directly from preloaded {@link User} entities with custom capacity.
     */
    public List<EmployeeWorkloadCapacity> getWorkloadCapacityForLoadedEmployees(
            Collection<User> employees,
            double capacityHours) {
        if (employees == null || employees.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, User> uniqueEmployees = new HashMap<>();
        for (User u : employees) {
            if (u != null && u.getId() != null && u.getRole() == Role.EMPLOYEE) {
                uniqueEmployees.putIfAbsent(u.getId(), u);
            }
        }

        if (uniqueEmployees.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> validEmployeeIds = uniqueEmployees.keySet();
        List<TaskAssignment> assignments = taskAssignmentRepository.findByEmployeeIdInWithTask(validEmployeeIds);

        Map<Long, List<TaskAssignment>> assignmentsByEmployee = new HashMap<>();
        for (TaskAssignment ta : assignments) {
            if (ta.getEmployee() != null && ta.getEmployee().getId() != null) {
                assignmentsByEmployee.computeIfAbsent(ta.getEmployee().getId(), k -> new ArrayList<>()).add(ta);
            }
        }

        List<EmployeeWorkloadCapacity> results = new ArrayList<>(uniqueEmployees.size());
        for (User employee : uniqueEmployees.values()) {
            List<TaskAssignment> empAssignments = assignmentsByEmployee.getOrDefault(employee.getId(), Collections.emptyList());
            results.add(buildWorkloadCapacity(employee.getId(), empAssignments, 0.0, capacityHours));
        }

        results.sort(Comparator.comparing(EmployeeWorkloadCapacity::getEmployeeId));
        return results;
    }

    /**
     * Computes bulk workload capacity snapshots for all employees registered with {@code Role.EMPLOYEE}.
     * Executes strictly via bulk queries to prevent N+1 performance bottlenecks.
     *
     * @return sorted list of workload capacity snapshots for all active employees
     */
    public List<EmployeeWorkloadCapacity> getAllEmployeeWorkloadCapacity() {
        return getAllEmployeeWorkloadCapacity(DEFAULT_WEEKLY_CAPACITY_HOURS);
    }

    /**
     * Computes bulk workload capacity snapshots for all employees with custom capacity.
     *
     * @param capacityHours baseline capacity threshold in hours
     * @return sorted list of workload capacity snapshots for all active employees
     */
    public List<EmployeeWorkloadCapacity> getAllEmployeeWorkloadCapacity(double capacityHours) {
        List<User> allEmployees = userRepository.findByRole(Role.EMPLOYEE);
        if (allEmployees.isEmpty()) {
            return Collections.emptyList();
        }

        List<TaskAssignment> allAssignments = taskAssignmentRepository.findByEmployeeRoleWithEmployeeAndTask(Role.EMPLOYEE);

        Map<Long, List<TaskAssignment>> assignmentsByEmployee = new HashMap<>();
        for (TaskAssignment ta : allAssignments) {
            if (ta.getEmployee() != null && ta.getEmployee().getId() != null) {
                assignmentsByEmployee.computeIfAbsent(ta.getEmployee().getId(), k -> new ArrayList<>()).add(ta);
            }
        }

        List<EmployeeWorkloadCapacity> results = new ArrayList<>();
        for (User employee : allEmployees) {
            List<TaskAssignment> empAssignments = assignmentsByEmployee.getOrDefault(employee.getId(), Collections.emptyList());
            results.add(buildWorkloadCapacity(employee.getId(), empAssignments, 0.0, capacityHours));
        }

        results.sort(Comparator.comparing(EmployeeWorkloadCapacity::getEmployeeId));
        return results;
    }

    /**
     * Builds an immutable workload capacity snapshot from assigned tasks and prospective additional hours.
     */
    private EmployeeWorkloadCapacity buildWorkloadCapacity(
            Long employeeId,
            Collection<TaskAssignment> assignments,
            double additionalHours,
            double capacityHours) {
        int activeTaskCount = 0;
        double activeWorkloadHoursRaw = 0.0;
        Set<Long> countedTaskIds = new HashSet<>();

        if (assignments != null) {
            for (TaskAssignment assignment : assignments) {
                Task task = assignment.getTask();
                if (task != null && task.getId() != null && !countedTaskIds.contains(task.getId())) {
                    TaskStatus status = task.getStatus();
                    if (status == TaskStatus.TODO || status == TaskStatus.IN_PROGRESS) {
                        countedTaskIds.add(task.getId());
                        activeTaskCount++;
                        Integer estimated = task.getEstimatedHours();
                        activeWorkloadHoursRaw += (estimated != null ? estimated : 0.0);
                    }
                }
            }
        }

        double activeWorkloadHours = roundToOneDecimal(activeWorkloadHoursRaw);
        double safeCapacityHours = roundToOneDecimal(Math.max(0.0, capacityHours));
        double availableCapacityHours = roundToOneDecimal(Math.max(0.0, safeCapacityHours - activeWorkloadHours));

        double utilizationPercentage;
        if (safeCapacityHours <= 0.0) {
            utilizationPercentage = 100.0;
        } else {
            double rawUtil = (activeWorkloadHours / safeCapacityHours) * 100.0;
            utilizationPercentage = roundToOneDecimal(rawUtil);
        }

        double projectedWorkloadHours = roundToOneDecimal(activeWorkloadHours + additionalHours);
        double projectedUtilizationPercentage;
        if (safeCapacityHours <= 0.0) {
            projectedUtilizationPercentage = 100.0;
        } else {
            double rawProjectedUtil = (projectedWorkloadHours / safeCapacityHours) * 100.0;
            projectedUtilizationPercentage = roundToOneDecimal(rawProjectedUtil);
        }

        CapacityStatus capacityStatus = determineCapacityStatus(projectedUtilizationPercentage, safeCapacityHours);

        return new EmployeeWorkloadCapacity(
                employeeId,
                activeTaskCount,
                activeWorkloadHours,
                safeCapacityHours,
                availableCapacityHours,
                utilizationPercentage,
                projectedWorkloadHours,
                projectedUtilizationPercentage,
                capacityStatus
        );
    }

    /**
     * Determines capacity status based on utilization percentage and capacity threshold.
     */
    public static CapacityStatus determineCapacityStatus(double utilizationPercentage, double capacityHours) {
        if (capacityHours <= 0.0) {
            return CapacityStatus.OVER_CAPACITY;
        }
        if (utilizationPercentage < 75.0) {
            return CapacityStatus.AVAILABLE;
        } else if (utilizationPercentage < 100.0) {
            return CapacityStatus.NEAR_CAPACITY;
        } else if (Double.compare(utilizationPercentage, 100.0) == 0) {
            return CapacityStatus.AT_CAPACITY;
        } else {
            return CapacityStatus.OVER_CAPACITY;
        }
    }

    /**
     * Rounds double value to 1 decimal place using HALF_UP rounding.
     */
    public static double roundToOneDecimal(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0;
        }
        return BigDecimal.valueOf(value)
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
