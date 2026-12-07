package com.taskmatch.analytics;

import com.taskmatch.analytics.dto.AnalyticsOverviewResponse;
import com.taskmatch.analytics.dto.ApplicationAnalytics;
import com.taskmatch.analytics.dto.JobAnalytics;
import com.taskmatch.analytics.dto.ProjectAnalytics;
import com.taskmatch.analytics.dto.TaskAnalytics;
import com.taskmatch.analytics.dto.WorkforceAnalytics;
import com.taskmatch.analytics.dto.WorkloadAnalytics;
import com.taskmatch.application.ApplicationStatus;
import com.taskmatch.application.JobApplicationRepository;
import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.project.ProjectStatus;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.workload.CapacityStatus;
import com.taskmatch.workload.EmployeeWorkloadCapacity;
import com.taskmatch.workload.EmployeeWorkloadCapacityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JobRepository jobRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMembershipRepository projectMembershipRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private EmployeeWorkloadCapacityService workloadCapacityService;

    private AnalyticsService service;

    @BeforeEach
    void setUp() {
        service = new AnalyticsService(
                userRepository,
                jobRepository,
                jobApplicationRepository,
                projectRepository,
                projectMembershipRepository,
                taskRepository,
                workloadCapacityService
        );
    }

    @Test
    @DisplayName("getWorkforceAnalytics aggregates users across all organizational roles")
    void testWorkforceAnalytics() {
        when(userRepository.count()).thenReturn(15L);
        when(userRepository.countByRole(Role.EMPLOYEE)).thenReturn(8L);
        when(userRepository.countByRole(Role.CANDIDATE)).thenReturn(4L);
        when(userRepository.countByRole(Role.HR)).thenReturn(1L);
        when(userRepository.countByRole(Role.MANAGER)).thenReturn(1L);
        when(userRepository.countByRole(Role.ADMIN)).thenReturn(1L);

        WorkforceAnalytics result = service.getWorkforceAnalytics();

        assertThat(result.getTotalUsers()).isEqualTo(15L);
        assertThat(result.getTotalEmployees()).isEqualTo(8L);
        assertThat(result.getTotalCandidates()).isEqualTo(4L);
        assertThat(result.getTotalHr()).isEqualTo(1L);
        assertThat(result.getTotalManagers()).isEqualTo(1L);
        assertThat(result.getTotalAdmins()).isEqualTo(1L);
        assertThat(result.getCountByRole()).containsEntry("EMPLOYEE", 8L)
                .containsEntry("CANDIDATE", 4L)
                .containsEntry("HR", 1L)
                .containsEntry("MANAGER", 1L)
                .containsEntry("ADMIN", 1L);
    }

    @Test
    @DisplayName("getWorkforceAnalytics handles empty database safely")
    void testWorkforceAnalyticsEmpty() {
        when(userRepository.count()).thenReturn(0L);
        when(userRepository.countByRole(any(Role.class))).thenReturn(0L);

        WorkforceAnalytics result = service.getWorkforceAnalytics();

        assertThat(result.getTotalUsers()).isEqualTo(0L);
        assertThat(result.getTotalEmployees()).isEqualTo(0L);
        assertThat(result.getCountByRole()).containsEntry("EMPLOYEE", 0L);
    }

    @Test
    @DisplayName("getJobAnalytics aggregates jobs by publication statuses")
    void testJobAnalytics() {
        when(jobRepository.count()).thenReturn(10L);
        when(jobRepository.countByStatus(JobStatus.OPEN)).thenReturn(6L);
        when(jobRepository.countByStatus(JobStatus.CLOSED)).thenReturn(3L);
        when(jobRepository.countByStatus(JobStatus.DRAFT)).thenReturn(1L);

        JobAnalytics result = service.getJobAnalytics();

        assertThat(result.getTotalJobs()).isEqualTo(10L);
        assertThat(result.getOpenJobs()).isEqualTo(6L);
        assertThat(result.getClosedJobs()).isEqualTo(3L);
        assertThat(result.getDraftJobs()).isEqualTo(1L);
        assertThat(result.getCountByStatus()).containsEntry("OPEN", 6L)
                .containsEntry("CLOSED", 3L)
                .containsEntry("DRAFT", 1L);
    }

    @Test
    @DisplayName("getJobAnalytics handles empty job repository safely")
    void testJobAnalyticsEmpty() {
        when(jobRepository.count()).thenReturn(0L);
        when(jobRepository.countByStatus(any(JobStatus.class))).thenReturn(0L);

        JobAnalytics result = service.getJobAnalytics();

        assertThat(result.getTotalJobs()).isEqualTo(0L);
        assertThat(result.getOpenJobs()).isEqualTo(0L);
        assertThat(result.getCountByStatus()).containsEntry("OPEN", 0L);
    }

    @Test
    @DisplayName("getApplicationAnalytics aggregates applications across pipeline stages and computes average per job")
    void testApplicationAnalyticsUnfiltered() {
        when(jobApplicationRepository.count()).thenReturn(20L);
        when(jobApplicationRepository.countByStatus(ApplicationStatus.APPLIED)).thenReturn(5L);
        when(jobApplicationRepository.countByStatus(ApplicationStatus.UNDER_REVIEW)).thenReturn(4L);
        when(jobApplicationRepository.countByStatus(ApplicationStatus.SHORTLISTED)).thenReturn(3L);
        when(jobApplicationRepository.countByStatus(ApplicationStatus.REJECTED)).thenReturn(4L);
        when(jobApplicationRepository.countByStatus(ApplicationStatus.ACCEPTED)).thenReturn(2L);
        when(jobApplicationRepository.countByStatus(ApplicationStatus.WITHDRAWN)).thenReturn(2L);
        when(jobRepository.count()).thenReturn(3L); // 20 / 3 = 6.6667 -> 6.7

        ApplicationAnalytics result = service.getApplicationAnalytics(null);

        assertThat(result.getTotalApplications()).isEqualTo(20L);
        assertThat(result.getAppliedCount()).isEqualTo(5L);
        assertThat(result.getUnderReviewCount()).isEqualTo(4L);
        assertThat(result.getShortlistedCount()).isEqualTo(3L);
        assertThat(result.getRejectedCount()).isEqualTo(4L);
        assertThat(result.getAcceptedCount()).isEqualTo(2L);
        assertThat(result.getWithdrawnCount()).isEqualTo(2L);
        assertThat(result.getAverageApplicationsPerJob()).isEqualTo(6.7);
        assertThat(result.getCountByStatus()).containsEntry("APPLIED", 5L)
                .containsEntry("ACCEPTED", 2L);
    }

    @Test
    @DisplayName("getApplicationAnalytics scopes metrics to specific jobId when provided")
    void testApplicationAnalyticsFilteredByJobId() {
        when(jobRepository.existsById(10L)).thenReturn(true);
        when(jobApplicationRepository.countByJobId(10L)).thenReturn(7L);
        when(jobApplicationRepository.countByJobIdAndStatus(10L, ApplicationStatus.APPLIED)).thenReturn(2L);
        when(jobApplicationRepository.countByJobIdAndStatus(10L, ApplicationStatus.UNDER_REVIEW)).thenReturn(2L);
        when(jobApplicationRepository.countByJobIdAndStatus(10L, ApplicationStatus.SHORTLISTED)).thenReturn(1L);
        when(jobApplicationRepository.countByJobIdAndStatus(10L, ApplicationStatus.REJECTED)).thenReturn(1L);
        when(jobApplicationRepository.countByJobIdAndStatus(10L, ApplicationStatus.ACCEPTED)).thenReturn(1L);
        when(jobApplicationRepository.countByJobIdAndStatus(10L, ApplicationStatus.WITHDRAWN)).thenReturn(0L);

        ApplicationAnalytics result = service.getApplicationAnalytics(10L);

        assertThat(result.getTotalApplications()).isEqualTo(7L);
        assertThat(result.getAppliedCount()).isEqualTo(2L);
        assertThat(result.getAcceptedCount()).isEqualTo(1L);
        assertThat(result.getAverageApplicationsPerJob()).isEqualTo(7.0);
    }

    @Test
    @DisplayName("getApplicationAnalytics throws ResourceNotFoundException when jobId does not exist")
    void testApplicationAnalyticsJobNotFound() {
        when(jobRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.getApplicationAnalytics(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Job not found with ID: 999");
    }

    @Test
    @DisplayName("getApplicationAnalytics throws IllegalArgumentException when jobId is non-positive")
    void testApplicationAnalyticsInvalidJobId() {
        assertThatThrownBy(() -> service.getApplicationAnalytics(0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Job ID must be positive");
    }

    @Test
    @DisplayName("getProjectAnalytics aggregates projects by status and calculates average members")
    void testProjectAnalytics() {
        when(projectRepository.count()).thenReturn(4L);
        when(projectRepository.countByStatus(ProjectStatus.PLANNING)).thenReturn(1L);
        when(projectRepository.countByStatus(ProjectStatus.ACTIVE)).thenReturn(2L);
        when(projectRepository.countByStatus(ProjectStatus.ON_HOLD)).thenReturn(0L);
        when(projectRepository.countByStatus(ProjectStatus.COMPLETED)).thenReturn(1L);
        when(projectRepository.countByStatus(ProjectStatus.CANCELLED)).thenReturn(0L);
        when(projectMembershipRepository.count()).thenReturn(10L); // 10 / 4 = 2.5

        ProjectAnalytics result = service.getProjectAnalytics();

        assertThat(result.getTotalProjects()).isEqualTo(4L);
        assertThat(result.getActiveProjects()).isEqualTo(2L);
        assertThat(result.getCompletedProjects()).isEqualTo(1L);
        assertThat(result.getTotalProjectMemberships()).isEqualTo(10L);
        assertThat(result.getAverageMembersPerProject()).isEqualTo(2.5);
        assertThat(result.getCountByStatus()).containsEntry("ACTIVE", 2L);
    }

    @Test
    @DisplayName("getProjectAnalytics handles empty projects repository safely")
    void testProjectAnalyticsEmpty() {
        when(projectRepository.count()).thenReturn(0L);
        when(projectRepository.countByStatus(any(ProjectStatus.class))).thenReturn(0L);
        when(projectMembershipRepository.count()).thenReturn(0L);

        ProjectAnalytics result = service.getProjectAnalytics();

        assertThat(result.getTotalProjects()).isEqualTo(0L);
        assertThat(result.getAverageMembersPerProject()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("getTaskAnalytics aggregates task statuses, completion rate, and overdue tasks")
    void testTaskAnalyticsUnfiltered() {
        when(taskRepository.count()).thenReturn(8L);
        when(taskRepository.countByStatus(TaskStatus.TODO)).thenReturn(2L);
        when(taskRepository.countByStatus(TaskStatus.IN_PROGRESS)).thenReturn(2L);
        when(taskRepository.countByStatus(TaskStatus.COMPLETED)).thenReturn(3L);
        when(taskRepository.countByStatus(TaskStatus.CANCELLED)).thenReturn(1L);
        when(taskRepository.countOverdueTasks(any(LocalDate.class))).thenReturn(1L);

        // Completion rate: 3 / 8 * 100 = 37.5%
        TaskAnalytics result = service.getTaskAnalytics(null);

        assertThat(result.getTotalTasks()).isEqualTo(8L);
        assertThat(result.getTodoTasks()).isEqualTo(2L);
        assertThat(result.getInProgressTasks()).isEqualTo(2L);
        assertThat(result.getCompletedTasks()).isEqualTo(3L);
        assertThat(result.getCancelledTasks()).isEqualTo(1L);
        assertThat(result.getOverdueTasks()).isEqualTo(1L);
        assertThat(result.getCompletionRatePercentage()).isEqualTo(37.5);
    }

    @Test
    @DisplayName("getTaskAnalytics scopes metrics to specific projectId when provided")
    void testTaskAnalyticsFilteredByProjectId() {
        when(projectRepository.existsById(5L)).thenReturn(true);
        when(taskRepository.countByProjectId(5L)).thenReturn(4L);
        when(taskRepository.countByProjectIdAndStatus(5L, TaskStatus.TODO)).thenReturn(1L);
        when(taskRepository.countByProjectIdAndStatus(5L, TaskStatus.IN_PROGRESS)).thenReturn(1L);
        when(taskRepository.countByProjectIdAndStatus(5L, TaskStatus.COMPLETED)).thenReturn(2L);
        when(taskRepository.countByProjectIdAndStatus(5L, TaskStatus.CANCELLED)).thenReturn(0L);
        when(taskRepository.countOverdueTasksByProjectId(eq(5L), any(LocalDate.class))).thenReturn(0L);

        TaskAnalytics result = service.getTaskAnalytics(5L);

        assertThat(result.getTotalTasks()).isEqualTo(4L);
        assertThat(result.getCompletedTasks()).isEqualTo(2L);
        assertThat(result.getCompletionRatePercentage()).isEqualTo(50.0);
        assertThat(result.getOverdueTasks()).isEqualTo(0L);
    }

    @Test
    @DisplayName("getTaskAnalytics throws ResourceNotFoundException when projectId does not exist")
    void testTaskAnalyticsProjectNotFound() {
        when(projectRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.getTaskAnalytics(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Project not found with ID: 999");
    }

    @Test
    @DisplayName("getTaskAnalytics throws IllegalArgumentException when projectId is non-positive")
    void testTaskAnalyticsInvalidProjectId() {
        assertThatThrownBy(() -> service.getTaskAnalytics(0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Project ID must be positive");
    }

    @Test
    @DisplayName("getWorkloadAnalytics reuses Stage 9 capacity service and aggregates metrics")
    void testWorkloadAnalyticsUnfiltered() {
        EmployeeWorkloadCapacity w1 = new EmployeeWorkloadCapacity(1L, 1, 10.0, 40.0, 30.0, 25.0, 10.0, 25.0, CapacityStatus.AVAILABLE);
        EmployeeWorkloadCapacity w2 = new EmployeeWorkloadCapacity(2L, 2, 35.0, 40.0, 5.0, 87.5, 35.0, 87.5, CapacityStatus.NEAR_CAPACITY);
        when(workloadCapacityService.getAllEmployeeWorkloadCapacity()).thenReturn(List.of(w1, w2));

        WorkloadAnalytics result = service.getWorkloadAnalytics(null);

        assertThat(result.getTotalEmployeesEvaluated()).isEqualTo(2);
        assertThat(result.getAvailableCount()).isEqualTo(1);
        assertThat(result.getNearCapacityCount()).isEqualTo(1);
        assertThat(result.getAtCapacityCount()).isEqualTo(0);
        assertThat(result.getOverCapacityCount()).isEqualTo(0);
        assertThat(result.getTotalWorkloadHours()).isEqualTo(45.0);
        assertThat(result.getTotalCapacityHours()).isEqualTo(80.0);
        assertThat(result.getTotalAvailableCapacityHours()).isEqualTo(35.0);
        assertThat(result.getAverageUtilizationPercentage()).isEqualTo(56.3); // (25 + 87.5)/2 = 56.25 -> 56.3
        assertThat(result.getAverageAvailableCapacityHours()).isEqualTo(17.5); // (30 + 5)/2 = 17.5
        assertThat(result.getCountByCapacityStatus()).containsEntry("AVAILABLE", 1L)
                .containsEntry("NEAR_CAPACITY", 1L);
    }

    @Test
    @DisplayName("getWorkloadAnalytics scopes evaluation to project members when projectId is provided")
    void testWorkloadAnalyticsFilteredByProjectId() {
        when(projectRepository.existsById(5L)).thenReturn(true);

        Project project = new Project("Proj", "Desc", null);
        ReflectionTestUtils.setField(project, "id", 5L);

        User emp1 = new User("emp1@test.com", "pass", Role.EMPLOYEE);
        ReflectionTestUtils.setField(emp1, "id", 10L);
        User hr = new User("hr@test.com", "pass", Role.HR);
        ReflectionTestUtils.setField(hr, "id", 11L);

        ProjectMembership pm1 = new ProjectMembership(project, emp1, ProjectMembershipRole.MEMBER);
        ProjectMembership pm2 = new ProjectMembership(project, hr, ProjectMembershipRole.MEMBER);

        when(projectMembershipRepository.findByProjectIdWithEmployee(5L)).thenReturn(List.of(pm1, pm2));

        EmployeeWorkloadCapacity w1 = new EmployeeWorkloadCapacity(10L, 1, 0.0, 40.0, 40.0, 0.0, 0.0, 0.0, CapacityStatus.AVAILABLE);
        when(workloadCapacityService.getWorkloadCapacityForEmployees(Set.of(10L))).thenReturn(List.of(w1));

        WorkloadAnalytics result = service.getWorkloadAnalytics(5L);

        assertThat(result.getTotalEmployeesEvaluated()).isEqualTo(1);
        assertThat(result.getAvailableCount()).isEqualTo(1);
        assertThat(result.getAverageUtilizationPercentage()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("getWorkloadAnalytics handles empty employee workload safely")
    void testWorkloadAnalyticsEmpty() {
        when(workloadCapacityService.getAllEmployeeWorkloadCapacity()).thenReturn(Collections.emptyList());

        WorkloadAnalytics result = service.getWorkloadAnalytics(null);

        assertThat(result.getTotalEmployeesEvaluated()).isEqualTo(0);
        assertThat(result.getAverageUtilizationPercentage()).isEqualTo(0.0);
        assertThat(result.getCountByCapacityStatus()).containsEntry("AVAILABLE", 0L);
    }

    @Test
    @DisplayName("getOverviewAnalytics aggregates all 6 major operational domains")
    void testOverviewAnalytics() {
        when(userRepository.count()).thenReturn(5L);
        when(userRepository.countByRole(any(Role.class))).thenReturn(1L);

        when(jobRepository.count()).thenReturn(2L);
        when(jobRepository.countByStatus(any(JobStatus.class))).thenReturn(1L);

        when(jobApplicationRepository.count()).thenReturn(4L);
        when(jobApplicationRepository.countByStatus(any(ApplicationStatus.class))).thenReturn(1L);

        when(projectRepository.count()).thenReturn(1L);
        when(projectRepository.countByStatus(any(ProjectStatus.class))).thenReturn(0L);
        when(projectMembershipRepository.count()).thenReturn(3L);

        when(taskRepository.count()).thenReturn(5L);
        when(taskRepository.countByStatus(any(TaskStatus.class))).thenReturn(1L);
        when(taskRepository.countOverdueTasks(any(LocalDate.class))).thenReturn(0L);

        when(workloadCapacityService.getAllEmployeeWorkloadCapacity()).thenReturn(Collections.emptyList());

        AnalyticsOverviewResponse overview = service.getOverviewAnalytics();

        assertThat(overview.getWorkforce()).isNotNull();
        assertThat(overview.getJobs()).isNotNull();
        assertThat(overview.getApplications()).isNotNull();
        assertThat(overview.getProjects()).isNotNull();
        assertThat(overview.getTasks()).isNotNull();
        assertThat(overview.getWorkload()).isNotNull();
    }
}
