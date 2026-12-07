package com.taskmatch.workload;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

/**
 * REST API controller exposing operational workforce workload, capacity, and availability metrics.
 */
@RestController
@RequestMapping("/api/workload")
public class WorkloadController {

    private final EmployeeWorkloadCapacityService workloadService;
    private final EmployeeAvailabilityService availabilityService;

    @Autowired
    public WorkloadController(
            EmployeeWorkloadCapacityService workloadService,
            EmployeeAvailabilityService availabilityService) {
        this.workloadService = Objects.requireNonNull(workloadService, "workloadService cannot be null");
        this.availabilityService = Objects.requireNonNull(availabilityService, "availabilityService cannot be null");
    }

    public WorkloadController(EmployeeWorkloadCapacityService workloadService) {
        this.workloadService = Objects.requireNonNull(workloadService, "workloadService cannot be null");
        this.availabilityService = null;
    }

    /**
     * Retrieves current workload and capacity metrics for a specific employee.
     *
     * @param employeeId unique identifier of the employee
     * @return current workload and capacity metrics
     */
    @GetMapping("/employees/{employeeId}")
    public ResponseEntity<EmployeeWorkloadCapacity> getEmployeeWorkload(
            @PathVariable Long employeeId) {
        EmployeeWorkloadCapacity result = workloadService.getWorkloadCapacity(employeeId);
        return ResponseEntity.ok(result);
    }

    /**
     * Projects workload and capacity utilization for an employee given prospective additional hours.
     *
     * @param employeeId unique identifier of the employee
     * @param additionalHours additional prospective task hours (must be non-negative)
     * @return prospective workload and capacity projection
     */
    @GetMapping("/employees/{employeeId}/projection")
    public ResponseEntity<EmployeeWorkloadCapacity> getEmployeeWorkloadProjection(
            @PathVariable Long employeeId,
            @RequestParam(defaultValue = "0.0") Double additionalHours) {
        if (additionalHours == null || additionalHours < 0.0) {
            throw new IllegalArgumentException("Additional hours must be non-negative: " + additionalHours);
        }
        EmployeeWorkloadCapacity result = workloadService.projectWorkload(employeeId, additionalHours);
        return ResponseEntity.ok(result);
    }

    /**
     * Retrieves bulk workload and capacity snapshots for all active employees.
     *
     * @return list of workload and capacity metrics sorted by employeeId ascending
     */
    @GetMapping("/employees")
    public ResponseEntity<List<EmployeeWorkloadCapacity>> getAllEmployeeWorkloads() {
        List<EmployeeWorkloadCapacity> results = workloadService.getAllEmployeeWorkloadCapacity();
        return ResponseEntity.ok(results);
    }

    /**
     * Retrieves current availability metrics for a specific employee.
     *
     * @param employeeId unique identifier of the employee
     * @return current availability snapshot
     */
    @GetMapping("/employees/{employeeId}/availability")
    public ResponseEntity<EmployeeAvailability> getEmployeeAvailability(
            @PathVariable Long employeeId) {
        checkAvailabilityServiceConfigured();
        EmployeeAvailability result = availabilityService.getEmployeeAvailability(employeeId);
        return ResponseEntity.ok(result);
    }

    /**
     * Projects prospective availability for an employee given additional workload hours.
     *
     * @param employeeId unique identifier of the employee
     * @param additionalHours additional prospective task hours (must be non-negative)
     * @return prospective availability snapshot
     */
    @GetMapping("/employees/{employeeId}/availability/projection")
    public ResponseEntity<EmployeeAvailability> getEmployeeAvailabilityProjection(
            @PathVariable Long employeeId,
            @RequestParam(defaultValue = "0.0") Double additionalHours) {
        checkAvailabilityServiceConfigured();
        if (additionalHours == null || additionalHours < 0.0) {
            throw new IllegalArgumentException("Additional hours must be non-negative: " + additionalHours);
        }
        EmployeeAvailability result = availabilityService.getEmployeeAvailabilityProjection(employeeId, additionalHours);
        return ResponseEntity.ok(result);
    }

    /**
     * Retrieves bulk availability snapshots for all active employees.
     *
     * @return list of availability snapshots sorted by employeeId ascending
     */
    @GetMapping("/employees/availability")
    public ResponseEntity<List<EmployeeAvailability>> getAllEmployeeAvailability() {
        checkAvailabilityServiceConfigured();
        List<EmployeeAvailability> results = availabilityService.getAllEmployeeAvailability();
        return ResponseEntity.ok(results);
    }

    /**
     * Retrieves availability snapshots for active employee members of a specific project.
     *
     * @param projectId unique identifier of the project
     * @return list of availability snapshots for project employee members
     */
    @GetMapping("/projects/{projectId}/employees/availability")
    public ResponseEntity<List<EmployeeAvailability>> getProjectMemberAvailability(
            @PathVariable Long projectId) {
        checkAvailabilityServiceConfigured();
        List<EmployeeAvailability> results = availabilityService.getProjectMemberAvailability(projectId);
        return ResponseEntity.ok(results);
    }

    private void checkAvailabilityServiceConfigured() {
        if (this.availabilityService == null) {
            throw new IllegalStateException("EmployeeAvailabilityService is not configured");
        }
    }
}
