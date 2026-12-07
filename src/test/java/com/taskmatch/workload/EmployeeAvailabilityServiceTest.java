package com.taskmatch.workload;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.repository.UserRepository;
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
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeAvailabilityServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmployeeWorkloadCapacityService workloadCapacityService;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMembershipRepository projectMembershipRepository;

    private EmployeeAvailabilityService availabilityService;

    private User employee1;
    private User employee2;
    private User managerUser;

    @BeforeEach
    void setUp() {
        availabilityService = new EmployeeAvailabilityService(
                userRepository,
                workloadCapacityService,
                projectRepository,
                projectMembershipRepository
        );

        employee1 = new User("emp1@taskmatch.com", "secret", Role.EMPLOYEE);
        employee1.setId(10L);

        employee2 = new User("emp2@taskmatch.com", "secret", Role.EMPLOYEE);
        employee2.setId(20L);

        managerUser = new User("manager@taskmatch.com", "secret", Role.MANAGER);
        managerUser.setId(99L);
    }

    @Test
    @DisplayName("1. Zero workload -> AVAILABLE status and available boolean is true")
    void testZeroWorkloadYieldsAvailable() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 0, 0.0, 40.0, 40.0, 0.0, 0.0, 0.0, CapacityStatus.AVAILABLE
        );
        when(workloadCapacityService.projectWorkload(10L, 0.0)).thenReturn(mockWorkload);

        EmployeeAvailability availability = availabilityService.getEmployeeAvailability(10L);

        assertThat(availability.getEmployeeId()).isEqualTo(10L);
        assertThat(availability.getEmployeeEmail()).isEqualTo("emp1@taskmatch.com");
        assertThat(availability.isAvailable()).isTrue();
        assertThat(availability.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
        assertThat(availability.getActiveWorkloadHours()).isEqualTo(0.0);
        assertThat(availability.getAvailableCapacityHours()).isEqualTo(40.0);
        assertThat(availability.getProjectedAvailableCapacityHours()).isEqualTo(40.0);
        assertThat(availability.getUtilizationPercentage()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("2. Workload below 75% -> AVAILABLE status")
    void testWorkloadBelow75PercentYieldsAvailable() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 2, 20.0, 40.0, 20.0, 50.0, 20.0, 50.0, CapacityStatus.AVAILABLE
        );
        when(workloadCapacityService.projectWorkload(10L, 0.0)).thenReturn(mockWorkload);

        EmployeeAvailability availability = availabilityService.getEmployeeAvailability(10L);

        assertThat(availability.isAvailable()).isTrue();
        assertThat(availability.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
        assertThat(availability.getAvailableCapacityHours()).isEqualTo(20.0);
        assertThat(availability.getProjectedAvailableCapacityHours()).isEqualTo(20.0);
    }

    @Test
    @DisplayName("3. Exactly 75% workload -> LIMITED status")
    void testExactly75PercentYieldsLimited() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 3, 30.0, 40.0, 10.0, 75.0, 30.0, 75.0, CapacityStatus.NEAR_CAPACITY
        );
        when(workloadCapacityService.projectWorkload(10L, 0.0)).thenReturn(mockWorkload);

        EmployeeAvailability availability = availabilityService.getEmployeeAvailability(10L);

        assertThat(availability.isAvailable()).isTrue();
        assertThat(availability.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.LIMITED);
        assertThat(availability.getAvailableCapacityHours()).isEqualTo(10.0);
    }

    @Test
    @DisplayName("4. Between 75% and 100% workload -> LIMITED status")
    void testBetween75And100PercentYieldsLimited() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 3, 35.0, 40.0, 5.0, 87.5, 35.0, 87.5, CapacityStatus.NEAR_CAPACITY
        );
        when(workloadCapacityService.projectWorkload(10L, 0.0)).thenReturn(mockWorkload);

        EmployeeAvailability availability = availabilityService.getEmployeeAvailability(10L);

        assertThat(availability.isAvailable()).isTrue();
        assertThat(availability.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.LIMITED);
        assertThat(availability.getAvailableCapacityHours()).isEqualTo(5.0);
    }

    @Test
    @DisplayName("5. Exactly 100% workload -> UNAVAILABLE status and available boolean is false")
    void testExactly100PercentYieldsUnavailable() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 4, 40.0, 40.0, 0.0, 100.0, 40.0, 100.0, CapacityStatus.AT_CAPACITY
        );
        when(workloadCapacityService.projectWorkload(10L, 0.0)).thenReturn(mockWorkload);

        EmployeeAvailability availability = availabilityService.getEmployeeAvailability(10L);

        assertThat(availability.isAvailable()).isFalse();
        assertThat(availability.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.UNAVAILABLE);
        assertThat(availability.getAvailableCapacityHours()).isEqualTo(0.0);
        assertThat(availability.getProjectedAvailableCapacityHours()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("6. Above 100% workload -> OVER_CAPACITY status and available boolean is false")
    void testAbove100PercentYieldsOverCapacity() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 5, 45.0, 40.0, 0.0, 112.5, 45.0, 112.5, CapacityStatus.OVER_CAPACITY
        );
        when(workloadCapacityService.projectWorkload(10L, 0.0)).thenReturn(mockWorkload);

        EmployeeAvailability availability = availabilityService.getEmployeeAvailability(10L);

        assertThat(availability.isAvailable()).isFalse();
        assertThat(availability.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.OVER_CAPACITY);
        assertThat(availability.getAvailableCapacityHours()).isEqualTo(0.0);
        assertThat(availability.getProjectedAvailableCapacityHours()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("7. Zero capacity -> OVER_CAPACITY and available is false")
    void testZeroCapacityYieldsOverCapacity() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 0, 0.0, 0.0, 0.0, 100.0, 0.0, 100.0, CapacityStatus.OVER_CAPACITY
        );
        when(workloadCapacityService.projectWorkload(10L, 0.0)).thenReturn(mockWorkload);

        EmployeeAvailability availability = availabilityService.getEmployeeAvailability(10L);

        assertThat(availability.isAvailable()).isFalse();
        assertThat(availability.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.OVER_CAPACITY);
        assertThat(availability.getCapacityHours()).isEqualTo(0.0);
        assertThat(availability.getAvailableCapacityHours()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("8. Negative/invalid capacity safety in determineAvailabilityStatus")
    void testNegativeCapacitySafety() {
        AvailabilityStatus status = EmployeeAvailabilityService.determineAvailabilityStatus(50.0, -10.0);
        assertThat(status).isEqualTo(AvailabilityStatus.OVER_CAPACITY);

        AvailabilityStatus zeroCap = EmployeeAvailabilityService.determineAvailabilityStatus(0.0, 0.0);
        assertThat(zeroCap).isEqualTo(AvailabilityStatus.OVER_CAPACITY);
    }

    @Test
    @DisplayName("9. Available capacity hours calculation: max(0.0, capacity - workload)")
    void testAvailableCapacityCalculation() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 2, 25.5, 40.0, 14.5, 63.8, 25.5, 63.8, CapacityStatus.AVAILABLE
        );
        when(workloadCapacityService.projectWorkload(10L, 0.0)).thenReturn(mockWorkload);

        EmployeeAvailability availability = availabilityService.getEmployeeAvailability(10L);

        assertThat(availability.getAvailableCapacityHours()).isEqualTo(14.5);
        assertThat(availability.getProjectedAvailableCapacityHours()).isEqualTo(14.5);
    }

    @Test
    @DisplayName("10. Available boolean is strictly true when available capacity is positive")
    void testAvailableBoolean() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 1, 10.0, 40.0, 30.0, 25.0, 10.0, 25.0, CapacityStatus.AVAILABLE
        );
        when(workloadCapacityService.projectWorkload(10L, 0.0)).thenReturn(mockWorkload);

        EmployeeAvailability availability = availabilityService.getEmployeeAvailability(10L);

        assertThat(availability.isAvailable()).isTrue();
    }

    @Test
    @DisplayName("11. Projected workload calculation")
    void testProjectedWorkload() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 2, 25.0, 40.0, 15.0, 62.5, 35.0, 87.5, CapacityStatus.NEAR_CAPACITY
        );
        when(workloadCapacityService.projectWorkload(10L, 10.0)).thenReturn(mockWorkload);

        EmployeeAvailability projection = availabilityService.getEmployeeAvailabilityProjection(10L, 10.0);

        assertThat(projection.getActiveWorkloadHours()).isEqualTo(25.0);
        assertThat(projection.getProjectedWorkloadHours()).isEqualTo(35.0);
    }

    @Test
    @DisplayName("12. Projected available capacity calculation")
    void testProjectedAvailableCapacity() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 2, 25.0, 40.0, 15.0, 62.5, 35.0, 87.5, CapacityStatus.NEAR_CAPACITY
        );
        when(workloadCapacityService.projectWorkload(10L, 10.0)).thenReturn(mockWorkload);

        EmployeeAvailability projection = availabilityService.getEmployeeAvailabilityProjection(10L, 10.0);

        assertThat(projection.getAvailableCapacityHours()).isEqualTo(15.0);
        assertThat(projection.getProjectedAvailableCapacityHours()).isEqualTo(5.0);
        assertThat(projection.isAvailable()).isTrue();
    }

    @Test
    @DisplayName("13. Projection crossing 75% -> status transitions from AVAILABLE to LIMITED")
    void testProjectionCrossing75Percent() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        // Current: 20h (50%), Projected +15h = 35h (87.5%)
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 1, 20.0, 40.0, 20.0, 50.0, 35.0, 87.5, CapacityStatus.NEAR_CAPACITY
        );
        when(workloadCapacityService.projectWorkload(10L, 15.0)).thenReturn(mockWorkload);

        EmployeeAvailability projection = availabilityService.getEmployeeAvailabilityProjection(10L, 15.0);

        assertThat(projection.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.LIMITED);
        assertThat(projection.isAvailable()).isTrue();
        assertThat(projection.getProjectedAvailableCapacityHours()).isEqualTo(5.0);
    }

    @Test
    @DisplayName("14. Projection reaching 100% -> status transitions to UNAVAILABLE, available is false")
    void testProjectionReaching100Percent() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        // Current: 20h (50%), Projected +20h = 40h (100.0%)
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 1, 20.0, 40.0, 20.0, 50.0, 40.0, 100.0, CapacityStatus.AT_CAPACITY
        );
        when(workloadCapacityService.projectWorkload(10L, 20.0)).thenReturn(mockWorkload);

        EmployeeAvailability projection = availabilityService.getEmployeeAvailabilityProjection(10L, 20.0);

        assertThat(projection.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.UNAVAILABLE);
        assertThat(projection.isAvailable()).isFalse();
        assertThat(projection.getProjectedAvailableCapacityHours()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("15. Projection exceeding 100% -> status transitions to OVER_CAPACITY, available is false")
    void testProjectionExceeding100Percent() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        // Current: 20h (50%), Projected +25h = 45h (112.5%)
        EmployeeWorkloadCapacity mockWorkload = new EmployeeWorkloadCapacity(
                10L, 1, 20.0, 40.0, 20.0, 50.0, 45.0, 112.5, CapacityStatus.OVER_CAPACITY
        );
        when(workloadCapacityService.projectWorkload(10L, 25.0)).thenReturn(mockWorkload);

        EmployeeAvailability projection = availabilityService.getEmployeeAvailabilityProjection(10L, 25.0);

        assertThat(projection.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.OVER_CAPACITY);
        assertThat(projection.isAvailable()).isFalse();
        assertThat(projection.getProjectedAvailableCapacityHours()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("16. Negative additionalHours rejected with IllegalArgumentException")
    void testNegativeAdditionalHoursRejected() {
        assertThatThrownBy(() -> availabilityService.getEmployeeAvailabilityProjection(10L, -5.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Additional hours must be non-negative");
    }

    @Test
    @DisplayName("17. Nonexistent employee throws ResourceNotFoundException")
    void testNonexistentEmployeeThrows404() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> availabilityService.getEmployeeAvailability(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Employee not found with ID: 999");
    }

    @Test
    @DisplayName("18. Non-EMPLOYEE user throws ResourceNotFoundException")
    void testNonEmployeeUserThrows404() {
        when(userRepository.findById(99L)).thenReturn(Optional.of(managerUser));

        assertThatThrownBy(() -> availabilityService.getEmployeeAvailability(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Employee not found with ID: 99");
    }

    @Test
    @DisplayName("19. Bulk retrieval for all employees executes zero N+1 and returns all availability")
    void testGetAllEmployeeAvailability() {
        when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(employee1, employee2));
        EmployeeWorkloadCapacity w1 = new EmployeeWorkloadCapacity(
                10L, 1, 10.0, 40.0, 30.0, 25.0, 10.0, 25.0, CapacityStatus.AVAILABLE
        );
        EmployeeWorkloadCapacity w2 = new EmployeeWorkloadCapacity(
                20L, 3, 35.0, 40.0, 5.0, 87.5, 35.0, 87.5, CapacityStatus.NEAR_CAPACITY
        );
        when(workloadCapacityService.getAllEmployeeWorkloadCapacity()).thenReturn(List.of(w1, w2));

        List<EmployeeAvailability> results = availabilityService.getAllEmployeeAvailability();

        assertThat(results).hasSize(2);
        assertThat(results.get(0).getEmployeeId()).isEqualTo(10L);
        assertThat(results.get(0).getEmployeeEmail()).isEqualTo("emp1@taskmatch.com");
        assertThat(results.get(0).getAvailabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);

        assertThat(results.get(1).getEmployeeId()).isEqualTo(20L);
        assertThat(results.get(1).getEmployeeEmail()).isEqualTo("emp2@taskmatch.com");
        assertThat(results.get(1).getAvailabilityStatus()).isEqualTo(AvailabilityStatus.LIMITED);
    }

    @Test
    @DisplayName("20. Subset retrieval filters strictly to valid employees")
    void testGetAvailabilityForEmployeesSubset() {
        when(userRepository.findAllById(Set.of(10L, 99L))).thenReturn(List.of(employee1, managerUser));
        EmployeeWorkloadCapacity w1 = new EmployeeWorkloadCapacity(
                10L, 1, 10.0, 40.0, 30.0, 25.0, 10.0, 25.0, CapacityStatus.AVAILABLE
        );
        when(workloadCapacityService.getWorkloadCapacityForEmployees(Set.of(10L))).thenReturn(List.of(w1));

        List<EmployeeAvailability> results = availabilityService.getAvailabilityForEmployees(Set.of(10L, 99L));

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getEmployeeId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("21. Deterministic employeeId ASC ordering in bulk results")
    void testDeterministicEmployeeIdOrdering() {
        when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(employee2, employee1));
        EmployeeWorkloadCapacity w1 = new EmployeeWorkloadCapacity(
                10L, 1, 10.0, 40.0, 30.0, 25.0, 10.0, 25.0, CapacityStatus.AVAILABLE
        );
        EmployeeWorkloadCapacity w2 = new EmployeeWorkloadCapacity(
                20L, 1, 20.0, 40.0, 20.0, 50.0, 20.0, 50.0, CapacityStatus.AVAILABLE
        );
        // deliberately pass in reverse order from workload service
        when(workloadCapacityService.getAllEmployeeWorkloadCapacity()).thenReturn(List.of(w2, w1));

        List<EmployeeAvailability> results = availabilityService.getAllEmployeeAvailability();

        assertThat(results).hasSize(2);
        assertThat(results.get(0).getEmployeeId()).isEqualTo(10L);
        assertThat(results.get(1).getEmployeeId()).isEqualTo(20L);
    }

    @Test
    @DisplayName("22. Empty employee pool returns empty list")
    void testEmptyPoolReturnsEmptyList() {
        when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(Collections.emptyList());

        List<EmployeeAvailability> results = availabilityService.getAllEmployeeAvailability();

        assertThat(results).isEmpty();
    }

    @Test
    @DisplayName("23. Consistency with Stage 9.1 workload result")
    void testConsistencyWithStage91WorkloadResult() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        EmployeeWorkloadCapacity w = new EmployeeWorkloadCapacity(
                10L, 2, 28.0, 40.0, 12.0, 70.0, 28.0, 70.0, CapacityStatus.AVAILABLE
        );
        when(workloadCapacityService.projectWorkload(10L, 0.0)).thenReturn(w);

        EmployeeAvailability a = availabilityService.getEmployeeAvailability(10L);

        assertThat(a.getEmployeeId()).isEqualTo(w.getEmployeeId());
        assertThat(a.getCapacityHours()).isEqualTo(w.getCapacityHours());
        assertThat(a.getActiveWorkloadHours()).isEqualTo(w.getActiveWorkloadHours());
        assertThat(a.getAvailableCapacityHours()).isEqualTo(w.getAvailableCapacityHours());
        assertThat(a.getUtilizationPercentage()).isEqualTo(w.getUtilizationPercentage());
        assertThat(a.getProjectedWorkloadHours()).isEqualTo(w.getProjectedWorkloadHours());
        assertThat(a.getProjectedUtilizationPercentage()).isEqualTo(w.getProjectedUtilizationPercentage());
    }

    @Test
    @DisplayName("24. Rounding behavior preserves 1 decimal place")
    void testRoundingBehavior() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(employee1));
        // 13.333 workload, 40 capacity -> util = 33.3%
        EmployeeWorkloadCapacity w = new EmployeeWorkloadCapacity(
                10L, 1, 13.3, 40.0, 26.7, 33.3, 13.3, 33.3, CapacityStatus.AVAILABLE
        );
        when(workloadCapacityService.projectWorkload(10L, 0.0)).thenReturn(w);

        EmployeeAvailability a = availabilityService.getEmployeeAvailability(10L);

        assertThat(a.getActiveWorkloadHours()).isEqualTo(13.3);
        assertThat(a.getAvailableCapacityHours()).isEqualTo(26.7);
        assertThat(a.getProjectedAvailableCapacityHours()).isEqualTo(26.7);
        assertThat(a.getUtilizationPercentage()).isEqualTo(33.3);
    }

    @Test
    @DisplayName("25. Project member availability returns active employee members")
    void testProjectMemberAvailabilitySuccess() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        Project project = new Project("Test Project", "Desc", managerUser);
        project.setId(100L);

        ProjectMembership pm1 = new ProjectMembership(project, employee1, ProjectMembershipRole.CONTRIBUTOR);
        ProjectMembership pm2 = new ProjectMembership(project, managerUser, ProjectMembershipRole.LEAD); // should be filtered out
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(List.of(pm1, pm2));

        when(userRepository.findAllById(Set.of(10L))).thenReturn(List.of(employee1));
        EmployeeWorkloadCapacity w1 = new EmployeeWorkloadCapacity(
                10L, 1, 10.0, 40.0, 30.0, 25.0, 10.0, 25.0, CapacityStatus.AVAILABLE
        );
        when(workloadCapacityService.getWorkloadCapacityForEmployees(Set.of(10L))).thenReturn(List.of(w1));

        List<EmployeeAvailability> results = availabilityService.getProjectMemberAvailability(100L);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getEmployeeId()).isEqualTo(10L);
        assertThat(results.get(0).getEmployeeEmail()).isEqualTo("emp1@taskmatch.com");
    }

    @Test
    @DisplayName("26. Project member availability for nonexistent project throws ResourceNotFoundException")
    void testProjectMemberAvailabilityNonexistentProjectThrows404() {
        when(projectRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> availabilityService.getProjectMemberAvailability(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Project not found with ID: 999");
    }

    @Test
    @DisplayName("27. Project member availability with empty memberships returns empty list")
    void testProjectMemberAvailabilityEmptyMemberships() {
        when(projectRepository.existsById(100L)).thenReturn(true);
        when(projectMembershipRepository.findByProjectIdWithEmployee(100L)).thenReturn(Collections.emptyList());

        List<EmployeeAvailability> results = availabilityService.getProjectMemberAvailability(100L);

        assertThat(results).isEmpty();
    }

    @Test
    @DisplayName("28. EmployeeAvailability DTO equals, hashCode, and toString")
    void testEmployeeAvailabilityDtoContract() {
        EmployeeAvailability a1 = new EmployeeAvailability(
                10L, "emp1@taskmatch.com", true, 40.0, 20.0, 20.0, 20.0, 20.0, 50.0, 50.0, AvailabilityStatus.AVAILABLE
        );
        EmployeeAvailability a2 = new EmployeeAvailability(
                10L, "emp1@taskmatch.com", true, 40.0, 20.0, 20.0, 20.0, 20.0, 50.0, 50.0, AvailabilityStatus.AVAILABLE
        );
        EmployeeAvailability a3 = new EmployeeAvailability(
                20L, "emp2@taskmatch.com", false, 40.0, 40.0, 0.0, 40.0, 0.0, 100.0, 100.0, AvailabilityStatus.UNAVAILABLE
        );

        assertThat(a1).isEqualTo(a2);
        assertThat(a1.hashCode()).isEqualTo(a2.hashCode());
        assertThat(a1).isNotEqualTo(a3);
        assertThat(a1.toString()).contains("emp1@taskmatch.com").contains("AVAILABLE");
    }

    @Test
    @DisplayName("29. EmployeeAvailability DTO validation guards against negative values and nulls")
    void testEmployeeAvailabilityValidationGuards() {
        assertThatThrownBy(() -> new EmployeeAvailability(
                null, "email", true, 40.0, 0.0, 40.0, 0.0, 40.0, 0.0, 0.0, AvailabilityStatus.AVAILABLE
        )).isInstanceOf(NullPointerException.class);

        assertThatThrownBy(() -> new EmployeeAvailability(
                10L, null, true, 40.0, 0.0, 40.0, 0.0, 40.0, 0.0, 0.0, AvailabilityStatus.AVAILABLE
        )).isInstanceOf(NullPointerException.class);

        assertThatThrownBy(() -> new EmployeeAvailability(
                10L, "email", true, 40.0, 0.0, 40.0, 0.0, 40.0, 0.0, 0.0, null
        )).isInstanceOf(NullPointerException.class);

        assertThatThrownBy(() -> new EmployeeAvailability(
                10L, "email", true, 40.0, -1.0, 40.0, 0.0, 40.0, 0.0, 0.0, AvailabilityStatus.AVAILABLE
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("30. getAllEmployeeAvailability populates firstName and lastName when UserProfileRepository is configured")
    void testGetAllEmployeeAvailabilityWithProfileNames() {
        com.taskmatch.user.UserProfileRepository mockProfileRepo = org.mockito.Mockito.mock(com.taskmatch.user.UserProfileRepository.class);
        EmployeeAvailabilityService serviceWithProfiles = new EmployeeAvailabilityService(
                userRepository, workloadCapacityService, projectRepository, projectMembershipRepository, mockProfileRepo
        );

        when(userRepository.findByRole(com.taskmatch.entity.Role.EMPLOYEE)).thenReturn(List.of(employee1));
        EmployeeWorkloadCapacity w = new EmployeeWorkloadCapacity(
                10L, 1, 10.0, 40.0, 30.0, 25.0, 10.0, 25.0, CapacityStatus.AVAILABLE
        );
        when(workloadCapacityService.getAllEmployeeWorkloadCapacity()).thenReturn(List.of(w));

        com.taskmatch.user.UserProfile profile = new com.taskmatch.user.UserProfile(employee1);
        profile.updateBasicInfo("Alice", "Smith", null, null, null);
        when(mockProfileRepo.findByUserIdIn(Set.of(10L))).thenReturn(List.of(profile));

        List<EmployeeAvailability> results = serviceWithProfiles.getAllEmployeeAvailability();
        assertThat(results).hasSize(1);
        EmployeeAvailability emp = results.get(0);
        assertThat(emp.getEmployeeId()).isEqualTo(10L);
        assertThat(emp.getEmployeeEmail()).isEqualTo("emp1@taskmatch.com");
        assertThat(emp.getFirstName()).isEqualTo("Alice");
        assertThat(emp.getLastName()).isEqualTo("Smith");
    }

    @Test
    @DisplayName("31. EmployeeAvailability DTO preserves firstName and lastName getters, equals, and hashCode")
    void testEmployeeAvailabilityWithNamesDtoContract() {
        EmployeeAvailability a1 = new EmployeeAvailability(
                10L, "emp1@taskmatch.com", "John", "Doe", true, 40.0, 20.0, 20.0, 20.0, 20.0, 50.0, 50.0, AvailabilityStatus.AVAILABLE
        );
        EmployeeAvailability a2 = new EmployeeAvailability(
                10L, "emp1@taskmatch.com", "John", "Doe", true, 40.0, 20.0, 20.0, 20.0, 20.0, 50.0, 50.0, AvailabilityStatus.AVAILABLE
        );
        EmployeeAvailability a3 = new EmployeeAvailability(
                10L, "emp1@taskmatch.com", "Jane", "Doe", true, 40.0, 20.0, 20.0, 20.0, 20.0, 50.0, 50.0, AvailabilityStatus.AVAILABLE
        );

        assertThat(a1.getFirstName()).isEqualTo("John");
        assertThat(a1.getLastName()).isEqualTo("Doe");
        assertThat(a1).isEqualTo(a2);
        assertThat(a1.hashCode()).isEqualTo(a2.hashCode());
        assertThat(a1).isNotEqualTo(a3);
        assertThat(a1.toString()).contains("firstName='John'").contains("lastName='Doe'");
    }
}
