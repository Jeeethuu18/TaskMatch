package com.taskmatch.analytics;

import com.taskmatch.analytics.dto.AnalyticsOverviewResponse;
import com.taskmatch.analytics.dto.ApplicationAnalytics;
import com.taskmatch.analytics.dto.JobAnalytics;
import com.taskmatch.analytics.dto.ProjectAnalytics;
import com.taskmatch.analytics.dto.TaskAnalytics;
import com.taskmatch.analytics.dto.WorkforceAnalytics;
import com.taskmatch.analytics.dto.WorkloadAnalytics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsControllerTest {

    @Mock
    private AnalyticsService analyticsService;

    private AnalyticsController controller;

    @BeforeEach
    void setUp() {
        controller = new AnalyticsController(analyticsService);
    }

    @Test
    @DisplayName("getOverviewAnalytics delegates to service and returns 200 OK")
    void testGetOverviewAnalytics() {
        AnalyticsOverviewResponse mockOverview = new AnalyticsOverviewResponse(null, null, null, null, null, null);
        when(analyticsService.getOverviewAnalytics()).thenReturn(mockOverview);

        ResponseEntity<AnalyticsOverviewResponse> response = controller.getOverviewAnalytics();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockOverview);
        verify(analyticsService).getOverviewAnalytics();
    }

    @Test
    @DisplayName("getWorkforceAnalytics delegates to service and returns 200 OK")
    void testGetWorkforceAnalytics() {
        WorkforceAnalytics mockWorkforce = WorkforceAnalytics.empty();
        when(analyticsService.getWorkforceAnalytics()).thenReturn(mockWorkforce);

        ResponseEntity<WorkforceAnalytics> response = controller.getWorkforceAnalytics();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockWorkforce);
        verify(analyticsService).getWorkforceAnalytics();
    }

    @Test
    @DisplayName("getJobAnalytics delegates to service and returns 200 OK")
    void testGetJobAnalytics() {
        JobAnalytics mockJobs = JobAnalytics.empty();
        when(analyticsService.getJobAnalytics()).thenReturn(mockJobs);

        ResponseEntity<JobAnalytics> response = controller.getJobAnalytics();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockJobs);
        verify(analyticsService).getJobAnalytics();
    }

    @Test
    @DisplayName("getApplicationAnalytics delegates without param and returns 200 OK")
    void testGetApplicationAnalyticsUnfiltered() {
        ApplicationAnalytics mockApps = ApplicationAnalytics.empty();
        when(analyticsService.getApplicationAnalytics(isNull())).thenReturn(mockApps);

        ResponseEntity<ApplicationAnalytics> response = controller.getApplicationAnalytics(null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockApps);
        verify(analyticsService).getApplicationAnalytics(null);
    }

    @Test
    @DisplayName("getApplicationAnalytics delegates with jobId param and returns 200 OK")
    void testGetApplicationAnalyticsWithJobId() {
        ApplicationAnalytics mockApps = ApplicationAnalytics.empty();
        when(analyticsService.getApplicationAnalytics(eq(10L))).thenReturn(mockApps);

        ResponseEntity<ApplicationAnalytics> response = controller.getApplicationAnalytics(10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockApps);
        verify(analyticsService).getApplicationAnalytics(10L);
    }

    @Test
    @DisplayName("getProjectAnalytics delegates to service and returns 200 OK")
    void testGetProjectAnalytics() {
        ProjectAnalytics mockProjects = ProjectAnalytics.empty();
        when(analyticsService.getProjectAnalytics()).thenReturn(mockProjects);

        ResponseEntity<ProjectAnalytics> response = controller.getProjectAnalytics();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockProjects);
        verify(analyticsService).getProjectAnalytics();
    }

    @Test
    @DisplayName("getTaskAnalytics delegates without param and returns 200 OK")
    void testGetTaskAnalyticsUnfiltered() {
        TaskAnalytics mockTasks = TaskAnalytics.empty();
        when(analyticsService.getTaskAnalytics(isNull())).thenReturn(mockTasks);

        ResponseEntity<TaskAnalytics> response = controller.getTaskAnalytics(null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockTasks);
        verify(analyticsService).getTaskAnalytics(null);
    }

    @Test
    @DisplayName("getTaskAnalytics delegates with projectId param and returns 200 OK")
    void testGetTaskAnalyticsWithProjectId() {
        TaskAnalytics mockTasks = TaskAnalytics.empty();
        when(analyticsService.getTaskAnalytics(eq(5L))).thenReturn(mockTasks);

        ResponseEntity<TaskAnalytics> response = controller.getTaskAnalytics(5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockTasks);
        verify(analyticsService).getTaskAnalytics(5L);
    }

    @Test
    @DisplayName("getWorkloadAnalytics delegates without param and returns 200 OK")
    void testGetWorkloadAnalyticsUnfiltered() {
        WorkloadAnalytics mockWorkload = WorkloadAnalytics.empty();
        when(analyticsService.getWorkloadAnalytics(isNull())).thenReturn(mockWorkload);

        ResponseEntity<WorkloadAnalytics> response = controller.getWorkloadAnalytics(null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockWorkload);
        verify(analyticsService).getWorkloadAnalytics(null);
    }

    @Test
    @DisplayName("getWorkloadAnalytics delegates with projectId param and returns 200 OK")
    void testGetWorkloadAnalyticsWithProjectId() {
        WorkloadAnalytics mockWorkload = WorkloadAnalytics.empty();
        when(analyticsService.getWorkloadAnalytics(eq(5L))).thenReturn(mockWorkload);

        ResponseEntity<WorkloadAnalytics> response = controller.getWorkloadAnalytics(5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(mockWorkload);
        verify(analyticsService).getWorkloadAnalytics(5L);
    }
}
