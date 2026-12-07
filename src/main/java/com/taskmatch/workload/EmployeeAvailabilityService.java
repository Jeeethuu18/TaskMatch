package com.taskmatch.workload;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service providing read-only employee availability metrics derived deterministically
 * from workload and capacity utilization.
 *
 * <p>Supports single-employee lookups, prospective projections, bulk team queries,
 * and project-scoped availability without persistent database mutations.</p>
 */
@Service
@Transactional(readOnly = true)
public class EmployeeAvailabilityService {

    private final UserRepository userRepository;
    private final EmployeeWorkloadCapacityService workloadCapacityService;
    private final ProjectRepository projectRepository;
    private final ProjectMembershipRepository projectMembershipRepository;
    private final UserProfileRepository userProfileRepository;

    @Autowired
    public EmployeeAvailabilityService(
            UserRepository userRepository,
            EmployeeWorkloadCapacityService workloadCapacityService,
            ProjectRepository projectRepository,
            ProjectMembershipRepository projectMembershipRepository,
            @Autowired(required = false) UserProfileRepository userProfileRepository) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository cannot be null");
        this.workloadCapacityService = Objects.requireNonNull(workloadCapacityService, "workloadCapacityService cannot be null");
        this.projectRepository = Objects.requireNonNull(projectRepository, "projectRepository cannot be null");
        this.projectMembershipRepository = Objects.requireNonNull(projectMembershipRepository, "projectMembershipRepository cannot be null");
        this.userProfileRepository = userProfileRepository;
    }

    public EmployeeAvailabilityService(
            UserRepository userRepository,
            EmployeeWorkloadCapacityService workloadCapacityService,
            ProjectRepository projectRepository,
            ProjectMembershipRepository projectMembershipRepository) {
        this(userRepository, workloadCapacityService, projectRepository, projectMembershipRepository, null);
    }

    /**
     * Retrieves current availability metrics for a single employee using standard baseline capacity.
     *
     * @param employeeId unique identifier of the employee
     * @return current availability snapshot
     * @throws ResourceNotFoundException if the employee does not exist or does not hold {@code Role.EMPLOYEE}
     */
    public EmployeeAvailability getEmployeeAvailability(Long employeeId) {
        return getEmployeeAvailabilityProjection(employeeId, 0.0);
    }

    /**
     * Projects prospective availability for a single employee given prospective additional workload hours.
     *
     * @param employeeId unique identifier of the employee
     * @param additionalHours prospective task hours to be allocated (must be non-negative)
     * @return prospective availability snapshot
     * @throws ResourceNotFoundException if the employee does not exist or does not hold {@code Role.EMPLOYEE}
     * @throws IllegalArgumentException if additionalHours is negative or employeeId is invalid
     */
    public EmployeeAvailability getEmployeeAvailabilityProjection(Long employeeId, double additionalHours) {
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

        String firstName = null;
        String lastName = null;
        if (userProfileRepository != null) {
            UserProfile profile = userProfileRepository.findByUserId(employeeId).orElse(null);
            if (profile != null) {
                firstName = profile.getFirstName();
                lastName = profile.getLastName();
            }
        }

        EmployeeWorkloadCapacity workload = workloadCapacityService.projectWorkload(employeeId, additionalHours);
        return buildEmployeeAvailability(employee.getEmail(), firstName, lastName, workload);
    }

    /**
     * Retrieves availability metrics for all registered employees with {@code Role.EMPLOYEE}.
     * Executes strictly via bulk queries to avoid N+1 query patterns.
     * Results are deterministically sorted by employee ID ascending.
     *
     * @return list of availability snapshots for all active employees
     */
    public List<EmployeeAvailability> getAllEmployeeAvailability() {
        List<User> employees = userRepository.findByRole(Role.EMPLOYEE);
        if (employees.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, String> emailMap = employees.stream()
                .collect(Collectors.toMap(User::getId, User::getEmail));

        List<EmployeeWorkloadCapacity> workloads = workloadCapacityService.getAllEmployeeWorkloadCapacity();

        Map<Long, UserProfile> profileMap = Collections.emptyMap();
        if (userProfileRepository != null) {
            List<UserProfile> profiles = userProfileRepository.findByUserIdIn(emailMap.keySet());
            profileMap = profiles.stream()
                    .filter(p -> p.getUser() != null)
                    .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));
        }

        final Map<Long, UserProfile> finalProfileMap = profileMap;
        return workloads.stream()
                .map(w -> {
                    UserProfile p = finalProfileMap.get(w.getEmployeeId());
                    String fn = p != null ? p.getFirstName() : null;
                    String ln = p != null ? p.getLastName() : null;
                    return buildEmployeeAvailability(emailMap.getOrDefault(w.getEmployeeId(), ""), fn, ln, w);
                })
                .sorted(Comparator.comparing(EmployeeAvailability::getEmployeeId))
                .toList();
    }

    /**
     * Retrieves availability metrics for a specific subset of employee IDs.
     * Filters strictly to existing users with {@code Role.EMPLOYEE}.
     * Results are deterministically sorted by employee ID ascending.
     *
     * @param employeeIds collection of target employee IDs
     * @return sorted list of availability snapshots
     */
    public List<EmployeeAvailability> getAvailabilityForEmployees(Set<Long> employeeIds) {
        if (employeeIds == null || employeeIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<User> users = userRepository.findAllById(employeeIds);
        List<User> validEmployees = users.stream()
                .filter(u -> u.getRole() == Role.EMPLOYEE)
                .toList();

        if (validEmployees.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, String> emailMap = validEmployees.stream()
                .collect(Collectors.toMap(User::getId, User::getEmail));

        List<EmployeeWorkloadCapacity> workloads = workloadCapacityService.getWorkloadCapacityForEmployees(emailMap.keySet());

        Map<Long, UserProfile> profileMap = Collections.emptyMap();
        if (userProfileRepository != null) {
            List<UserProfile> profiles = userProfileRepository.findByUserIdIn(emailMap.keySet());
            profileMap = profiles.stream()
                    .filter(p -> p.getUser() != null)
                    .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));
        }

        final Map<Long, UserProfile> finalProfileMap = profileMap;
        return workloads.stream()
                .map(w -> {
                    UserProfile p = finalProfileMap.get(w.getEmployeeId());
                    String fn = p != null ? p.getFirstName() : null;
                    String ln = p != null ? p.getLastName() : null;
                    return buildEmployeeAvailability(emailMap.getOrDefault(w.getEmployeeId(), ""), fn, ln, w);
                })
                .sorted(Comparator.comparing(EmployeeAvailability::getEmployeeId))
                .toList();
    }

    /**
     * Retrieves availability metrics for active {@code Role.EMPLOYEE} members of a specific project.
     * Ensures bounded-query retrieval without N+1 patterns.
     *
     * @param projectId unique identifier of the target project
     * @return sorted list of availability snapshots for project employee members
     * @throws ResourceNotFoundException if the project does not exist
     */
    public List<EmployeeAvailability> getProjectMemberAvailability(Long projectId) {
        if (projectId == null || projectId <= 0) {
            throw new IllegalArgumentException("Project ID must be positive: " + projectId);
        }

        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with ID: " + projectId);
        }

        List<ProjectMembership> memberships = projectMembershipRepository.findByProjectIdWithEmployee(projectId);
        Set<Long> employeeIds = memberships.stream()
                .map(ProjectMembership::getEmployee)
                .filter(Objects::nonNull)
                .filter(u -> u.getRole() == Role.EMPLOYEE)
                .map(User::getId)
                .collect(Collectors.toSet());

        if (employeeIds.isEmpty()) {
            return Collections.emptyList();
        }

        return getAvailabilityForEmployees(employeeIds);
    }

    /**
     * Determines the availability status enum based on utilization percentage and baseline capacity.
     */
    public static AvailabilityStatus determineAvailabilityStatus(double utilizationPercentage, double capacityHours) {
        if (capacityHours <= 0.0) {
            return AvailabilityStatus.OVER_CAPACITY;
        }
        if (utilizationPercentage < 75.0) {
            return AvailabilityStatus.AVAILABLE;
        } else if (utilizationPercentage < 100.0) {
            return AvailabilityStatus.LIMITED;
        } else if (Double.compare(utilizationPercentage, 100.0) == 0) {
            return AvailabilityStatus.UNAVAILABLE;
        } else {
            return AvailabilityStatus.OVER_CAPACITY;
        }
    }

    /**
     * Maps an immutable EmployeeWorkloadCapacity snapshot to an EmployeeAvailability representation with name.
     */
    private EmployeeAvailability buildEmployeeAvailability(String email, String firstName, String lastName, EmployeeWorkloadCapacity workload) {
        double capacityHours = workload.getCapacityHours();
        double activeWorkloadHours = workload.getActiveWorkloadHours();
        double availableCapacityHours = workload.getAvailableCapacityHours();
        double projectedWorkloadHours = workload.getProjectedWorkloadHours();
        double utilizationPercentage = workload.getUtilizationPercentage();
        double projectedUtilizationPercentage = workload.getProjectedUtilizationPercentage();

        double projectedAvailableCapacityHours = EmployeeWorkloadCapacityService.roundToOneDecimal(
                Math.max(0.0, capacityHours - projectedWorkloadHours)
        );

        AvailabilityStatus status = determineAvailabilityStatus(projectedUtilizationPercentage, capacityHours);
        boolean available = projectedAvailableCapacityHours > 0.0;

        return new EmployeeAvailability(
                workload.getEmployeeId(),
                email,
                firstName,
                lastName,
                available,
                capacityHours,
                activeWorkloadHours,
                availableCapacityHours,
                projectedWorkloadHours,
                projectedAvailableCapacityHours,
                utilizationPercentage,
                projectedUtilizationPercentage,
                status
        );
    }

    private EmployeeAvailability buildEmployeeAvailability(String email, EmployeeWorkloadCapacity workload) {
        return buildEmployeeAvailability(email, null, null, workload);
    }
}
