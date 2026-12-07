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
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.project.ProjectStatus;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class DashboardRoleVerificationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User candidateUser1;
    private User candidateUser2;
    private User employeeUser1;
    private User employeeUser2;
    private User hrUser;
    private User managerUser1;
    private User managerUser2;
    private User adminUser;

    private String candidateToken1;
    private String candidateToken2;
    private String employeeToken1;
    private String employeeToken2;
    private String hrToken;
    private String managerToken1;
    private String managerToken2;
    private String adminToken;

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("TestSecret123!"), role);
        return userRepository.save(user);
    }

    private String generateToken(User user) {
        return jwtService.generateToken(user);
    }

    @BeforeEach
    void setUp() {
        candidateUser1 = createUser("cand1@test.com", Role.CANDIDATE);
        candidateUser2 = createUser("cand2@test.com", Role.CANDIDATE);
        employeeUser1 = createUser("emp1@test.com", Role.EMPLOYEE);
        employeeUser2 = createUser("emp2@test.com", Role.EMPLOYEE);
        hrUser = createUser("hr@test.com", Role.HR);
        managerUser1 = createUser("mgr1@test.com", Role.MANAGER);
        managerUser2 = createUser("mgr2@test.com", Role.MANAGER);
        adminUser = createUser("admin@test.com", Role.ADMIN);

        candidateToken1 = generateToken(candidateUser1);
        candidateToken2 = generateToken(candidateUser2);
        employeeToken1 = generateToken(employeeUser1);
        employeeToken2 = generateToken(employeeUser2);
        hrToken = generateToken(hrUser);
        managerToken1 = generateToken(managerUser1);
        managerToken2 = generateToken(managerUser2);
        adminToken = generateToken(adminUser);
    }

    @Nested
    @DisplayName("Candidate Dashboard & Data Isolation Tests")
    class CandidateTests {

        @Test
        @DisplayName("Candidate retrieves own applications and does not see another candidate's applications")
        void candidateApplicationsIsolation() throws Exception {
            Job jobA = new Job("Backend Dev", "Spring Boot", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);
            Job savedJobA = jobRepository.save(jobA);

            Job jobB = new Job("Frontend Dev", "React", "Remote", EmploymentType.FULL_TIME, JobStatus.OPEN);
            Job savedJobB = jobRepository.save(jobB);

            JobApplication app1 = new JobApplication(candidateUser1, savedJobA, ApplicationStatus.APPLIED);
            jobApplicationRepository.save(app1);

            JobApplication app2 = new JobApplication(candidateUser2, savedJobB, ApplicationStatus.APPLIED);
            jobApplicationRepository.save(app2);

            // Candidate 1 GET /api/applications/my -> only app1
            MvcResult res1 = mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].jobId", is(savedJobA.getId().intValue())))
                    .andReturn();
            assertThat(res1.getResponse().getContentAsString()).contains("Backend Dev");
            assertThat(res1.getResponse().getContentAsString()).doesNotContain("Frontend Dev");

            // Candidate 2 GET /api/applications/my -> only app2
            MvcResult res2 = mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + candidateToken2))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].jobId", is(savedJobB.getId().intValue())))
                    .andReturn();
            assertThat(res2.getResponse().getContentAsString()).contains("Frontend Dev");
            assertThat(res2.getResponse().getContentAsString()).doesNotContain("Backend Dev");

            // Candidate 1 trying to access Candidate 2's application directly -> 403 Forbidden
            mockMvc.perform(get("/api/applications/" + app2.getId())
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Candidate profile and skills retrieval")
        void candidateProfileAndSkills() throws Exception {
            UserProfile profile = new UserProfile(candidateUser1);
            profile.updateBasicInfo("Alice", "Candidate", "9876543210", "Bengaluru", "Passionate developer");
            profile.updateProfessionalInfo(5, "Software Engineer", "B.Tech in CS");
            userProfileRepository.save(profile);

            Skill skill = skillRepository.findByNameIgnoreCase("Java")
                    .orElseGet(() -> skillRepository.save(new Skill("Java")));
            UserSkill userSkill = new UserSkill(candidateUser1, skill, 4);
            userSkillRepository.save(userSkill);

            // GET /api/profile
            mockMvc.perform(get("/api/profile")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.firstName", is("Alice")))
                    .andExpect(jsonPath("$.phone", is("9876543210")))
                    .andExpect(jsonPath("$.location", is("Bengaluru")));

            // GET /api/profile/skills
            mockMvc.perform(get("/api/profile/skills")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].skillName", is("Java")))
                    .andExpect(jsonPath("$[0].proficiency", is(4)));

            // Candidate accessing manager/employee/admin endpoints -> 403
            mockMvc.perform(get("/api/projects/managed/summary")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/tasks/my/workload")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/analytics/overview")
                            .header("Authorization", "Bearer " + candidateToken1))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Employee Dashboard & Workload Isolation Tests")
    class EmployeeTests {

        @Test
        @DisplayName("Employee retrieves own workload and project memberships with strict isolation")
        void employeeWorkloadIsolation() throws Exception {
            Project project = new Project("Core Infra", "Infrastructure project", managerUser1);
            project.setStatus(ProjectStatus.ACTIVE);
            Project savedProject = projectRepository.save(project);

            // Enroll employee1
            ProjectMembership pm1 = new ProjectMembership(savedProject, employeeUser1, ProjectMembershipRole.CONTRIBUTOR);
            projectMembershipRepository.save(pm1);

            // Create Task1 (25 hours) for employee1
            Task task1 = new Task("Task 1", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 25, LocalDate.now().plusDays(5), savedProject);
            Task savedTask1 = taskRepository.save(task1);
            taskAssignmentRepository.save(new TaskAssignment(savedTask1, employeeUser1));

            // Create Task2 (15 hours) for employee2
            Task task2 = new Task("Task 2", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 15, LocalDate.now().plusDays(3), savedProject);
            Task savedTask2 = taskRepository.save(task2);
            taskAssignmentRepository.save(new TaskAssignment(savedTask2, employeeUser2));

            // Employee 1 workload
            mockMvc.perform(get("/api/tasks/my/workload?capacityThreshold=40")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.employeeId", is(employeeUser1.getId().intValue())))
                    .andExpect(jsonPath("$.activeTasksCount", is(1)))
                    .andExpect(jsonPath("$.activeEstimatedHours", is(25)))
                    .andExpect(jsonPath("$.overloaded", is(false)));

            // Employee 2 workload
            mockMvc.perform(get("/api/tasks/my/workload?capacityThreshold=40")
                            .header("Authorization", "Bearer " + employeeToken2))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.employeeId", is(employeeUser2.getId().intValue())))
                    .andExpect(jsonPath("$.activeTasksCount", is(1)))
                    .andExpect(jsonPath("$.activeEstimatedHours", is(15)))
                    .andExpect(jsonPath("$.overloaded", is(false)));

            // Employee 1 projects
            mockMvc.perform(get("/api/projects/my")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].projectId", is(savedProject.getId().intValue())));

            // Employee 2 projects (not enrolled)
            mockMvc.perform(get("/api/projects/my")
                            .header("Authorization", "Bearer " + employeeToken2))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));

            // Employee forbidden boundaries
            mockMvc.perform(get("/api/projects/managed/summary")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("HR Dashboard & Recruitment Analytics Tests")
    class HrTests {

        @Test
        @DisplayName("HR retrieves recruitment analytics and cannot access employee/candidate private endpoints")
        void hrAnalyticsAndBoundaries() throws Exception {
            mockMvc.perform(get("/api/analytics/jobs")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalJobs").isNumber());

            mockMvc.perform(get("/api/analytics/applications")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalApplications").isNumber());

            mockMvc.perform(get("/api/analytics/workforce")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalUsers").isNumber());

            // HR forbidden boundaries
            mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/tasks/my/workload")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/projects/managed/summary")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Manager Dashboard & Project Scope Isolation Tests")
    class ManagerTests {

        @Test
        @DisplayName("Manager summary strictly aggregates only projects managed by authenticated manager")
        void managerSummaryScopeIsolation() throws Exception {
            // Manager 1 project: 1 active, 2 tasks (1 open, 1 completed), 1 member
            Project p1 = new Project("Project Alpha", "Mgr1 Project", managerUser1);
            p1.setStatus(ProjectStatus.ACTIVE);
            Project savedP1 = projectRepository.save(p1);

            Task t1 = new Task("Task 1", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 10, LocalDate.now().plusDays(2), savedP1);
            taskRepository.save(t1);
            Task t2 = new Task("Task 2", "Desc", TaskStatus.COMPLETED, TaskPriority.LOW, 5, LocalDate.now().plusDays(1), savedP1);
            taskRepository.save(t2);

            ProjectMembership pm1 = new ProjectMembership(savedP1, employeeUser1, ProjectMembershipRole.CONTRIBUTOR);
            projectMembershipRepository.save(pm1);

            // Manager 2 project: 1 planning, 1 task (open), 1 member
            Project p2 = new Project("Project Beta", "Mgr2 Project", managerUser2);
            p2.setStatus(ProjectStatus.PLANNING);
            Project savedP2 = projectRepository.save(p2);

            Task t3 = new Task("Task 3", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 8, LocalDate.now().plusDays(3), savedP2);
            taskRepository.save(t3);

            ProjectMembership pm2 = new ProjectMembership(savedP2, employeeUser2, ProjectMembershipRole.CONTRIBUTOR);
            projectMembershipRepository.save(pm2);

            // Manager 1 summary
            mockMvc.perform(get("/api/projects/managed/summary")
                            .header("Authorization", "Bearer " + managerToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalProjects", is(1)))
                    .andExpect(jsonPath("$.activeProjects", is(1)))
                    .andExpect(jsonPath("$.totalTasks", is(2)))
                    .andExpect(jsonPath("$.openTasks", is(1)))
                    .andExpect(jsonPath("$.completedTasks", is(1)))
                    .andExpect(jsonPath("$.totalMembers", is(1)));

            // Manager 2 summary
            mockMvc.perform(get("/api/projects/managed/summary")
                            .header("Authorization", "Bearer " + managerToken2))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalProjects", is(1)))
                    .andExpect(jsonPath("$.activeProjects", is(0)))
                    .andExpect(jsonPath("$.totalTasks", is(1)))
                    .andExpect(jsonPath("$.openTasks", is(1)))
                    .andExpect(jsonPath("$.completedTasks", is(0)))
                    .andExpect(jsonPath("$.totalMembers", is(1)));

            // Manager 1 Delivery-Risk Summary (scoped strictly to Manager 1's projects)
            mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                            .header("Authorization", "Bearer " + managerToken1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalActiveTasks", is(1)));

            // Manager 2 Delivery-Risk Summary (scoped strictly to Manager 2's projects)
            mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                            .header("Authorization", "Bearer " + managerToken2))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalActiveTasks", is(1)));

            // Cross-Manager Task Delivery Risk Inspection: Manager 1 forbidden from Manager 2's task
            mockMvc.perform(get("/api/tasks/" + t3.getId() + "/delivery-risk")
                            .header("Authorization", "Bearer " + managerToken1))
                    .andExpect(status().isForbidden());

            // Manager 1 can access own task delivery risk
            mockMvc.perform(get("/api/tasks/" + t1.getId() + "/delivery-risk")
                            .header("Authorization", "Bearer " + managerToken1))
                    .andExpect(status().isOk());

            // Manager forbidden boundaries
            mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + managerToken1))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/tasks/my/workload")
                            .header("Authorization", "Bearer " + managerToken1))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Admin Dashboard & Scope Review Tests")
    class AdminTests {

        @Test
        @DisplayName("Admin accesses system-wide overview analytics and manager endpoint remains user-scoped")
        void adminOverviewAndManagedSummaryScope() throws Exception {
            // Admin system overview
            mockMvc.perform(get("/api/analytics/overview")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.workforce.totalUsers").isNumber())
                    .andExpect(jsonPath("$.jobs.totalJobs").isNumber())
                    .andExpect(jsonPath("$.projects.totalProjects").isNumber())
                    .andExpect(jsonPath("$.tasks.totalTasks").isNumber());

            // Admin accesses system-wide delivery risk summary
            mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalActiveTasks").isNumber());

            // Public readiness probe accessed by Admin
            mockMvc.perform(get("/api/health/ready"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("UP")))
                    .andExpect(jsonPath("$.components.database", is("UP")));

            // When ADMIN calls GET /api/projects/managed/summary, it is strictly scoped to admin's own ID
            // Since admin has not created any managed projects, all counts are 0, proving no data leakage
            mockMvc.perform(get("/api/projects/managed/summary")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalProjects", is(0)))
                    .andExpect(jsonPath("$.activeProjects", is(0)))
                    .andExpect(jsonPath("$.totalTasks", is(0)))
                    .andExpect(jsonPath("$.openTasks", is(0)))
                    .andExpect(jsonPath("$.completedTasks", is(0)))
                    .andExpect(jsonPath("$.totalMembers", is(0)));

            // Admin forbidden from candidate and employee personal endpoints
            mockMvc.perform(get("/api/applications/my")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/tasks/my/workload")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Unauthenticated Boundary Tests")
    class UnauthenticatedTests {

        @Test
        @DisplayName("Unauthenticated requests return HTTP 401 across all dashboard endpoints")
        void unauthenticatedReturns401() throws Exception {
            mockMvc.perform(get("/api/applications/my"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/profile"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/profile/skills"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/tasks/my/workload"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/projects/my"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/analytics/jobs"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/analytics/applications"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/analytics/workforce"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/projects/managed/summary"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/tasks/delivery-risk/summary"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/analytics/overview"))
                    .andExpect(status().isUnauthorized());
        }
    }
}
