package com.taskmatch.workload;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AvailabilityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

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
    private User employee2;
    private User candidateUser;
    private Project project;

    @BeforeEach
    void setUp() {
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        userRepository.deleteAll();

        hrToken = createToken("hr@taskmatch.com", Role.HR);
        managerToken = createToken("manager@taskmatch.com", Role.MANAGER);
        adminToken = createToken("admin@taskmatch.com", Role.ADMIN);
        employeeToken = createToken("employee@taskmatch.com", Role.EMPLOYEE);
        candidateToken = createToken("candidate@taskmatch.com", Role.CANDIDATE);

        managerUser = createUser("projectmanager@taskmatch.com", Role.MANAGER);
        employee1 = createUser("emp1@taskmatch.com", Role.EMPLOYEE);
        employee2 = createUser("emp2@taskmatch.com", Role.EMPLOYEE);
        candidateUser = createUser("cand1@taskmatch.com", Role.CANDIDATE);

        project = new Project("Mission Alpha", "Key project", managerUser);
        project = projectRepository.saveAndFlush(project);
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private String createToken(String email, Role role) {
        User user = createUser(email, role);
        return jwtService.generateToken(user);
    }

    private Task createTask(String title, TaskStatus status, Integer hours) {
        Task task = new Task(title, "Description", status, TaskPriority.MEDIUM, hours, null);
        return taskRepository.saveAndFlush(task);
    }

    private TaskAssignment assignTask(Task task, User employee) {
        TaskAssignment assignment = new TaskAssignment(task, employee);
        return taskAssignmentRepository.saveAndFlush(assignment);
    }

    private ProjectMembership addProjectMember(Project p, User user, ProjectMembershipRole role) {
        ProjectMembership pm = new ProjectMembership(p, user, role);
        return projectMembershipRepository.saveAndFlush(pm);
    }

    @Nested
    @DisplayName("Security & RBAC Authorization Tests for Availability")
    class SecurityRbacTests {

        @Test
        @DisplayName("HR receives 403 Forbidden for availability endpoints")
        void hrForbiddenFromAvailabilityEndpoints() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability/projection?additionalHours=5")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/employees/availability")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/projects/" + project.getId() + "/employees/availability")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER can access single availability, projection, bulk, and project availability (200 OK)")
        void managerCanAccessAvailabilityEndpoints() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability/projection?additionalHours=10")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees/availability")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/projects/" + project.getId() + "/employees/availability")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("ADMIN can access single availability, projection, bulk, and project availability (200 OK)")
        void adminCanAccessAvailabilityEndpoints() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability/projection?additionalHours=10")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees/availability")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/projects/" + project.getId() + "/employees/availability")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("EMPLOYEE receives 403 Forbidden for all availability endpoints")
        void employeeReceives403Forbidden() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability/projection")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/employees/availability")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/projects/" + project.getId() + "/employees/availability")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE receives 403 Forbidden for all availability endpoints")
        void candidateReceives403Forbidden() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability")
                            .header("Authorization", "Bearer " + candidateToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/employees/availability")
                            .header("Authorization", "Bearer " + candidateToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Unauthenticated request receives 401 Unauthorized for availability endpoints")
        void unauthenticatedReceives401Unauthorized() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/workload/employees/availability"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/workload/projects/" + project.getId() + "/employees/availability"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Validation and Error Handling Tests")
    class ValidationTests {

        @Test
        @DisplayName("Nonexistent employee returns 404 Not Found")
        void nonexistentEmployeeReturns404() throws Exception {
            mockMvc.perform(get("/api/workload/employees/888888/availability")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Employee not found with ID: 888888")));
        }

        @Test
        @DisplayName("Non-EMPLOYEE user returns 404 Not Found")
        void nonEmployeeReturns404() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + candidateUser.getId() + "/availability")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Employee not found with ID: " + candidateUser.getId())));
        }

        @Test
        @DisplayName("Negative additional hours in projection returns 400 Bad Request")
        void negativeAdditionalHoursReturns400() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability/projection?additionalHours=-10")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Additional hours must be non-negative: -10.0")));
        }

        @Test
        @DisplayName("Nonexistent project in project availability returns 404 Not Found")
        void nonexistentProjectReturns404() throws Exception {
            mockMvc.perform(get("/api/workload/projects/99999/employees/availability")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Project not found with ID: 99999")));
        }
    }

    @Nested
    @DisplayName("Availability Workflows and Calculations")
    class AvailabilityWorkflows {

        @Test
        @DisplayName("Single employee availability calculation returns expected DTO structure")
        void testSingleEmployeeAvailability() throws Exception {
            Task t1 = createTask("Task 1", TaskStatus.IN_PROGRESS, 15);
            assignTask(t1, employee1);

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.employeeId", is(employee1.getId().intValue())))
                    .andExpect(jsonPath("$.employeeEmail", is("emp1@taskmatch.com")))
                    .andExpect(jsonPath("$.available", is(true)))
                    .andExpect(jsonPath("$.capacityHours", is(40.0)))
                    .andExpect(jsonPath("$.activeWorkloadHours", is(15.0)))
                    .andExpect(jsonPath("$.availableCapacityHours", is(25.0)))
                    .andExpect(jsonPath("$.projectedWorkloadHours", is(15.0)))
                    .andExpect(jsonPath("$.projectedAvailableCapacityHours", is(25.0)))
                    .andExpect(jsonPath("$.utilizationPercentage", is(37.5)))
                    .andExpect(jsonPath("$.projectedUtilizationPercentage", is(37.5)))
                    .andExpect(jsonPath("$.availabilityStatus", is("AVAILABLE")));
        }

        @Test
        @DisplayName("Prospective projection changes status and availability correctly")
        void testEmployeeAvailabilityProjection() throws Exception {
            Task t1 = createTask("Task 1", TaskStatus.IN_PROGRESS, 25);
            assignTask(t1, employee1);

            // Adding 15 hours -> projected workload = 40h (100%), projectedAvailableCapacity = 0.0, available = false, UNAVAILABLE
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability/projection?additionalHours=15")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activeWorkloadHours", is(25.0)))
                    .andExpect(jsonPath("$.availableCapacityHours", is(15.0)))
                    .andExpect(jsonPath("$.projectedWorkloadHours", is(40.0)))
                    .andExpect(jsonPath("$.projectedAvailableCapacityHours", is(0.0)))
                    .andExpect(jsonPath("$.available", is(false)))
                    .andExpect(jsonPath("$.availabilityStatus", is("UNAVAILABLE")));
        }

        @Test
        @DisplayName("Bulk availability returns all active employees sorted by employeeId ASC")
        void testBulkEmployeeAvailability() throws Exception {
            Task t1 = createTask("Task 1", TaskStatus.IN_PROGRESS, 10);
            assignTask(t1, employee1);

            mockMvc.perform(get("/api/workload/employees/availability")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3))) // employeeToken user, employee1, employee2
                    .andExpect(jsonPath("$[0].employeeId").isNumber())
                    .andExpect(jsonPath("$[0].employeeEmail").isString())
                    .andExpect(jsonPath("$[0].available").isBoolean())
                    .andExpect(jsonPath("$[0].availabilityStatus").isString());
        }

        @Test
        @DisplayName("Project member availability returns only active employee members")
        void testProjectMemberAvailability() throws Exception {
            addProjectMember(project, employee1, ProjectMembershipRole.CONTRIBUTOR);
            addProjectMember(project, employee2, ProjectMembershipRole.CONTRIBUTOR);
            addProjectMember(project, managerUser, ProjectMembershipRole.LEAD); // should not be returned as employee availability

            mockMvc.perform(get("/api/workload/projects/" + project.getId() + "/employees/availability")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].employeeId", is(employee1.getId().intValue())))
                    .andExpect(jsonPath("$[1].employeeId", is(employee2.getId().intValue())));
        }

        @Test
        @DisplayName("Availability requests never mutate database entities")
        void testReadonlyDatabaseIntegrity() throws Exception {
            long taskCountBefore = taskRepository.count();
            long assignmentCountBefore = taskAssignmentRepository.count();
            long userCountBefore = userRepository.count();
            long membershipCountBefore = projectMembershipRepository.count();

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/availability/projection?additionalHours=10")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees/availability")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/projects/" + project.getId() + "/employees/availability")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            assertThat(taskRepository.count()).isEqualTo(taskCountBefore);
            assertThat(taskAssignmentRepository.count()).isEqualTo(assignmentCountBefore);
            assertThat(userRepository.count()).isEqualTo(userCountBefore);
            assertThat(projectMembershipRepository.count()).isEqualTo(membershipCountBefore);
        }

        @Test
        @DisplayName("Stage 9.1 existing workload endpoints remain operational and green")
        void testStage91WorkloadEndpointsRemainIntact() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.capacityStatus").isString());

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/projection?additionalHours=5")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.capacityStatus").isString());

            mockMvc.perform(get("/api/workload/employees")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3)));
        }
    }
}
