package com.taskmatch.auth;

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
import com.taskmatch.notification.Notification;
import com.taskmatch.notification.NotificationRepository;
import com.taskmatch.notification.NotificationType;
import com.taskmatch.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CrossDomainSecurityHardeningIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User candidateUser1;
    private User candidateUser2;
    private User employeeUser1;
    private User employeeUser2;
    private User hrUser;
    private User managerUser;
    private User adminUser;

    private String candidateToken1;
    private String candidateToken2;
    private String employeeToken1;
    private String hrToken;
    private String managerToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        jobRepository.deleteAll();
        userRepository.deleteAll();

        candidateUser1 = createUser("sec_cand1@taskmatch.com", Role.CANDIDATE);
        candidateUser2 = createUser("sec_cand2@taskmatch.com", Role.CANDIDATE);
        employeeUser1 = createUser("sec_emp1@taskmatch.com", Role.EMPLOYEE);
        employeeUser2 = createUser("sec_emp2@taskmatch.com", Role.EMPLOYEE);
        hrUser = createUser("sec_hr@taskmatch.com", Role.HR);
        managerUser = createUser("sec_mgr@taskmatch.com", Role.MANAGER);
        adminUser = createUser("sec_admin@taskmatch.com", Role.ADMIN);

        candidateToken1 = jwtService.generateToken(candidateUser1);
        candidateToken2 = jwtService.generateToken(candidateUser2);
        employeeToken1 = jwtService.generateToken(employeeUser1);
        hrToken = jwtService.generateToken(hrUser);
        managerToken = jwtService.generateToken(managerUser);
        adminToken = jwtService.generateToken(adminUser);
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("SecurePassword123!"), role);
        return userRepository.saveAndFlush(user);
    }

    @Nested
    @DisplayName("1. Unauthenticated Perimeter Protection (401 Unauthorized)")
    class UnauthenticatedBoundaryTests {

        @Test
        @DisplayName("Unauthenticated GET /api/auth/me returns 401")
        void unauthenticatedAuthMeReturns401() throws Exception {
            mockMvc.perform(get("/api/auth/me"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/jobs returns 401")
        void unauthenticatedJobsReturns401() throws Exception {
            mockMvc.perform(get("/api/jobs"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated POST /api/jobs returns 401")
        void unauthenticatedPostJobReturns401() throws Exception {
            mockMvc.perform(post("/api/jobs")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Engineer\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/applications/my returns 401")
        void unauthenticatedApplicationsMyReturns401() throws Exception {
            mockMvc.perform(get("/api/applications/my"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated POST /api/applications returns 401")
        void unauthenticatedPostApplicationReturns401() throws Exception {
            mockMvc.perform(post("/api/applications")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"jobId\":1}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/projects returns 401")
        void unauthenticatedProjectsReturns401() throws Exception {
            mockMvc.perform(get("/api/projects"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated POST /api/projects returns 401")
        void unauthenticatedPostProjectReturns401() throws Exception {
            mockMvc.perform(post("/api/projects")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"Project X\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/my returns 401")
        void unauthenticatedTasksMyReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/my"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/recommendations/history returns 401")
        void unauthenticatedRecommendationsHistoryReturns401() throws Exception {
            mockMvc.perform(get("/api/recommendations/history"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/workload/overview returns 401")
        void unauthenticatedWorkloadOverviewReturns401() throws Exception {
            mockMvc.perform(get("/api/workload/overview"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/analytics/overview returns 401")
        void unauthenticatedAnalyticsOverviewReturns401() throws Exception {
            mockMvc.perform(get("/api/analytics/overview"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/notifications returns 401")
        void unauthenticatedNotificationsReturns401() throws Exception {
            mockMvc.perform(get("/api/notifications"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("2. JWT Integrity & Malformed Token Protection (401 Unauthorized)")
    class JwtIntegrityTests {

        @Test
        @DisplayName("Malformed Bearer token returns 401")
        void malformedBearerTokenReturns401() throws Exception {
            mockMvc.perform(get("/api/auth/me")
                            .header("Authorization", "Bearer invalid.jwt.structure"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Invalid header format without Bearer prefix returns 401")
        void nonBearerHeaderReturns401() throws Exception {
            mockMvc.perform(get("/api/auth/me")
                            .header("Authorization", "Basic dXNlcjpwYXNz"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Empty Bearer token returns 401")
        void emptyBearerTokenReturns401() throws Exception {
            mockMvc.perform(get("/api/auth/me")
                            .header("Authorization", "Bearer "))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("3. Cross-Domain Role-Based Authorization Enforcement (403 Forbidden)")
    class RbacEnforcementTests {

        @Test
        @DisplayName("CANDIDATE cannot create jobs (403 Forbidden)")
        void candidateCannotCreateJobs() throws Exception {
            mockMvc.perform(post("/api/jobs")
                            .header("Authorization", "Bearer " + candidateToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Unauthorized Job\",\"description\":\"Desc\",\"location\":\"Remote\",\"employmentType\":\"FULL_TIME\",\"status\":\"OPEN\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE cannot access projects management list (403 Forbidden)")
        void candidateCannotAccessProjects() throws Exception {
            mockMvc.perform(get("/api/projects")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE cannot access tasks (403 Forbidden)")
        void candidateCannotAccessTasksMy() throws Exception {
            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE cannot access analytics overview (403 Forbidden)")
        void candidateCannotAccessAnalytics() throws Exception {
            mockMvc.perform(get("/api/analytics/overview")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE cannot access workload overview (403 Forbidden)")
        void candidateCannotAccessWorkload() throws Exception {
            mockMvc.perform(get("/api/workload/overview")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE cannot access recommendation history (403 Forbidden)")
        void candidateCannotAccessRecommendationsHistory() throws Exception {
            mockMvc.perform(get("/api/recommendations/history")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("EMPLOYEE cannot create jobs (403 Forbidden)")
        void employeeCannotCreateJobs() throws Exception {
            mockMvc.perform(post("/api/jobs")
                            .header("Authorization", "Bearer " + employeeToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Unauthorized Job\",\"description\":\"Desc\",\"location\":\"Remote\",\"employmentType\":\"FULL_TIME\",\"status\":\"OPEN\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("EMPLOYEE cannot submit candidate application (403 Forbidden)")
        void employeeCannotApplyForJob() throws Exception {
            mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + employeeToken1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"jobId\":1}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("EMPLOYEE cannot access candidate applications (403 Forbidden)")
        void employeeCannotAccessCandidateApplications() throws Exception {
            mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("EMPLOYEE cannot access analytics overview (403 Forbidden)")
        void employeeCannotAccessAnalytics() throws Exception {
            mockMvc.perform(get("/api/analytics/overview")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("EMPLOYEE cannot access workload overview (403 Forbidden)")
        void employeeCannotAccessWorkload() throws Exception {
            mockMvc.perform(get("/api/workload/overview")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR cannot access employee my-tasks (403 Forbidden)")
        void hrCannotAccessEmployeeTasksMy() throws Exception {
            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR cannot submit candidate applications (403 Forbidden)")
        void hrCannotSubmitCandidateApplication() throws Exception {
            mockMvc.perform(post("/api/applications")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"jobId\":1}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER cannot access candidate my-applications (403 Forbidden)")
        void managerCannotAccessCandidateApplicationsMy() throws Exception {
            mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER cannot access employee my-tasks (403 Forbidden)")
        void managerCannotAccessEmployeeTasksMy() throws Exception {
            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("4. Permitted Role Operations (200 OK)")
    class PermittedRoleTests {

        @Test
        @DisplayName("CANDIDATE can access own applications list (200 OK)")
        void candidateCanAccessApplicationsMy() throws Exception {
            mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("EMPLOYEE can access own tasks list (200 OK)")
        void employeeCanAccessTasksMy() throws Exception {
            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("HR, MANAGER, and ADMIN can access analytics overview (200 OK)")
        void managementCanAccessAnalytics() throws Exception {
            mockMvc.perform(get("/api/analytics/overview")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/analytics/overview")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/analytics/overview")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("All authenticated roles can access notifications (200 OK)")
        void allRolesCanAccessNotifications() throws Exception {
            mockMvc.perform(get("/api/notifications")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/notifications")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/notifications")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("All authenticated roles can access /api/auth/me (200 OK)")
        void allRolesCanAccessAuthMe() throws Exception {
            mockMvc.perform(get("/api/auth/me")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("sec_cand1@taskmatch.com"))
                    .andExpect(jsonPath("$.role").value("CANDIDATE"));

            mockMvc.perform(get("/api/auth/me")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("sec_emp1@taskmatch.com"))
                    .andExpect(jsonPath("$.role").value("EMPLOYEE"));
        }
    }

    @Nested
    @DisplayName("5. Cross-User Ownership Isolation & IDOR Protection")
    class OwnershipIsolationTests {

        @Test
        @DisplayName("Candidate cannot withdraw another candidate's application (403 Forbidden)")
        void candidateCannotWithdrawOtherCandidatesApplication() throws Exception {
            Job job = jobRepository.saveAndFlush(new Job("Frontend Engineer", "React dev", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN));
            JobApplication app = jobApplicationRepository.saveAndFlush(new JobApplication(candidateUser1, job, ApplicationStatus.APPLIED));

            // Candidate 2 attempts to withdraw Candidate 1's application
            mockMvc.perform(put("/api/applications/" + app.getId() + "/withdraw")
                            .header("Authorization", "Bearer " + candidateToken2))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("User cannot mark another user's notification as read (404 Not Found - IDOR protected)")
        void userCannotMarkAnotherUsersNotificationAsRead() throws Exception {
            Notification notification = notificationRepository.saveAndFlush(new Notification(
                    candidateUser1,
                    NotificationType.APPLICATION_STATUS_CHANGED,
                    "Application Received",
                    "Your application was received."
            ));

            // Candidate 2 attempts to mark Candidate 1's notification as read
            mockMvc.perform(patch("/api/notifications/" + notification.getId() + "/read")
                            .header("Authorization", "Bearer " + candidateToken2))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("6. Role Boundary Separation: HR vs MANAGER vs ADMIN")
    class RoleBoundarySeparationTests {

        @Test
        @DisplayName("HR cannot access projects list (403 Forbidden)")
        void hrCannotAccessProjectsList() throws Exception {
            mockMvc.perform(get("/api/projects")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR cannot create projects (403 Forbidden)")
        void hrCannotCreateProjects() throws Exception {
            mockMvc.perform(post("/api/projects")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"HR Project\",\"description\":\"Test\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR cannot access project overview (403 Forbidden)")
        void hrCannotAccessProjectOverview() throws Exception {
            mockMvc.perform(get("/api/projects/1/overview")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR cannot manage project members (403 Forbidden)")
        void hrCannotManageProjectMembers() throws Exception {
            mockMvc.perform(post("/api/projects/1/members")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"userId\":1,\"role\":\"DEVELOPER\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR cannot create tasks (403 Forbidden)")
        void hrCannotCreateTasks() throws Exception {
            mockMvc.perform(post("/api/tasks")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"HR Task\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR cannot assign tasks (403 Forbidden)")
        void hrCannotAssignTasks() throws Exception {
            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"taskId\":1,\"employeeId\":1}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR cannot access task workload overview (403 Forbidden)")
        void hrCannotAccessTaskWorkload() throws Exception {
            mockMvc.perform(get("/api/tasks/workload")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR cannot access project analytics (403 Forbidden)")
        void hrCannotAccessProjectAnalytics() throws Exception {
            mockMvc.perform(get("/api/analytics/projects")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR cannot access task recommendations (403 Forbidden)")
        void hrCannotAccessTaskRecommendations() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/1/recommendations")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER cannot create jobs (403 Forbidden)")
        void managerCannotCreateJobs() throws Exception {
            mockMvc.perform(post("/api/jobs")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Manager Job\",\"description\":\"Test\",\"location\":\"Remote\",\"employmentType\":\"FULL_TIME\",\"status\":\"OPEN\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER cannot update jobs (403 Forbidden)")
        void managerCannotUpdateJobs() throws Exception {
            mockMvc.perform(put("/api/jobs/1")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Manager Job Updated\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER cannot update candidate application status (403 Forbidden)")
        void managerCannotUpdateApplicationStatus() throws Exception {
            mockMvc.perform(put("/api/applications/1/status")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"REVIEWED\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER cannot access candidate recommendations for jobs (403 Forbidden)")
        void managerCannotAccessCandidateRecommendations() throws Exception {
            mockMvc.perform(get("/api/recommendations/jobs/1/candidates")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER cannot access workforce analytics (403 Forbidden)")
        void managerCannotAccessWorkforceAnalytics() throws Exception {
            mockMvc.perform(get("/api/analytics/workforce")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER cannot access jobs analytics (403 Forbidden)")
        void managerCannotAccessJobsAnalytics() throws Exception {
            mockMvc.perform(get("/api/analytics/jobs")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER cannot access application analytics (403 Forbidden)")
        void managerCannotAccessApplicationsAnalytics() throws Exception {
            mockMvc.perform(get("/api/analytics/applications")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("ADMIN can access both HR and Manager operational domains")
        void adminHasUnrestrictedAccess() throws Exception {
            mockMvc.perform(get("/api/analytics/workforce")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/analytics/projects")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/projects")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }
    }
}
