package com.taskmatch.task;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TaskControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        userRepository.deleteAll();
    }

    private String createToken(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        User saved = userRepository.saveAndFlush(user);
        return jwtService.generateToken(saved);
    }

    private Task createTaskEntity(String title, TaskStatus status, TaskPriority priority, Integer hours, LocalDate dueDate) {
        Task task = new Task(title, "Description for " + title, status, priority, hours, dueDate);
        return taskRepository.saveAndFlush(task);
    }

    private User createUserEntity(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private TaskAssignment createAssignment(Task task, User employee) {
        TaskAssignment assignment = new TaskAssignment(task, employee);
        return taskAssignmentRepository.saveAndFlush(assignment);
    }

    @Nested
    @DisplayName("Authentication Tests")
    class AuthenticationTests {

        @Test
        @DisplayName("Unauthenticated GET /api/tasks returns 401")
        void unauthenticatedGetAllReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/{id} returns 401")
        void unauthenticatedGetByIdReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/1"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/status/{status} returns 401")
        void unauthenticatedGetByStatusReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/status/TODO"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/priority/{priority} returns 401")
        void unauthenticatedGetByPriorityReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/priority/HIGH"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated POST /api/tasks returns 401")
        void unauthenticatedPostReturns401() throws Exception {
            String body = """
                    {
                        "title": "Test Task",
                        "status": "TODO",
                        "priority": "HIGH"
                    }
                    """;
            mockMvc.perform(post("/api/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated PUT /api/tasks/{id} returns 401")
        void unauthenticatedPutReturns401() throws Exception {
            String body = """
                    {
                        "title": "Updated Task",
                        "status": "IN_PROGRESS",
                        "priority": "LOW"
                    }
                    """;
            mockMvc.perform(put("/api/tasks/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated PUT /api/tasks/{id}/status returns 401")
        void unauthenticatedPutStatusReturns401() throws Exception {
            String body = """
                    {
                        "status": "COMPLETED"
                    }
                    """;
            mockMvc.perform(put("/api/tasks/1/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated DELETE /api/tasks/{id} returns 401")
        void unauthenticatedDeleteReturns401() throws Exception {
            mockMvc.perform(delete("/api/tasks/1"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Read Access Tests")
    class ReadAccessTests {

        @Test
        @DisplayName("MANAGER and ADMIN can GET /api/tasks; CANDIDATE, EMPLOYEE, HR get 403")
        void managerAndAdminCanGetAllTasksAndOthersRejected() throws Exception {
            createTaskEntity("Task 1", TaskStatus.TODO, TaskPriority.LOW, 5, null);

            for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
                String token = createToken("user." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$", hasSize(1)));
            }
            for (Role unauthorized : List.of(Role.CANDIDATE, Role.EMPLOYEE, Role.HR)) {
                String token = createToken("forbid." + unauthorized.name().toLowerCase() + "@example.com", unauthorized);
                mockMvc.perform(get("/api/tasks")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("Assigned Employee can GET /api/tasks/{id}; Candidate and unassigned Employee get 403")
        void assignedEmployeeCanGetTaskByIdAndUnauthorizedRejected() throws Exception {
            Task task = createTaskEntity("Task Single", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.of(2026, 12, 1));

            String candToken = createToken("cand.read@example.com", Role.CANDIDATE);
            mockMvc.perform(get("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            User emp = createUserEntity("emp.read@example.com", Role.EMPLOYEE);
            String empToken = jwtService.generateToken(emp);
            mockMvc.perform(get("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + empToken))
                    .andExpect(status().isForbidden());

            createAssignment(task, emp);
            mockMvc.perform(get("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + empToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(task.getId().intValue())))
                    .andExpect(jsonPath("$.title", is("Task Single")));
        }

        @Test
        @DisplayName("Management roles can filter tasks by status and priority; Candidate/Employee/HR get 403")
        void filteringByStatusAndPriority() throws Exception {
            createTaskEntity("Task Todo High", TaskStatus.TODO, TaskPriority.HIGH, 4, null);
            createTaskEntity("Task Done Low", TaskStatus.COMPLETED, TaskPriority.LOW, 2, null);

            String candToken = createToken("cand.filter@example.com", Role.CANDIDATE);
            mockMvc.perform(get("/api/tasks/status/TODO")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            String token = createToken("mgr.filter@example.com", Role.MANAGER);

            // Filter by status TODO
            mockMvc.perform(get("/api/tasks/status/TODO")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].status", is("TODO")));

            // Filter by status CANCELLED (empty results)
            mockMvc.perform(get("/api/tasks/status/CANCELLED")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));

            // Filter by priority HIGH
            mockMvc.perform(get("/api/tasks/priority/HIGH")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].priority", is("HIGH")));

            // Filter by priority CRITICAL (empty results)
            mockMvc.perform(get("/api/tasks/priority/CRITICAL")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }
    }

    @Nested
    @DisplayName("Create Authorization Tests")
    class CreateAuthorizationTests {

        private final String validCreateBody = """
                {
                    "title": "New Workforce Task",
                    "description": "Task description content",
                    "status": "TODO",
                    "priority": "HIGH",
                    "estimatedHours": 16,
                    "dueDate": "2026-11-20"
                }
                """;

        @Test
        @DisplayName("Manager can create a task (201 Created)")
        void managerCanCreateTask() throws Exception {
            String mgrToken = createToken("mgr.create@example.com", Role.MANAGER);

            mockMvc.perform(post("/api/tasks")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validCreateBody))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id", notNullValue()))
                    .andExpect(jsonPath("$.title", is("New Workforce Task")))
                    .andExpect(jsonPath("$.status", is("TODO")))
                    .andExpect(jsonPath("$.priority", is("HIGH")))
                    .andExpect(jsonPath("$.estimatedHours", is(16)))
                    .andExpect(jsonPath("$.dueDate", is("2026-11-20")));
        }

        @Test
        @DisplayName("Admin can create a task (201 Created)")
        void adminCanCreateTask() throws Exception {
            String adminToken = createToken("admin.create@example.com", Role.ADMIN);

            mockMvc.perform(post("/api/tasks")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validCreateBody))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id", notNullValue()))
                    .andExpect(jsonPath("$.title", is("New Workforce Task")));
        }

        @Test
        @DisplayName("Candidate, Employee, and HR cannot create a task (403 Forbidden)")
        void candidateEmployeeHrCannotCreateTask() throws Exception {
            String candToken = createToken("cand.create.forbid@example.com", Role.CANDIDATE);
            String empToken = createToken("emp.create.forbid@example.com", Role.EMPLOYEE);
            String hrToken = createToken("hr.create.forbid@example.com", Role.HR);

            mockMvc.perform(post("/api/tasks")
                            .header("Authorization", "Bearer " + candToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validCreateBody))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/tasks")
                            .header("Authorization", "Bearer " + empToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validCreateBody))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/tasks")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validCreateBody))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Update Authorization Tests")
    class UpdateAuthorizationTests {

        private final String validUpdateBody = """
                {
                    "title": "Updated Task Title",
                    "description": "Updated description",
                    "status": "IN_PROGRESS",
                    "priority": "CRITICAL",
                    "estimatedHours": 20,
                    "dueDate": "2026-12-30"
                }
                """;

        @Test
        @DisplayName("Manager and Admin can update a task (200 OK)")
        void hrAndManagerCanUpdateTask() throws Exception {
            Task task1 = createTaskEntity("Task For Admin Update", TaskStatus.TODO, TaskPriority.LOW, 5, null);
            Task task2 = createTaskEntity("Task For Mgr Update", TaskStatus.TODO, TaskPriority.LOW, 5, null);

            String adminToken = createToken("admin.update@example.com", Role.ADMIN);
            mockMvc.perform(put("/api/tasks/" + task1.getId())
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validUpdateBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(task1.getId().intValue())))
                    .andExpect(jsonPath("$.title", is("Updated Task Title")))
                    .andExpect(jsonPath("$.status", is("IN_PROGRESS")))
                    .andExpect(jsonPath("$.priority", is("CRITICAL")));

            String mgrToken = createToken("mgr.update@example.com", Role.MANAGER);
            mockMvc.perform(put("/api/tasks/" + task2.getId())
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validUpdateBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(task2.getId().intValue())));
        }

        @Test
        @DisplayName("Candidate, Employee, and HR cannot update a task (403 Forbidden)")
        void candidateEmployeeAdminCannotUpdateTask() throws Exception {
            Task task = createTaskEntity("Task Restricted", TaskStatus.TODO, TaskPriority.LOW, 5, null);

            String candToken = createToken("cand.update.forbid@example.com", Role.CANDIDATE);
            String empToken = createToken("emp.update.forbid@example.com", Role.EMPLOYEE);
            String hrToken = createToken("hr.update.forbid@example.com", Role.HR);

            mockMvc.perform(put("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + candToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validUpdateBody))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + empToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validUpdateBody))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validUpdateBody))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Status Update Authorization Tests")
    class StatusUpdateAuthorizationTests {

        private final String statusUpdateBody = """
                {
                    "status": "COMPLETED"
                }
                """;

        @Test
        @DisplayName("Manager and Admin can update task status (200 OK)")
        void hrAndManagerCanUpdateTaskStatus() throws Exception {
            Task task1 = createTaskEntity("Status Task 1", TaskStatus.TODO, TaskPriority.LOW, 5, null);
            Task task2 = createTaskEntity("Status Task 2", TaskStatus.TODO, TaskPriority.LOW, 5, null);

            String adminToken = createToken("admin.status@example.com", Role.ADMIN);
            mockMvc.perform(put("/api/tasks/" + task1.getId() + "/status")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(statusUpdateBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(task1.getId().intValue())))
                    .andExpect(jsonPath("$.status", is("COMPLETED")));

            String mgrToken = createToken("mgr.status@example.com", Role.MANAGER);
            mockMvc.perform(put("/api/tasks/" + task2.getId() + "/status")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(statusUpdateBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(task2.getId().intValue())))
                    .andExpect(jsonPath("$.status", is("COMPLETED")));
        }

        @Test
        @DisplayName("Candidate, Employee, and HR cannot update task status (403 Forbidden)")
        void candidateEmployeeAdminCannotUpdateTaskStatus() throws Exception {
            Task task = createTaskEntity("Status Task Forbid", TaskStatus.TODO, TaskPriority.LOW, 5, null);

            String candToken = createToken("cand.status.forbid@example.com", Role.CANDIDATE);
            String empToken = createToken("emp.status.forbid@example.com", Role.EMPLOYEE);
            String hrToken = createToken("hr.status.forbid@example.com", Role.HR);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/status")
                            .header("Authorization", "Bearer " + candToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(statusUpdateBody))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/status")
                            .header("Authorization", "Bearer " + empToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(statusUpdateBody))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/status")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(statusUpdateBody))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Delete Authorization Tests")
    class DeleteAuthorizationTests {

        @Test
        @DisplayName("Manager and Admin can delete a task (204 No Content)")
        void hrAndManagerCanDeleteTask() throws Exception {
            Task task1 = createTaskEntity("Delete Task 1", TaskStatus.TODO, TaskPriority.LOW, 5, null);
            Task task2 = createTaskEntity("Delete Task 2", TaskStatus.TODO, TaskPriority.LOW, 5, null);

            String adminToken = createToken("admin.delete@example.com", Role.ADMIN);
            mockMvc.perform(delete("/api/tasks/" + task1.getId())
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isNoContent());
            assertThat(taskRepository.findById(task1.getId())).isEmpty();

            String mgrToken = createToken("mgr.delete@example.com", Role.MANAGER);
            mockMvc.perform(delete("/api/tasks/" + task2.getId())
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isNoContent());
            assertThat(taskRepository.findById(task2.getId())).isEmpty();
        }

        @Test
        @DisplayName("Candidate, Employee, and HR cannot delete a task (403 Forbidden)")
        void candidateEmployeeAdminCannotDeleteTask() throws Exception {
            Task task = createTaskEntity("Delete Task Forbid", TaskStatus.TODO, TaskPriority.LOW, 5, null);

            String candToken = createToken("cand.delete.forbid@example.com", Role.CANDIDATE);
            String empToken = createToken("emp.delete.forbid@example.com", Role.EMPLOYEE);
            String hrToken = createToken("hr.delete.forbid@example.com", Role.HR);

            mockMvc.perform(delete("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(delete("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + empToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(delete("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            // Verify task was not deleted
            assertThat(taskRepository.findById(task.getId())).isPresent();
        }
    }

    @Nested
    @DisplayName("Functional and Error Handling Tests")
    class FunctionalAndErrorHandlingTests {

        @Test
        @DisplayName("GET non-existent task ID returns 404 Not Found")
        void getNonExistentTaskReturns404() throws Exception {
            String mgrToken = createToken("mgr.notfound@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/99999")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("PUT non-existent task returns 404 Not Found")
        void putNonExistentTaskReturns404() throws Exception {
            String mgrToken = createToken("mgr.notfound.put@example.com", Role.MANAGER);
            String body = """
                    {
                        "title": "Valid Title",
                        "status": "TODO",
                        "priority": "HIGH"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/99999")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("DELETE non-existent task returns 404 Not Found")
        void deleteNonExistentTaskReturns404() throws Exception {
            String mgrToken = createToken("mgr.notfound.del@example.com", Role.MANAGER);

            mockMvc.perform(delete("/api/tasks/99999")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("POST task with blank title returns 400 Bad Request")
        void postTaskWithBlankTitleReturns400() throws Exception {
            String mgrToken = createToken("mgr.val.title@example.com", Role.MANAGER);
            String body = """
                    {
                        "title": "   ",
                        "status": "TODO",
                        "priority": "HIGH"
                    }
                    """;

            mockMvc.perform(post("/api/tasks")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("POST task with title exceeding 150 characters returns 400 Bad Request")
        void postTaskWithOverLengthTitleReturns400() throws Exception {
            String mgrToken = createToken("mgr.val.overtitle@example.com", Role.MANAGER);
            String longTitle = "A".repeat(151);
            String body = String.format("""
                    {
                        "title": "%s",
                        "status": "TODO",
                        "priority": "HIGH"
                    }
                    """, longTitle);

            mockMvc.perform(post("/api/tasks")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("POST task with negative estimatedHours returns 400 Bad Request")
        void postTaskWithNegativeHoursReturns400() throws Exception {
            String mgrToken = createToken("mgr.val.hours@example.com", Role.MANAGER);
            String body = """
                    {
                        "title": "Valid Title",
                        "status": "TODO",
                        "priority": "HIGH",
                        "estimatedHours": -5
                    }
                    """;

            mockMvc.perform(post("/api/tasks")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("GET with invalid enum path variable returns 400 Bad Request")
        void getWithInvalidEnumPathVariableReturns400() throws Exception {
            String mgrToken = createToken("mgr.val.enum@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/status/INVALID_STATUS")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(get("/api/tasks/priority/INVALID_PRIORITY")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("PUT /api/tasks/{id}/status changes only status and leaves other fields intact")
        void putStatusChangesOnlyStatus() throws Exception {
            Task task = createTaskEntity("Preserved Title", TaskStatus.TODO, TaskPriority.HIGH, 12, LocalDate.of(2026, 11, 15));
            String mgrToken = createToken("mgr.status.intact@example.com", Role.MANAGER);

            String body = """
                    {
                        "status": "IN_PROGRESS"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/status")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(task.getId().intValue())))
                    .andExpect(jsonPath("$.status", is("IN_PROGRESS")))
                    .andExpect(jsonPath("$.title", is("Preserved Title")))
                    .andExpect(jsonPath("$.priority", is("HIGH")))
                    .andExpect(jsonPath("$.estimatedHours", is(12)))
                    .andExpect(jsonPath("$.dueDate", is("2026-11-15")));
        }
    }

    @Nested
    @DisplayName("Employee Task Endpoints Tests (/api/tasks/my)")
    class EmployeeTaskEndpointsTests {

        // ==================== GET /api/tasks/my Tests ====================

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/my returns 401")
        void unauthenticatedGetMyTasksReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/my"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE role GET /api/tasks/my returns 403")
        void candidateGetMyTasksReturns403() throws Exception {
            String token = createToken("cand.my@example.com", Role.CANDIDATE);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR role GET /api/tasks/my returns 403")
        void hrGetMyTasksReturns403() throws Exception {
            String token = createToken("hr.my@example.com", Role.HR);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER role GET /api/tasks/my returns 403")
        void managerGetMyTasksReturns403() throws Exception {
            String token = createToken("mgr.my@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("ADMIN role GET /api/tasks/my returns 403")
        void adminGetMyTasksReturns403() throws Exception {
            String token = createToken("adm.my@example.com", Role.ADMIN);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("EMPLOYEE with assigned tasks returns 200 with correctly mapped task data")
        void employeeWithAssignedTasksReturns200WithCorrectlyMappedData() throws Exception {
            User employee = createUserEntity("emp.assigned@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            Task task = createTaskEntity("Build Task Flow", TaskStatus.TODO, TaskPriority.HIGH, 8, LocalDate.of(2026, 12, 1));
            createAssignment(task, employee);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(task.getId().intValue())))
                    .andExpect(jsonPath("$[0].title", is("Build Task Flow")))
                    .andExpect(jsonPath("$[0].description", is("Description for Build Task Flow")))
                    .andExpect(jsonPath("$[0].status", is("TODO")))
                    .andExpect(jsonPath("$[0].priority", is("HIGH")))
                    .andExpect(jsonPath("$[0].estimatedHours", is(8)))
                    .andExpect(jsonPath("$[0].dueDate", is("2026-12-01")))
                    .andExpect(jsonPath("$[0].createdAt", notNullValue()))
                    .andExpect(jsonPath("$[0].updatedAt", notNullValue()))
                    .andExpect(jsonPath("$[0].password").doesNotExist())
                    .andExpect(jsonPath("$[0].user").doesNotExist());
        }

        @Test
        @DisplayName("EMPLOYEE receives only their own assigned tasks")
        void employeeReceivesOnlyTheirOwnAssignedTasks() throws Exception {
            User emp1 = createUserEntity("emp1@example.com", Role.EMPLOYEE);
            User emp2 = createUserEntity("emp2@example.com", Role.EMPLOYEE);

            Task task1 = createTaskEntity("Task For Emp 1", TaskStatus.TODO, TaskPriority.MEDIUM, 4, LocalDate.now().plusDays(5));
            Task task2 = createTaskEntity("Task For Emp 2", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 6, LocalDate.now().plusDays(10));

            createAssignment(task1, emp1);
            createAssignment(task2, emp2);

            String token1 = jwtService.generateToken(emp1);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(task1.getId().intValue())))
                    .andExpect(jsonPath("$[0].title", is("Task For Emp 1")));
        }

        @Test
        @DisplayName("EMPLOYEE with no assignments returns 200 with empty list []")
        void employeeWithNoAssignmentsReturnsEmptyList() throws Exception {
            User employee = createUserEntity("emp.unassigned@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            // Create some tasks not assigned to this employee
            createTaskEntity("Unrelated Task", TaskStatus.TODO, TaskPriority.LOW, 2, LocalDate.now().plusDays(3));

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        // ==================== PUT /api/tasks/my/{taskId}/status Tests ====================

        @Test
        @DisplayName("Unauthenticated PUT /api/tasks/my/{taskId}/status returns 401")
        void unauthenticatedPutMyTaskStatusReturns401() throws Exception {
            String body = """
                    {
                        "status": "IN_PROGRESS"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/my/1/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE role PUT /api/tasks/my/{taskId}/status returns 403")
        void candidatePutMyTaskStatusReturns403() throws Exception {
            String token = createToken("cand.put.my@example.com", Role.CANDIDATE);
            String body = """
                    {
                        "status": "IN_PROGRESS"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/my/1/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR role PUT /api/tasks/my/{taskId}/status returns 403")
        void hrPutMyTaskStatusReturns403() throws Exception {
            String token = createToken("hr.put.my@example.com", Role.HR);
            String body = """
                    {
                        "status": "IN_PROGRESS"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/my/1/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER role PUT /api/tasks/my/{taskId}/status returns 403")
        void managerPutMyTaskStatusReturns403() throws Exception {
            String token = createToken("mgr.put.my@example.com", Role.MANAGER);
            String body = """
                    {
                        "status": "IN_PROGRESS"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/my/1/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("ADMIN role PUT /api/tasks/my/{taskId}/status returns 403")
        void adminPutMyTaskStatusReturns403() throws Exception {
            String token = createToken("adm.put.my@example.com", Role.ADMIN);
            String body = """
                    {
                        "status": "IN_PROGRESS"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/my/1/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("EMPLOYEE updating assigned task returns 200 with updated status")
        void employeeUpdatingAssignedTaskReturns200() throws Exception {
            User employee = createUserEntity("emp.update@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            Task task = createTaskEntity("Task To Update", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().plusDays(7));
            createAssignment(task, employee);

            String body = """
                    {
                        "status": "IN_PROGRESS"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/my/" + task.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(task.getId().intValue())))
                    .andExpect(jsonPath("$.status", is("IN_PROGRESS")))
                    .andExpect(jsonPath("$.title", is("Task To Update")));

            // Verify in DB
            Task fromDb = taskRepository.findById(task.getId()).orElseThrow();
            assertThat(fromDb.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        }

        @Test
        @DisplayName("EMPLOYEE updating unassigned task returns 403 Forbidden")
        void employeeUpdatingUnassignedTaskReturns403() throws Exception {
            User employee = createUserEntity("emp.unassigned.put@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            Task task = createTaskEntity("Task Not Assigned", TaskStatus.TODO, TaskPriority.LOW, 5, LocalDate.now().plusDays(3));

            String body = """
                    {
                        "status": "IN_PROGRESS"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/my/" + task.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message", is("You are not assigned to this task")));
        }

        @Test
        @DisplayName("EMPLOYEE updating non-existent task returns 404 Not Found")
        void employeeUpdatingNonExistentTaskReturns404() throws Exception {
            User employee = createUserEntity("emp.missing.task@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            String body = """
                    {
                        "status": "IN_PROGRESS"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/my/99999/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Task not found with ID: 99999")));
        }

        @Test
        @DisplayName("EMPLOYEE updating with null status returns 400 Bad Request")
        void employeeUpdatingWithNullStatusReturns400() throws Exception {
            User employee = createUserEntity("emp.null.status@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            Task task = createTaskEntity("Task Null Status", TaskStatus.TODO, TaskPriority.MEDIUM, 4, LocalDate.now().plusDays(2));
            createAssignment(task, employee);

            String body = """
                    {
                        "status": null
                    }
                    """;

            mockMvc.perform(put("/api/tasks/my/" + task.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("EMPLOYEE updating with invalid enum status returns 400 Bad Request")
        void employeeUpdatingWithInvalidEnumStatusReturns400() throws Exception {
            User employee = createUserEntity("emp.inv.status@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            Task task = createTaskEntity("Task Inv Status", TaskStatus.TODO, TaskPriority.MEDIUM, 4, LocalDate.now().plusDays(2));
            createAssignment(task, employee);

            String body = """
                    {
                        "status": "NOT_A_VALID_STATUS"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/my/" + task.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("EMPLOYEE status update modifies only status and preserves other task fields and assignment")
        void employeeStatusUpdatePreservesOtherFieldsAndAssignment() throws Exception {
            User employee = createUserEntity("emp.preserve@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            Task task = createTaskEntity("Original Preserved Title", TaskStatus.TODO, TaskPriority.CRITICAL, 15, LocalDate.of(2026, 12, 25));
            TaskAssignment assignment = createAssignment(task, employee);

            String body = """
                    {
                        "status": "COMPLETED"
                    }
                    """;

            mockMvc.perform(put("/api/tasks/my/" + task.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(task.getId().intValue())))
                    .andExpect(jsonPath("$.status", is("COMPLETED")))
                    .andExpect(jsonPath("$.title", is("Original Preserved Title")))
                    .andExpect(jsonPath("$.priority", is("CRITICAL")))
                    .andExpect(jsonPath("$.estimatedHours", is(15)))
                    .andExpect(jsonPath("$.dueDate", is("2026-12-25")));

            // Verify in DB that fields are preserved
            Task fromDb = taskRepository.findById(task.getId()).orElseThrow();
            assertThat(fromDb.getStatus()).isEqualTo(TaskStatus.COMPLETED);
            assertThat(fromDb.getTitle()).isEqualTo("Original Preserved Title");
            assertThat(fromDb.getPriority()).isEqualTo(TaskPriority.CRITICAL);
            assertThat(fromDb.getEstimatedHours()).isEqualTo(15);
            assertThat(fromDb.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 25));

            // Verify assignment remains intact
            assertThat(taskAssignmentRepository.existsByTaskIdAndEmployeeId(task.getId(), employee.getId())).isTrue();
            assertThat(taskAssignmentRepository.findById(assignment.getId())).isPresent();
        }
    }

    @Nested
    @DisplayName("Stage 6.12 Assignment-Aware Queries & Multi-Criteria Task Filtering Tests")
    class Stage612QueryAndFilterTests {

        // ==================== GET /api/tasks/unassigned Tests ====================

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/unassigned returns 401")
        void unauthenticatedGetUnassignedReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/unassigned"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("MANAGER and ADMIN can access GET /api/tasks/unassigned; CANDIDATE, EMPLOYEE, HR get 403")
        void managementRolesCanAccessUnassignedAndOthersRejected() throws Exception {
            for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
                String token = createToken("unassigned." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/unassigned")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk());
            }
            for (Role unauthorized : List.of(Role.CANDIDATE, Role.EMPLOYEE, Role.HR)) {
                String token = createToken("unassigned.forbid." + unauthorized.name().toLowerCase() + "@example.com", unauthorized);
                mockMvc.perform(get("/api/tasks/unassigned")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("GET /api/tasks/unassigned returns only tasks without assignments")
        void unassignedReturnsOnlyTasksWithoutAssignments() throws Exception {
            User employee = createUserEntity("emp.unassigned@example.com", Role.EMPLOYEE);
            String token = createToken("mgr.unassigned@example.com", Role.MANAGER);

            Task task1 = createTaskEntity("Unassigned Task 1", TaskStatus.TODO, TaskPriority.HIGH, 6, LocalDate.of(2026, 12, 10));
            Task task2 = createTaskEntity("Assigned Task 2", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 8, LocalDate.of(2026, 12, 11));
            Task task3 = createTaskEntity("Unassigned Task 3", TaskStatus.TODO, TaskPriority.LOW, 4, LocalDate.of(2026, 12, 12));

            createAssignment(task2, employee);

            mockMvc.perform(get("/api/tasks/unassigned")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].id", is(task1.getId().intValue())))
                    .andExpect(jsonPath("$[0].title", is("Unassigned Task 1")))
                    .andExpect(jsonPath("$[0].status", is("TODO")))
                    .andExpect(jsonPath("$[0].priority", is("HIGH")))
                    .andExpect(jsonPath("$[1].id", is(task3.getId().intValue())))
                    .andExpect(jsonPath("$[1].title", is("Unassigned Task 3")))
                    .andExpect(jsonPath("$[1].status", is("TODO")))
                    .andExpect(jsonPath("$[1].priority", is("LOW")));
        }

        @Test
        @DisplayName("GET /api/tasks/unassigned returns empty list when all tasks are assigned")
        void unassignedReturnsEmptyListWhenAllTasksAssigned() throws Exception {
            User employee = createUserEntity("emp.allassigned@example.com", Role.EMPLOYEE);
            String token = createToken("mgr.allassigned@example.com", Role.MANAGER);

            Task task1 = createTaskEntity("Task A", TaskStatus.TODO, TaskPriority.HIGH, 4, LocalDate.now().plusDays(5));
            Task task2 = createTaskEntity("Task B", TaskStatus.IN_PROGRESS, TaskPriority.LOW, 6, LocalDate.now().plusDays(6));

            createAssignment(task1, employee);
            createAssignment(task2, employee);

            mockMvc.perform(get("/api/tasks/unassigned")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("GET /api/tasks/unassigned returns all tasks when no assignments exist")
        void unassignedReturnsAllTasksWhenNoAssignmentsExist() throws Exception {
            String token = createToken("mgr.noneassigned@example.com", Role.MANAGER);

            createTaskEntity("Task 1", TaskStatus.TODO, TaskPriority.HIGH, 4, LocalDate.now().plusDays(5));
            createTaskEntity("Task 2", TaskStatus.TODO, TaskPriority.MEDIUM, 6, LocalDate.now().plusDays(6));

            mockMvc.perform(get("/api/tasks/unassigned")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));
        }

        // ==================== GET /api/tasks/filter Tests ====================

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/filter returns 401")
        void unauthenticatedFilterReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/filter"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("MANAGER and ADMIN can access GET /api/tasks/filter; CANDIDATE, EMPLOYEE, HR get 403")
        void managementRolesCanAccessFilterAndOthersRejected() throws Exception {
            for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
                String token = createToken("filter." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/filter")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk());
            }
            for (Role unauthorized : List.of(Role.CANDIDATE, Role.EMPLOYEE, Role.HR)) {
                String token = createToken("filter.forbid." + unauthorized.name().toLowerCase() + "@example.com", unauthorized);
                mockMvc.perform(get("/api/tasks/filter")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("GET /api/tasks/filter with status and priority returns matching tasks")
        void filterByBothStatusAndPriorityReturnsMatches() throws Exception {
            String token = createToken("filter.mgr@example.com", Role.MANAGER);

            Task matching = createTaskEntity("Matching Task", TaskStatus.TODO, TaskPriority.HIGH, 5, LocalDate.now().plusDays(3));
            createTaskEntity("Wrong Status", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 5, LocalDate.now().plusDays(3));
            createTaskEntity("Wrong Priority", TaskStatus.TODO, TaskPriority.LOW, 5, LocalDate.now().plusDays(3));
            createTaskEntity("Wrong Both", TaskStatus.COMPLETED, TaskPriority.CRITICAL, 5, LocalDate.now().plusDays(3));

            mockMvc.perform(get("/api/tasks/filter")
                            .header("Authorization", "Bearer " + token)
                            .param("status", "TODO")
                            .param("priority", "HIGH"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(matching.getId().intValue())))
                    .andExpect(jsonPath("$[0].title", is("Matching Task")))
                    .andExpect(jsonPath("$[0].status", is("TODO")))
                    .andExpect(jsonPath("$[0].priority", is("HIGH")));
        }

        @Test
        @DisplayName("GET /api/tasks/filter with status only returns tasks matching status")
        void filterByStatusOnlyReturnsMatches() throws Exception {
            String token = createToken("filter.status@example.com", Role.MANAGER);

            createTaskEntity("Task 1", TaskStatus.TODO, TaskPriority.LOW, 3, LocalDate.now().plusDays(3));
            createTaskEntity("Task 2", TaskStatus.TODO, TaskPriority.CRITICAL, 5, LocalDate.now().plusDays(4));
            createTaskEntity("Task 3", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 7, LocalDate.now().plusDays(5));

            mockMvc.perform(get("/api/tasks/filter")
                            .header("Authorization", "Bearer " + token)
                            .param("status", "TODO"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        @DisplayName("GET /api/tasks/filter with priority only returns tasks matching priority")
        void filterByPriorityOnlyReturnsMatches() throws Exception {
            String token = createToken("filter.priority@example.com", Role.MANAGER);

            createTaskEntity("Task 1", TaskStatus.TODO, TaskPriority.HIGH, 3, LocalDate.now().plusDays(3));
            createTaskEntity("Task 2", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 5, LocalDate.now().plusDays(4));
            createTaskEntity("Task 3", TaskStatus.COMPLETED, TaskPriority.LOW, 7, LocalDate.now().plusDays(5));

            mockMvc.perform(get("/api/tasks/filter")
                            .header("Authorization", "Bearer " + token)
                            .param("priority", "HIGH"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        @DisplayName("GET /api/tasks/filter without parameters returns all tasks")
        void filterWithoutParametersReturnsAllTasks() throws Exception {
            String token = createToken("filter.all@example.com", Role.MANAGER);

            createTaskEntity("Task 1", TaskStatus.TODO, TaskPriority.LOW, 3, LocalDate.now().plusDays(3));
            createTaskEntity("Task 2", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 5, LocalDate.now().plusDays(4));

            mockMvc.perform(get("/api/tasks/filter")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        @DisplayName("GET /api/tasks/filter with invalid status returns 400 Bad Request")
        void filterWithInvalidStatusReturns400() throws Exception {
            String token = createToken("filter.bad.status@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/filter")
                            .header("Authorization", "Bearer " + token)
                            .param("status", "INVALID_STATUS"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("GET /api/tasks/filter with invalid priority returns 400 Bad Request")
        void filterWithInvalidPriorityReturns400() throws Exception {
            String token = createToken("filter.bad.prio@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/filter")
                            .header("Authorization", "Bearer " + token)
                            .param("priority", "SUPER_HIGH"))
                    .andExpect(status().isBadRequest());
        }

        // ==================== GET /api/tasks/my?status=... Tests ====================

        @Test
        @DisplayName("EMPLOYEE GET /api/tasks/my?status=... returns only matching tasks")
        void employeeGetMyTasksWithStatusFilterReturnsMatchingTasks() throws Exception {
            User employee = createUserEntity("emp.statusfilter@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            Task task1 = createTaskEntity("Task TODO", TaskStatus.TODO, TaskPriority.HIGH, 4, LocalDate.now().plusDays(3));
            Task task2 = createTaskEntity("Task IN_PROGRESS", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 8, LocalDate.now().plusDays(4));
            Task task3 = createTaskEntity("Task COMPLETED", TaskStatus.COMPLETED, TaskPriority.LOW, 2, LocalDate.now().plusDays(5));

            createAssignment(task1, employee);
            createAssignment(task2, employee);
            createAssignment(task3, employee);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token)
                            .param("status", "TODO"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(task1.getId().intValue())))
                    .andExpect(jsonPath("$[0].title", is("Task TODO")))
                    .andExpect(jsonPath("$[0].status", is("TODO")));
        }

        @Test
        @DisplayName("EMPLOYEE GET /api/tasks/my without status param returns all assigned tasks")
        void employeeGetMyTasksWithoutStatusReturnsAllAssignedTasks() throws Exception {
            User employee = createUserEntity("emp.nostatus@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            Task task1 = createTaskEntity("Task 1", TaskStatus.TODO, TaskPriority.HIGH, 4, LocalDate.now().plusDays(3));
            Task task2 = createTaskEntity("Task 2", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 8, LocalDate.now().plusDays(4));

            createAssignment(task1, employee);
            createAssignment(task2, employee);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        @DisplayName("EMPLOYEE GET /api/tasks/my with status filter returns empty list when no tasks match")
        void employeeGetMyTasksWithStatusFilterNoMatchesReturnsEmptyList() throws Exception {
            User employee = createUserEntity("emp.nomatches@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            Task task = createTaskEntity("Task TODO", TaskStatus.TODO, TaskPriority.HIGH, 4, LocalDate.now().plusDays(3));
            createAssignment(task, employee);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token)
                            .param("status", "CANCELLED"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("EMPLOYEE GET /api/tasks/my with invalid status returns 400 Bad Request")
        void employeeGetMyTasksWithInvalidStatusReturns400() throws Exception {
            User employee = createUserEntity("emp.invalidstatus@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token)
                            .param("status", "NOT_A_VALID_STATUS"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/my with status filter returns 401")
        void unauthenticatedGetMyTasksWithStatusReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/my")
                            .param("status", "TODO"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE role GET /api/tasks/my with status filter returns 403")
        void candidateGetMyTasksWithStatusReturns403() throws Exception {
            String token = createToken("cand.myfilter@example.com", Role.CANDIDATE);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token)
                            .param("status", "TODO"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR role GET /api/tasks/my with status filter returns 403")
        void hrGetMyTasksWithStatusReturns403() throws Exception {
            String token = createToken("hr.myfilter@example.com", Role.HR);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token)
                            .param("status", "TODO"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER role GET /api/tasks/my with status filter returns 403")
        void managerGetMyTasksWithStatusReturns403() throws Exception {
            String token = createToken("mgr.myfilter@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token)
                            .param("status", "TODO"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("ADMIN role GET /api/tasks/my with status filter returns 403")
        void adminGetMyTasksWithStatusReturns403() throws Exception {
            String token = createToken("adm.myfilter@example.com", Role.ADMIN);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token)
                            .param("status", "TODO"))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Stage 6.13 Employee Workload & Capacity Visibility Integration Tests")
    class Stage613WorkloadIntegrationTests {

        // ==================== GET /api/tasks/my/workload Tests ====================

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/my/workload returns 401")
        void unauthenticatedGetMyWorkloadReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/my/workload"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("EMPLOYEE role GET /api/tasks/my/workload returns 200 with accurate metrics")
        void employeeGetMyWorkloadReturns200WithFullMetrics() throws Exception {
            User employee = createUserEntity("emp.workload@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            LocalDate today = LocalDate.now();
            Task t1 = createTaskEntity("Task TODO Overdue", TaskStatus.TODO, TaskPriority.HIGH, 10, today.minusDays(2));
            Task t2 = createTaskEntity("Task IN_PROGRESS Future", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 15, today.plusDays(3));
            Task t3 = createTaskEntity("Task COMPLETED Past", TaskStatus.COMPLETED, TaskPriority.LOW, 20, today.minusDays(5));
            Task t4 = createTaskEntity("Task CANCELLED", TaskStatus.CANCELLED, TaskPriority.LOW, 5, null);

            createAssignment(t1, employee);
            createAssignment(t2, employee);
            createAssignment(t3, employee);
            createAssignment(t4, employee);

            mockMvc.perform(get("/api/tasks/my/workload")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.employeeId", is(employee.getId().intValue())))
                    .andExpect(jsonPath("$.employeeEmail", is("emp.workload@example.com")))
                    .andExpect(jsonPath("$.totalAssignedTasks", is(4)))
                    .andExpect(jsonPath("$.activeTasksCount", is(2)))
                    .andExpect(jsonPath("$.completedTasksCount", is(1)))
                    .andExpect(jsonPath("$.cancelledTasksCount", is(1)))
                    .andExpect(jsonPath("$.totalEstimatedHours", is(50)))
                    .andExpect(jsonPath("$.activeEstimatedHours", is(25)))
                    .andExpect(jsonPath("$.overdueTasksCount", is(1)))
                    .andExpect(jsonPath("$.capacityThreshold", is(40)))
                    .andExpect(jsonPath("$.overloaded", is(false)));
        }

        @Test
        @DisplayName("EMPLOYEE GET /api/tasks/my/workload with custom capacity threshold recalculates overload")
        void employeeGetMyWorkloadCustomThresholdRecalculatesOverload() throws Exception {
            User employee = createUserEntity("emp.thresh@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            Task t = createTaskEntity("Heavy Task", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 25, null);
            createAssignment(t, employee);

            mockMvc.perform(get("/api/tasks/my/workload")
                            .header("Authorization", "Bearer " + token)
                            .param("capacityThreshold", "20"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.capacityThreshold", is(20)))
                    .andExpect(jsonPath("$.activeEstimatedHours", is(25)))
                    .andExpect(jsonPath("$.overloaded", is(true)));
        }

        @Test
        @DisplayName("EMPLOYEE GET /api/tasks/my/workload with negative threshold returns 400 Bad Request")
        void employeeGetMyWorkloadNegativeThresholdReturns400() throws Exception {
            User employee = createUserEntity("emp.neg.thresh@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            mockMvc.perform(get("/api/tasks/my/workload")
                            .header("Authorization", "Bearer " + token)
                            .param("capacityThreshold", "-1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Capacity threshold must be non-negative")));
        }

        @Test
        @DisplayName("EMPLOYEE GET /api/tasks/my/workload with invalid string threshold returns 400 Bad Request")
        void employeeGetMyWorkloadInvalidThresholdReturns400() throws Exception {
            User employee = createUserEntity("emp.inv.thresh@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            mockMvc.perform(get("/api/tasks/my/workload")
                            .header("Authorization", "Bearer " + token)
                            .param("capacityThreshold", "not-a-number"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Non-EMPLOYEE roles GET /api/tasks/my/workload return 403 Forbidden")
        void nonEmployeeRolesGetMyWorkloadReturn403() throws Exception {
            for (Role role : List.of(Role.CANDIDATE, Role.HR, Role.MANAGER, Role.ADMIN)) {
                String token = createToken("my.workload." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/my/workload")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        // ==================== GET /api/tasks/employee/{employeeId}/workload Tests ====================

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/employee/{employeeId}/workload returns 401")
        void unauthenticatedGetEmployeeWorkloadReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/1/workload"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Management roles (MANAGER, ADMIN) can access GET /api/tasks/employee/{employeeId}/workload")
        void managementRolesCanAccessEmployeeWorkload() throws Exception {
            User employee = createUserEntity("emp.mgmt.target@example.com", Role.EMPLOYEE);

            for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
                String token = createToken("mgmt." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/employee/" + employee.getId() + "/workload")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.employeeId", is(employee.getId().intValue())));
            }
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR roles GET /api/tasks/employee/{employeeId}/workload return 403 Forbidden")
        void candidateAndEmployeeGetEmployeeWorkloadReturn403() throws Exception {
            User employee = createUserEntity("emp.target.forbidden@example.com", Role.EMPLOYEE);

            for (Role role : List.of(Role.CANDIDATE, Role.EMPLOYEE, Role.HR)) {
                String token = createToken("forbidden." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/employee/" + employee.getId() + "/workload")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/workload returns 404 for non-existent employee")
        void getEmployeeWorkloadReturns404ForNonExistent() throws Exception {
            String token = createToken("mgr.missing.emp@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/employee/99999/workload")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Employee not found with ID: 99999")));
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/workload returns 400 for non-employee user")
        void getEmployeeWorkloadReturns400ForNonEmployee() throws Exception {
            User managerUser = createUserEntity("mgr.nonemp@example.com", Role.MANAGER);
            String token = createToken("mgr.check.nonemp@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/employee/" + managerUser.getId() + "/workload")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("User must have EMPLOYEE role")));
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/workload applies custom capacity threshold")
        void getEmployeeWorkloadAppliesCustomCapacityThreshold() throws Exception {
            User employee = createUserEntity("emp.custom.thresh@example.com", Role.EMPLOYEE);
            String token = createToken("admin.thresh@example.com", Role.ADMIN);

            mockMvc.perform(get("/api/tasks/employee/" + employee.getId() + "/workload")
                            .header("Authorization", "Bearer " + token)
                            .param("capacityThreshold", "35"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.capacityThreshold", is(35)));
        }

        // ==================== GET /api/tasks/workload Tests ====================

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/workload returns 401")
        void unauthenticatedGetAllWorkloadReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/workload"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Management roles (MANAGER, ADMIN) can access GET /api/tasks/workload")
        void managementRolesCanAccessAllWorkload() throws Exception {
            for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
                String token = createToken("all.mgmt." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/workload")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk());
            }
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR roles GET /api/tasks/workload return 403 Forbidden")
        void candidateAndEmployeeGetAllWorkloadReturn403() throws Exception {
            for (Role role : List.of(Role.CANDIDATE, Role.EMPLOYEE, Role.HR)) {
                String token = createToken("all.forbidden." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/workload")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("GET /api/tasks/workload returns all employees and filters by overloaded")
        void getAllWorkloadReturnsAllAndFiltersByOverloaded() throws Exception {
            String managerToken = createToken("mgr.view.all@example.com", Role.MANAGER);

            User emp1 = createUserEntity("emp.overloaded@example.com", Role.EMPLOYEE);
            User emp2 = createUserEntity("emp.normal@example.com", Role.EMPLOYEE);

            Task taskHeavy = createTaskEntity("Heavy", TaskStatus.TODO, TaskPriority.CRITICAL, 45, null);
            Task taskLight = createTaskEntity("Light", TaskStatus.TODO, TaskPriority.LOW, 20, null);

            createAssignment(taskHeavy, emp1);
            createAssignment(taskLight, emp2);

            // No filter: returns both
            mockMvc.perform(get("/api/tasks/workload")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            // Filter overloaded = true: returns only emp1
            mockMvc.perform(get("/api/tasks/workload")
                            .header("Authorization", "Bearer " + managerToken)
                            .param("overloaded", "true"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].employeeId", is(emp1.getId().intValue())))
                    .andExpect(jsonPath("$[0].overloaded", is(true)));

            // Filter overloaded = false: returns only emp2
            mockMvc.perform(get("/api/tasks/workload")
                            .header("Authorization", "Bearer " + managerToken)
                            .param("overloaded", "false"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].employeeId", is(emp2.getId().intValue())))
                    .andExpect(jsonPath("$[0].overloaded", is(false)));
        }

        @Test
        @DisplayName("GET /api/tasks/workload with negative threshold returns 400 Bad Request")
        void getAllWorkloadWithNegativeThresholdReturns400() throws Exception {
            String token = createToken("mgr.neg.all@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/workload")
                            .header("Authorization", "Bearer " + token)
                            .param("capacityThreshold", "-10"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Capacity threshold must be non-negative")));
        }

        @Test
        @DisplayName("GET /api/tasks/workload with custom threshold applies to all employees")
        void getAllWorkloadWithCustomThresholdAppliesToAll() throws Exception {
            String token = createToken("mgr.custom.all@example.com", Role.MANAGER);
            createUserEntity("emp.thresh.test@example.com", Role.EMPLOYEE);

            mockMvc.perform(get("/api/tasks/workload")
                            .header("Authorization", "Bearer " + token)
                            .param("capacityThreshold", "50"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].capacityThreshold", is(50)));
        }
    }

    @Nested
    @DisplayName("Stage 6.14 Task Deadline Monitoring & Overdue Task Visibility Integration Tests")
    class Stage614DeadlinesAndOverdueIntegrationTests {

        // ==================== GET /api/tasks/my/overdue Tests ====================

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/my/overdue returns 401")
        void unauthenticatedGetMyOverdueReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/my/overdue"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("EMPLOYEE role GET /api/tasks/my/overdue returns 200 with only active overdue tasks")
        void employeeGetMyOverdueReturns200WithOverdueTasks() throws Exception {
            User employee = createUserEntity("emp.my.overdue@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            LocalDate today = LocalDate.now();
            Task t1 = createTaskEntity("Overdue TODO", TaskStatus.TODO, TaskPriority.HIGH, 4, today.minusDays(2));
            Task t2 = createTaskEntity("Overdue IN_PROGRESS", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 6, today.minusDays(1));
            Task t3 = createTaskEntity("Future Task", TaskStatus.TODO, TaskPriority.LOW, 3, today.plusDays(3));
            Task t4 = createTaskEntity("Completed Past", TaskStatus.COMPLETED, TaskPriority.HIGH, 5, today.minusDays(5));

            createAssignment(t1, employee);
            createAssignment(t2, employee);
            createAssignment(t3, employee);
            createAssignment(t4, employee);

            mockMvc.perform(get("/api/tasks/my/overdue")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].id", is(t1.getId().intValue())))
                    .andExpect(jsonPath("$[0].title", is("Overdue TODO")))
                    .andExpect(jsonPath("$[1].id", is(t2.getId().intValue())))
                    .andExpect(jsonPath("$[1].title", is("Overdue IN_PROGRESS")));
        }

        @Test
        @DisplayName("Non-EMPLOYEE roles GET /api/tasks/my/overdue return 403 Forbidden")
        void nonEmployeeRolesGetMyOverdueReturn403() throws Exception {
            for (Role role : List.of(Role.CANDIDATE, Role.HR, Role.MANAGER, Role.ADMIN)) {
                String token = createToken("my.overdue." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/my/overdue")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        // ==================== GET /api/tasks/my/due-soon Tests ====================

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/my/due-soon returns 401")
        void unauthenticatedGetMyDueSoonReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/my/due-soon"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("EMPLOYEE role GET /api/tasks/my/due-soon returns 200 with tasks in default 7-day window")
        void employeeGetMyDueSoonDefaultWindowReturns200() throws Exception {
            User employee = createUserEntity("emp.my.duesoon@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            LocalDate today = LocalDate.now();
            Task t1 = createTaskEntity("Due Soon 1", TaskStatus.TODO, TaskPriority.HIGH, 4, today.plusDays(3));
            Task t2 = createTaskEntity("Due Today", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 6, today);
            Task t3 = createTaskEntity("Due Outside Window", TaskStatus.TODO, TaskPriority.LOW, 3, today.plusDays(10));
            Task t4 = createTaskEntity("Overdue", TaskStatus.TODO, TaskPriority.HIGH, 5, today.minusDays(1));

            createAssignment(t1, employee);
            createAssignment(t2, employee);
            createAssignment(t3, employee);
            createAssignment(t4, employee);

            mockMvc.perform(get("/api/tasks/my/due-soon")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].id", is(t1.getId().intValue())))
                    .andExpect(jsonPath("$[1].id", is(t2.getId().intValue())));
        }

        @Test
        @DisplayName("EMPLOYEE role GET /api/tasks/my/due-soon with custom days window returns 200")
        void employeeGetMyDueSoonCustomWindowReturns200() throws Exception {
            User employee = createUserEntity("emp.custom.duesoon@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            LocalDate today = LocalDate.now();
            Task t1 = createTaskEntity("Due Soon 1", TaskStatus.TODO, TaskPriority.HIGH, 4, today.plusDays(3));
            Task t2 = createTaskEntity("Due Soon 2", TaskStatus.TODO, TaskPriority.LOW, 3, today.plusDays(10));

            createAssignment(t1, employee);
            createAssignment(t2, employee);

            mockMvc.perform(get("/api/tasks/my/due-soon")
                            .header("Authorization", "Bearer " + token)
                            .param("days", "14"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        @DisplayName("EMPLOYEE role GET /api/tasks/my/due-soon with negative days returns 400 Bad Request")
        void employeeGetMyDueSoonNegativeDaysReturns400() throws Exception {
            User employee = createUserEntity("emp.neg.duesoon@example.com", Role.EMPLOYEE);
            String token = jwtService.generateToken(employee);

            mockMvc.perform(get("/api/tasks/my/due-soon")
                            .header("Authorization", "Bearer " + token)
                            .param("days", "-1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Days must be non-negative")));
        }

        @Test
        @DisplayName("Non-EMPLOYEE roles GET /api/tasks/my/due-soon return 403 Forbidden")
        void nonEmployeeRolesGetMyDueSoonReturn403() throws Exception {
            for (Role role : List.of(Role.CANDIDATE, Role.HR, Role.MANAGER, Role.ADMIN)) {
                String token = createToken("my.duesoon." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/my/due-soon")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        // ==================== GET /api/tasks/overdue Tests ====================

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/overdue returns 401")
        void unauthenticatedGetOverdueReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/overdue"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Management roles (MANAGER, ADMIN) can access GET /api/tasks/overdue")
        void managementRolesCanAccessGetOverdue() throws Exception {
            for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
                String token = createToken("overdue.mgmt." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/overdue")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk());
            }
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR roles GET /api/tasks/overdue return 403 Forbidden")
        void candidateAndEmployeeGetOverdueReturn403() throws Exception {
            for (Role role : List.of(Role.CANDIDATE, Role.EMPLOYEE, Role.HR)) {
                String token = createToken("overdue.forbidden." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/overdue")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("GET /api/tasks/overdue with priority filter returns matching tasks")
        void getOverdueWithPriorityFilterReturnsMatchingTasks() throws Exception {
            String token = createToken("mgr.overdue.prio@example.com", Role.MANAGER);
            LocalDate today = LocalDate.now();

            Task tHigh = createTaskEntity("High Overdue", TaskStatus.TODO, TaskPriority.HIGH, 4, today.minusDays(1));
            createTaskEntity("Low Overdue", TaskStatus.TODO, TaskPriority.LOW, 4, today.minusDays(1));

            mockMvc.perform(get("/api/tasks/overdue")
                            .header("Authorization", "Bearer " + token)
                            .param("priority", "HIGH"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(tHigh.getId().intValue())))
                    .andExpect(jsonPath("$[0].priority", is("HIGH")));
        }

        @Test
        @DisplayName("GET /api/tasks/overdue with invalid priority returns 400 Bad Request")
        void getOverdueWithInvalidPriorityReturns400() throws Exception {
            String token = createToken("mgr.overdue.inv@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/overdue")
                            .header("Authorization", "Bearer " + token)
                            .param("priority", "SUPER_URGENT"))
                    .andExpect(status().isBadRequest());
        }

        // ==================== GET /api/tasks/employee/{employeeId}/overdue Tests ====================

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/employee/{employeeId}/overdue returns 401")
        void unauthenticatedGetEmployeeOverdueReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/1/overdue"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Management roles (MANAGER, ADMIN) can access GET /api/tasks/employee/{employeeId}/overdue")
        void managementRolesCanAccessEmployeeOverdue() throws Exception {
            User employee = createUserEntity("emp.target.overdue@example.com", Role.EMPLOYEE);

            for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
                String token = createToken("emp.overdue." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/employee/" + employee.getId() + "/overdue")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk());
            }
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR roles GET /api/tasks/employee/{employeeId}/overdue return 403 Forbidden")
        void candidateAndEmployeeGetEmployeeOverdueReturn403() throws Exception {
            User employee = createUserEntity("emp.forbidden.target@example.com", Role.EMPLOYEE);

            for (Role role : List.of(Role.CANDIDATE, Role.EMPLOYEE, Role.HR)) {
                String token = createToken("emp.overdue.forbid." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/employee/" + employee.getId() + "/overdue")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/overdue returns 404 for non-existent employee")
        void getEmployeeOverdueReturns404ForNonExistent() throws Exception {
            String token = createToken("mgr.emp.missing@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/employee/99999/overdue")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Employee not found with ID: 99999")));
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/overdue returns 400 for non-employee user")
        void getEmployeeOverdueReturns400ForNonEmployee() throws Exception {
            User managerUser = createUserEntity("mgr.target.nonemp@example.com", Role.MANAGER);
            String token = createToken("mgr.emp.nonemp@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/employee/" + managerUser.getId() + "/overdue")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("User must have EMPLOYEE role")));
        }

        // ==================== GET /api/tasks/due-soon Tests ====================

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/due-soon returns 401")
        void unauthenticatedGetDueSoonReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/due-soon"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Management roles (MANAGER, ADMIN) can access GET /api/tasks/due-soon")
        void managementRolesCanAccessDueSoon() throws Exception {
            for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
                String token = createToken("duesoon.mgmt." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/due-soon")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk());
            }
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR roles GET /api/tasks/due-soon return 403 Forbidden")
        void candidateAndEmployeeGetDueSoonReturn403() throws Exception {
            for (Role role : List.of(Role.CANDIDATE, Role.EMPLOYEE, Role.HR)) {
                String token = createToken("duesoon.forbid." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/due-soon")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("GET /api/tasks/due-soon with negative days returns 400 Bad Request")
        void getDueSoonWithNegativeDaysReturns400() throws Exception {
            String token = createToken("mgr.duesoon.neg@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/due-soon")
                            .header("Authorization", "Bearer " + token)
                            .param("days", "-5"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Days must be non-negative")));
        }
    }

    @Nested
    @DisplayName("Stage 6.15: Task Portfolio Summary Integration Tests")
    class Stage615TaskSummaryIntegrationTests {

        @Test
        @DisplayName("Unauthenticated GET /api/tasks/summary returns 401 Unauthorized")
        void unauthenticatedGetTaskSummaryReturns401() throws Exception {
            mockMvc.perform(get("/api/tasks/summary"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Management roles (MANAGER, ADMIN) can access GET /api/tasks/summary")
        void managementRolesCanAccessTaskSummary() throws Exception {
            for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
                String token = createToken("summary.mgmt." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/summary")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk());
            }
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR roles GET /api/tasks/summary return 403 Forbidden")
        void candidateAndEmployeeGetTaskSummaryReturn403() throws Exception {
            for (Role role : List.of(Role.CANDIDATE, Role.EMPLOYEE, Role.HR)) {
                String token = createToken("summary.forbid." + role.name().toLowerCase() + "@example.com", role);
                mockMvc.perform(get("/api/tasks/summary")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("GET /api/tasks/summary returns zero metrics when no tasks exist")
        void getTaskSummaryReturnsEmptySummaryWhenNoTasks() throws Exception {
            String token = createToken("mgr.summary.empty@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/summary")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalTasks", is(0)))
                    .andExpect(jsonPath("$.todoTasks", is(0)))
                    .andExpect(jsonPath("$.inProgressTasks", is(0)))
                    .andExpect(jsonPath("$.completedTasks", is(0)))
                    .andExpect(jsonPath("$.cancelledTasks", is(0)))
                    .andExpect(jsonPath("$.lowPriorityTasks", is(0)))
                    .andExpect(jsonPath("$.mediumPriorityTasks", is(0)))
                    .andExpect(jsonPath("$.highPriorityTasks", is(0)))
                    .andExpect(jsonPath("$.criticalPriorityTasks", is(0)))
                    .andExpect(jsonPath("$.assignedTasks", is(0)))
                    .andExpect(jsonPath("$.unassignedTasks", is(0)))
                    .andExpect(jsonPath("$.overdueTasks", is(0)))
                    .andExpect(jsonPath("$.dueSoonTasks", is(0)))
                    .andExpect(jsonPath("$.tasksWithoutDueDate", is(0)))
                    .andExpect(jsonPath("$.totalEstimatedHours", is(0)))
                    .andExpect(jsonPath("$.activeEstimatedHours", is(0)))
                    .andExpect(jsonPath("$.completedEstimatedHours", is(0)))
                    .andExpect(jsonPath("$.completionRate", is(0.0)));
        }

        @Test
        @DisplayName("GET /api/tasks/summary returns accurate aggregated metrics with tasks and assignments")
        void getTaskSummaryReturnsAccurateMetrics() throws Exception {
            String token = createToken("mgr.summary.full@example.com", Role.MANAGER);
            User employee = createUserEntity("emp.summary.full@example.com", Role.EMPLOYEE);
            LocalDate today = LocalDate.now();

            Task t1 = createTaskEntity("Task 1", TaskStatus.TODO, TaskPriority.HIGH, 10, today.minusDays(2));
            Task t2 = createTaskEntity("Task 2", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 5, today.plusDays(3));
            Task t3 = createTaskEntity("Task 3", TaskStatus.COMPLETED, TaskPriority.LOW, 8, today.plusDays(5));
            Task t4 = createTaskEntity("Task 4", TaskStatus.CANCELLED, TaskPriority.CRITICAL, 2, null);

            createAssignment(t1, employee);
            createAssignment(t2, employee);

            mockMvc.perform(get("/api/tasks/summary")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalTasks", is(4)))
                    .andExpect(jsonPath("$.todoTasks", is(1)))
                    .andExpect(jsonPath("$.inProgressTasks", is(1)))
                    .andExpect(jsonPath("$.completedTasks", is(1)))
                    .andExpect(jsonPath("$.cancelledTasks", is(1)))
                    .andExpect(jsonPath("$.lowPriorityTasks", is(1)))
                    .andExpect(jsonPath("$.mediumPriorityTasks", is(1)))
                    .andExpect(jsonPath("$.highPriorityTasks", is(1)))
                    .andExpect(jsonPath("$.criticalPriorityTasks", is(1)))
                    .andExpect(jsonPath("$.assignedTasks", is(2)))
                    .andExpect(jsonPath("$.unassignedTasks", is(2)))
                    .andExpect(jsonPath("$.overdueTasks", is(1)))
                    .andExpect(jsonPath("$.dueSoonTasks", is(1)))
                    .andExpect(jsonPath("$.tasksWithoutDueDate", is(1)))
                    .andExpect(jsonPath("$.totalEstimatedHours", is(25)))
                    .andExpect(jsonPath("$.activeEstimatedHours", is(15)))
                    .andExpect(jsonPath("$.completedEstimatedHours", is(8)))
                    .andExpect(jsonPath("$.completionRate", is(25.0)));
        }

        @Test
        @DisplayName("GET /api/tasks/summary with custom dueSoonDays filters correctly")
        void getTaskSummaryWithCustomDueSoonDays() throws Exception {
            String token = createToken("manager.summary.horizon@example.com", Role.MANAGER);
            LocalDate today = LocalDate.now();

            createTaskEntity("Task Horizon", TaskStatus.TODO, TaskPriority.HIGH, 5, today.plusDays(10));

            // Default dueSoonDays = 7 -> not due soon
            mockMvc.perform(get("/api/tasks/summary")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.dueSoonTasks", is(0)));

            // Custom dueSoonDays = 14 -> due soon
            mockMvc.perform(get("/api/tasks/summary")
                            .header("Authorization", "Bearer " + token)
                            .param("dueSoonDays", "14"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.dueSoonTasks", is(1)));
        }

        @Test
        @DisplayName("GET /api/tasks/summary with negative dueSoonDays returns 400 Bad Request")
        void getTaskSummaryWithNegativeDueSoonDaysReturns400() throws Exception {
            String token = createToken("mgr.summary.neg@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/tasks/summary")
                            .header("Authorization", "Bearer " + token)
                            .param("dueSoonDays", "-1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Due soon days must be non-negative")));
        }
    }
}
