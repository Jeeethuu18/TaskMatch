package com.taskmatch.analytics;

import com.taskmatch.application.ApplicationStatus;
import com.taskmatch.application.JobApplication;
import com.taskmatch.application.JobApplicationRepository;
import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.project.ProjectStatus;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AnalyticsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private String hrToken;
    private String managerToken;
    private String adminToken;
    private String employeeToken;
    private String candidateToken;

    private User managerUser;
    private User employee1;
    private User candidateUser;
    private Job openJob;
    private Project activeProject;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        jobRepository.deleteAll();
        userRepository.deleteAll();

        hrToken = createToken("hr@analytics.com", Role.HR);
        managerToken = createToken("manager@analytics.com", Role.MANAGER);
        adminToken = createToken("admin@analytics.com", Role.ADMIN);
        employeeToken = createToken("employee@analytics.com", Role.EMPLOYEE);
        candidateToken = createToken("candidate@analytics.com", Role.CANDIDATE);

        managerUser = createUser("mgr_lead@analytics.com", Role.MANAGER);
        employee1 = createUser("emp1@analytics.com", Role.EMPLOYEE);
        candidateUser = createUser("cand1@analytics.com", Role.CANDIDATE);

        openJob = jobRepository.saveAndFlush(new Job("Backend Dev", "Spring expert", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN));

        activeProject = new Project("Analytics Platform", "Core metrics", managerUser);
        activeProject.setStatus(ProjectStatus.ACTIVE);
        activeProject = projectRepository.saveAndFlush(activeProject);

        ProjectMembership membership = new ProjectMembership(activeProject, employee1, ProjectMembershipRole.MEMBER);
        projectMembershipRepository.saveAndFlush(membership);
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private String createToken(String email, Role role) {
        User user = createUser(email, role);
        return jwtService.generateToken(user);
    }

    // --- Security & RBAC Tests ---

    @Test
    @DisplayName("HR, MANAGER, ADMIN can access analytics overview (200 OK)")
    void authorizedRolesCanAccessOverview() throws Exception {
        mockMvc.perform(get("/api/analytics/overview")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/analytics/overview")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/analytics/overview")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("EMPLOYEE receives 403 Forbidden")
    void employeeReceives403Forbidden() throws Exception {
        mockMvc.perform(get("/api/analytics/overview")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CANDIDATE receives 403 Forbidden")
    void candidateReceives403Forbidden() throws Exception {
        mockMvc.perform(get("/api/analytics/overview")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Unauthenticated request receives 401 Unauthorized")
    void unauthenticatedReceives401Unauthorized() throws Exception {
        mockMvc.perform(get("/api/analytics/overview")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("HR cannot access projects, tasks, or workload analytics (403 Forbidden)")
    void hrCannotAccessProjectsTasksWorkloadAnalytics() throws Exception {
        mockMvc.perform(get("/api/analytics/projects")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/analytics/tasks")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/analytics/workload")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("MANAGER cannot access workforce, jobs, or applications analytics (403 Forbidden)")
    void managerCannotAccessWorkforceJobsApplicationsAnalytics() throws Exception {
        mockMvc.perform(get("/api/analytics/workforce")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/analytics/jobs")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/analytics/applications")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADMIN can access all analytics endpoints (200 OK)")
    void adminCanAccessAllAnalyticsEndpoints() throws Exception {
        mockMvc.perform(get("/api/analytics/workforce")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/analytics/jobs")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/analytics/applications")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/analytics/projects")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/analytics/tasks")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/analytics/workload")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    // --- End-to-End Analytics Endpoints ---

    @Test
    @DisplayName("GET /api/analytics/overview returns aggregate data across all categories")
    void testGetOverviewAnalytics() throws Exception {
        mockMvc.perform(get("/api/analytics/overview")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workforce.totalUsers").isNumber())
                .andExpect(jsonPath("$.jobs.totalJobs").isNumber())
                .andExpect(jsonPath("$.applications.totalApplications").isNumber())
                .andExpect(jsonPath("$.projects.totalProjects").isNumber())
                .andExpect(jsonPath("$.tasks.totalTasks").isNumber())
                .andExpect(jsonPath("$.workload.totalEmployeesEvaluated").isNumber());
    }

    @Test
    @DisplayName("GET /api/analytics/workforce returns accurate headcount breakdown")
    void testGetWorkforceAnalytics() throws Exception {
        mockMvc.perform(get("/api/analytics/workforce")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEmployees").value(2)) // employeeToken user + employee1
                .andExpect(jsonPath("$.totalCandidates").value(2)); // candidateToken user + candidateUser
    }

    @Test
    @DisplayName("GET /api/analytics/jobs returns accurate job status counts")
    void testGetJobAnalytics() throws Exception {
        jobRepository.saveAndFlush(new Job("Closed Job", "Desc", "NY", EmploymentType.CONTRACT, JobStatus.CLOSED));

        mockMvc.perform(get("/api/analytics/jobs")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs").value(2))
                .andExpect(jsonPath("$.openJobs").value(1))
                .andExpect(jsonPath("$.closedJobs").value(1));
    }

    @Test
    @DisplayName("GET /api/analytics/applications returns pipeline metrics and supports jobId filter")
    void testGetApplicationAnalytics() throws Exception {
        JobApplication app = new JobApplication(candidateUser, openJob, ApplicationStatus.APPLIED);
        jobApplicationRepository.saveAndFlush(app);

        // Unfiltered
        mockMvc.perform(get("/api/analytics/applications")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApplications").value(1))
                .andExpect(jsonPath("$.appliedCount").value(1));

        // Filtered by jobId
        mockMvc.perform(get("/api/analytics/applications")
                        .param("jobId", openJob.getId().toString())
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApplications").value(1))
                .andExpect(jsonPath("$.appliedCount").value(1));

        // Filtered with non-existent jobId -> 404
        mockMvc.perform(get("/api/analytics/applications")
                        .param("jobId", "999999")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/analytics/projects returns project portfolio breakdown")
    void testGetProjectAnalytics() throws Exception {
        mockMvc.perform(get("/api/analytics/projects")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProjects").value(1))
                .andExpect(jsonPath("$.activeProjects").value(1))
                .andExpect(jsonPath("$.totalProjectMemberships").value(1))
                .andExpect(jsonPath("$.averageMembersPerProject").value(1.0));
    }

    @Test
    @DisplayName("GET /api/analytics/tasks returns task metrics and supports projectId filter")
    void testGetTaskAnalytics() throws Exception {
        Task task1 = new Task("Task 1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, null, activeProject);
        Task task2 = new Task("Task 2", "Desc", TaskStatus.COMPLETED, TaskPriority.MEDIUM, 5, null, activeProject);
        // Overdue task (yesterday dueDate)
        Task task3 = new Task("Overdue Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.CRITICAL, 8, LocalDate.now().minusDays(1), activeProject);
        taskRepository.saveAndFlush(task1);
        taskRepository.saveAndFlush(task2);
        taskRepository.saveAndFlush(task3);

        // Unfiltered
        mockMvc.perform(get("/api/analytics/tasks")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(3))
                .andExpect(jsonPath("$.completedTasks").value(1))
                .andExpect(jsonPath("$.overdueTasks").value(1));

        // Filtered by projectId
        mockMvc.perform(get("/api/analytics/tasks")
                        .param("projectId", activeProject.getId().toString())
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(3))
                .andExpect(jsonPath("$.overdueTasks").value(1));

        // Filtered with non-existent projectId -> 404
        mockMvc.perform(get("/api/analytics/tasks")
                        .param("projectId", "999999")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/analytics/workload aggregates capacity utilization and supports projectId filter")
    void testGetWorkloadAnalytics() throws Exception {
        Task task = new Task("Assignment Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 20, null, activeProject);
        task = taskRepository.saveAndFlush(task);
        TaskAssignment assignment = new TaskAssignment(task, employee1);
        taskAssignmentRepository.saveAndFlush(assignment);

        // Filtered by projectId
        mockMvc.perform(get("/api/analytics/workload")
                        .param("projectId", activeProject.getId().toString())
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEmployeesEvaluated").value(1))
                .andExpect(jsonPath("$.totalWorkloadHours").value(20.0))
                .andExpect(jsonPath("$.averageUtilizationPercentage").value(50.0))
                .andExpect(jsonPath("$.availableCount").value(1));

        // Filtered with non-existent projectId -> 404
        mockMvc.perform(get("/api/analytics/workload")
                        .param("projectId", "999999")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Read-only verification: analytics queries perform zero database writes")
    void testReadOnlyVerification() throws Exception {
        long userCount = userRepository.count();
        long jobCount = jobRepository.count();
        long appCount = jobApplicationRepository.count();
        long projectCount = projectRepository.count();
        long memberCount = projectMembershipRepository.count();
        long taskCount = taskRepository.count();
        long assignmentCount = taskAssignmentRepository.count();

        mockMvc.perform(get("/api/analytics/overview")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        assertThat(userRepository.count()).isEqualTo(userCount);
        assertThat(jobRepository.count()).isEqualTo(jobCount);
        assertThat(jobApplicationRepository.count()).isEqualTo(appCount);
        assertThat(projectRepository.count()).isEqualTo(projectCount);
        assertThat(projectMembershipRepository.count()).isEqualTo(memberCount);
        assertThat(taskRepository.count()).isEqualTo(taskCount);
        assertThat(taskAssignmentRepository.count()).isEqualTo(assignmentCount);
    }
}
