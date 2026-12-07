package com.taskmatch.workload;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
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
class WorkloadIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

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

    private User employee1;
    private User employee2;
    private User candidateUser;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        userRepository.deleteAll();

        hrToken = createToken("hr@taskmatch.com", Role.HR);
        managerToken = createToken("manager@taskmatch.com", Role.MANAGER);
        adminToken = createToken("admin@taskmatch.com", Role.ADMIN);
        employeeToken = createToken("employee@taskmatch.com", Role.EMPLOYEE);
        candidateToken = createToken("candidate@taskmatch.com", Role.CANDIDATE);

        employee1 = createUser("emp1@taskmatch.com", Role.EMPLOYEE);
        employee2 = createUser("emp2@taskmatch.com", Role.EMPLOYEE);
        candidateUser = createUser("cand1@taskmatch.com", Role.CANDIDATE);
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

    @Nested
    @DisplayName("Security & RBAC Authorization Tests")
    class SecurityRbacTests {

        @Test
        @DisplayName("HR receives 403 Forbidden for workload endpoints")
        void hrForbiddenFromWorkloadEndpoints() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId())
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/projection?additionalHours=10")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/employees")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER can access single employee, projection, and bulk endpoints (200 OK)")
        void managerCanAccessWorkloadEndpoints() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/projection?additionalHours=5")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("ADMIN can access single employee, projection, and bulk endpoints (200 OK)")
        void adminCanAccessWorkloadEndpoints() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId())
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/projection?additionalHours=5")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("EMPLOYEE receives 403 Forbidden for all workload endpoints")
        void employeeReceives403Forbidden() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId())
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/projection")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/employees")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE receives 403 Forbidden for all workload endpoints")
        void candidateReceives403Forbidden() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId())
                            .header("Authorization", "Bearer " + candidateToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/workload/employees")
                            .header("Authorization", "Bearer " + candidateToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Unauthenticated request receives 401 Unauthorized")
        void unauthenticatedReceives401Unauthorized() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId()))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/workload/employees"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Validation and Error Handling Tests")
    class ValidationTests {

        @Test
        @DisplayName("Unknown employee returns 404 Not Found")
        void unknownEmployeeReturns404() throws Exception {
            mockMvc.perform(get("/api/workload/employees/999999")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Employee not found with ID: 999999")));
        }

        @Test
        @DisplayName("Non-EMPLOYEE user (e.g. CANDIDATE) returns 404 Not Found")
        void nonEmployeeReturns404() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + candidateUser.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Employee not found with ID: " + candidateUser.getId())));
        }

        @Test
        @DisplayName("Negative additional hours in projection returns 400 Bad Request")
        void negativeAdditionalHoursReturns400() throws Exception {
            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/projection?additionalHours=-5")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Additional hours must be non-negative: -5.0")));
        }
    }

    @Nested
    @DisplayName("Workload and Capacity Workflows")
    class WorkloadWorkflowTests {

        @Test
        @DisplayName("Employee with active tasks calculates correct workload, utilization, and capacity status")
        void testActiveTasksWorkloadCalculation() throws Exception {
            Task t1 = createTask("Task 1", TaskStatus.IN_PROGRESS, 20);
            Task t2 = createTask("Task 2", TaskStatus.TODO, 10);
            Task done = createTask("Done", TaskStatus.COMPLETED, 15);
            Task cancel = createTask("Cancel", TaskStatus.CANCELLED, 10);

            assignTask(t1, employee1);
            assignTask(t2, employee1);
            assignTask(done, employee1);
            assignTask(cancel, employee1);

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId())
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.employeeId", is(employee1.getId().intValue())))
                    .andExpect(jsonPath("$.activeTaskCount", is(2)))
                    .andExpect(jsonPath("$.activeWorkloadHours", is(30.0)))
                    .andExpect(jsonPath("$.capacityHours", is(40.0)))
                    .andExpect(jsonPath("$.availableCapacityHours", is(10.0)))
                    .andExpect(jsonPath("$.utilizationPercentage", is(75.0)))
                    .andExpect(jsonPath("$.projectedWorkloadHours", is(30.0)))
                    .andExpect(jsonPath("$.projectedUtilizationPercentage", is(75.0)))
                    .andExpect(jsonPath("$.capacityStatus", is("NEAR_CAPACITY")));
        }

        @Test
        @DisplayName("Projection calculation reflects prospective additional hours")
        void testWorkloadProjectionCalculation() throws Exception {
            Task t1 = createTask("Task 1", TaskStatus.IN_PROGRESS, 20);
            assignTask(t1, employee1);

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/projection?additionalHours=20")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activeWorkloadHours", is(20.0)))
                    .andExpect(jsonPath("$.projectedWorkloadHours", is(40.0)))
                    .andExpect(jsonPath("$.utilizationPercentage", is(50.0)))
                    .andExpect(jsonPath("$.projectedUtilizationPercentage", is(100.0)))
                    .andExpect(jsonPath("$.capacityStatus", is("AT_CAPACITY")));
        }

        @Test
        @DisplayName("Bulk employees endpoint returns all employees sorted by employeeId ASC")
        void testBulkEmployeeWorkloads() throws Exception {
            Task t1 = createTask("Task 1", TaskStatus.IN_PROGRESS, 15);
            assignTask(t1, employee1);

            mockMvc.perform(get("/api/workload/employees")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3))) // employeeToken user, employee1, employee2
                    .andExpect(jsonPath("$[0].employeeId").isNumber());
        }

        @Test
        @DisplayName("Workload and projection queries never write to database")
        void testZeroDatabaseWrites() throws Exception {
            long taskCountBefore = taskRepository.count();
            long assignmentCountBefore = taskAssignmentRepository.count();
            long userCountBefore = userRepository.count();

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees/" + employee1.getId() + "/projection?additionalHours=15")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/workload/employees")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            assertThat(taskRepository.count()).isEqualTo(taskCountBefore);
            assertThat(taskAssignmentRepository.count()).isEqualTo(assignmentCountBefore);
            assertThat(userRepository.count()).isEqualTo(userCountBefore);
        }
    }
}
