package com.taskmatch.workload;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkloadControllerTest {

    @Mock
    private EmployeeWorkloadCapacityService workloadService;

    @Mock
    private EmployeeAvailabilityService availabilityService;

    private WorkloadController controller;

    @BeforeEach
    void setUp() {
        controller = new WorkloadController(workloadService, availabilityService);
    }

    @Test
    @DisplayName("getEmployeeWorkload delegates to service and returns 200 OK")
    void testGetEmployeeWorkload() {
        EmployeeWorkloadCapacity mockCapacity = new EmployeeWorkloadCapacity(
                10L, 2, 20.0, 40.0, 20.0, 50.0, 20.0, 50.0, CapacityStatus.AVAILABLE
        );
        when(workloadService.getWorkloadCapacity(10L)).thenReturn(mockCapacity);

        ResponseEntity<EmployeeWorkloadCapacity> response = controller.getEmployeeWorkload(10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockCapacity);
        verify(workloadService).getWorkloadCapacity(10L);
    }

    @Test
    @DisplayName("getEmployeeWorkloadProjection delegates to service and returns 200 OK")
    void testGetEmployeeWorkloadProjection() {
        EmployeeWorkloadCapacity mockCapacity = new EmployeeWorkloadCapacity(
                10L, 2, 20.0, 40.0, 20.0, 50.0, 30.0, 75.0, CapacityStatus.NEAR_CAPACITY
        );
        when(workloadService.projectWorkload(10L, 10.0)).thenReturn(mockCapacity);

        ResponseEntity<EmployeeWorkloadCapacity> response = controller.getEmployeeWorkloadProjection(10L, 10.0);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockCapacity);
        verify(workloadService).projectWorkload(10L, 10.0);
    }

    @Test
    @DisplayName("getEmployeeWorkloadProjection rejects negative additional hours with IllegalArgumentException")
    void testNegativeAdditionalHoursThrows() {
        assertThatThrownBy(() -> controller.getEmployeeWorkloadProjection(10L, -5.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Additional hours must be non-negative");
    }

    @Test
    @DisplayName("getAllEmployeeWorkloads delegates to service and returns 200 OK")
    void testGetAllEmployeeWorkloads() {
        EmployeeWorkloadCapacity emp1 = new EmployeeWorkloadCapacity(
                10L, 1, 10.0, 40.0, 30.0, 25.0, 10.0, 25.0, CapacityStatus.AVAILABLE
        );
        when(workloadService.getAllEmployeeWorkloadCapacity()).thenReturn(List.of(emp1));

        ResponseEntity<List<EmployeeWorkloadCapacity>> response = controller.getAllEmployeeWorkloads();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(emp1);
        verify(workloadService).getAllEmployeeWorkloadCapacity();
    }

    @Test
    @DisplayName("getEmployeeAvailability delegates to service and returns 200 OK")
    void testGetEmployeeAvailability() {
        EmployeeAvailability mockAvailability = new EmployeeAvailability(
                10L, "emp1@taskmatch.com", true, 40.0, 20.0, 20.0, 20.0, 20.0, 50.0, 50.0, AvailabilityStatus.AVAILABLE
        );
        when(availabilityService.getEmployeeAvailability(10L)).thenReturn(mockAvailability);

        ResponseEntity<EmployeeAvailability> response = controller.getEmployeeAvailability(10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockAvailability);
        verify(availabilityService).getEmployeeAvailability(10L);
    }

    @Test
    @DisplayName("getEmployeeAvailabilityProjection delegates to service and returns 200 OK")
    void testGetEmployeeAvailabilityProjection() {
        EmployeeAvailability mockAvailability = new EmployeeAvailability(
                10L, "emp1@taskmatch.com", true, 40.0, 20.0, 20.0, 30.0, 10.0, 50.0, 75.0, AvailabilityStatus.LIMITED
        );
        when(availabilityService.getEmployeeAvailabilityProjection(10L, 10.0)).thenReturn(mockAvailability);

        ResponseEntity<EmployeeAvailability> response = controller.getEmployeeAvailabilityProjection(10L, 10.0);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockAvailability);
        verify(availabilityService).getEmployeeAvailabilityProjection(10L, 10.0);
    }

    @Test
    @DisplayName("getEmployeeAvailabilityProjection rejects negative additional hours with 400")
    void testGetEmployeeAvailabilityProjectionNegativeHoursThrows() {
        assertThatThrownBy(() -> controller.getEmployeeAvailabilityProjection(10L, -2.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Additional hours must be non-negative");
    }

    @Test
    @DisplayName("getAllEmployeeAvailability delegates to service and returns 200 OK")
    void testGetAllEmployeeAvailability() {
        EmployeeAvailability mockAvailability = new EmployeeAvailability(
                10L, "emp1@taskmatch.com", true, 40.0, 20.0, 20.0, 20.0, 20.0, 50.0, 50.0, AvailabilityStatus.AVAILABLE
        );
        when(availabilityService.getAllEmployeeAvailability()).thenReturn(List.of(mockAvailability));

        ResponseEntity<List<EmployeeAvailability>> response = controller.getAllEmployeeAvailability();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(mockAvailability);
        verify(availabilityService).getAllEmployeeAvailability();
    }

    @Test
    @DisplayName("getProjectMemberAvailability delegates to service and returns 200 OK")
    void testGetProjectMemberAvailability() {
        EmployeeAvailability mockAvailability = new EmployeeAvailability(
                10L, "emp1@taskmatch.com", true, 40.0, 20.0, 20.0, 20.0, 20.0, 50.0, 50.0, AvailabilityStatus.AVAILABLE
        );
        when(availabilityService.getProjectMemberAvailability(100L)).thenReturn(List.of(mockAvailability));

        ResponseEntity<List<EmployeeAvailability>> response = controller.getProjectMemberAvailability(100L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(mockAvailability);
        verify(availabilityService).getProjectMemberAvailability(100L);
    }

    @Test
    @DisplayName("Controller throws IllegalStateException when availability service is not configured")
    void testUnconfiguredAvailabilityServiceThrows() {
        WorkloadController unconfiguredController = new WorkloadController(workloadService);

        assertThatThrownBy(() -> unconfiguredController.getEmployeeAvailability(10L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("EmployeeAvailabilityService is not configured");

        assertThatThrownBy(() -> unconfiguredController.getAllEmployeeAvailability())
                .isInstanceOf(IllegalStateException.class);
    }
}
