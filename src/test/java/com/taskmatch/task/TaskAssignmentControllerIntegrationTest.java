package com.taskmatch.task;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.user.UserProfileRepository;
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
import org.springframework.transaction.annotation.Transactional;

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
class TaskAssignmentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired(required = false)
    private UserSkillRepository userSkillRepository;

    @Autowired(required = false)
    private UserProfileRepository userProfileRepository;

    @Autowired(required = false)
    private com.taskmatch.project.ProjectMembershipRepository projectMembershipRepository;

    @Autowired(required = false)
    private com.taskmatch.project.ProjectRepository projectRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        if (projectMembershipRepository != null) {
            projectMembershipRepository.deleteAll();
        }
        taskRepository.deleteAll();
        if (projectRepository != null) {
            projectRepository.deleteAll();
        }
        if (userProfileRepository != null) {
            userProfileRepository.deleteAll();
        }
        if (userSkillRepository != null) {
            userSkillRepository.deleteAll();
        }
        userRepository.deleteAll();
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private String createToken(User user) {
        return jwtService.generateToken(user);
    }

    private Task createTask(String title) {
        Task task = new Task(title, "Description for " + title, TaskStatus.TODO, TaskPriority.MEDIUM);
        return taskRepository.saveAndFlush(task);
    }

    private TaskAssignment createAssignment(Task task, User employee) {
        TaskAssignment assignment = new TaskAssignment(task, employee);
        return taskAssignmentRepository.saveAndFlush(assignment);
    }

    @Nested
    @DisplayName("Authentication Tests")
    class AuthenticationTests {

        @Test
        @DisplayName("Unauthenticated POST /api/task-assignments returns 401")
        void unauthenticatedPostReturns401() throws Exception {
            String body = """
                    {
                        "taskId": 1,
                        "employeeId": 1
                    }
                    """;
            mockMvc.perform(post("/api/task-assignments")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/task-assignments/{id} returns 401")
        void unauthenticatedGetByIdReturns401() throws Exception {
            mockMvc.perform(get("/api/task-assignments/1"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/task-assignments/task/{taskId} returns 401")
        void unauthenticatedGetByTaskReturns401() throws Exception {
            mockMvc.perform(get("/api/task-assignments/task/1"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated GET /api/task-assignments/employee/{employeeId} returns 401")
        void unauthenticatedGetByEmployeeReturns401() throws Exception {
            mockMvc.perform(get("/api/task-assignments/employee/1"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Unauthenticated DELETE /api/task-assignments/task/{taskId}/employee/{employeeId} returns 401")
        void unauthenticatedDeleteReturns401() throws Exception {
            mockMvc.perform(delete("/api/task-assignments/task/1/employee/1"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Read Authorization Tests")
    class ReadAuthorizationTests {

        @Test
        @DisplayName("Authorized roles (assigned EMPLOYEE, MANAGER, ADMIN) can GET assignment by ID; others get 403")
        void authorizedRolesCanGetAssignmentById() throws Exception {
            Task task = createTask("Read Task");
            User employee = createUser("emp.reader@example.com", Role.EMPLOYEE);
            TaskAssignment assignment = createAssignment(task, employee);

            for (User caller : java.util.List.of(
                    employee,
                    createUser("caller.manager@example.com", Role.MANAGER),
                    createUser("caller.admin@example.com", Role.ADMIN))) {
                mockMvc.perform(get("/api/task-assignments/" + assignment.getId())
                                .header("Authorization", "Bearer " + createToken(caller)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.id", is(assignment.getId().intValue())))
                        .andExpect(jsonPath("$.taskId", is(task.getId().intValue())))
                        .andExpect(jsonPath("$.employeeId", is(employee.getId().intValue())));
            }

            for (Role unauthorized : java.util.List.of(Role.CANDIDATE, Role.HR, Role.EMPLOYEE)) {
                User caller = createUser("forbid." + unauthorized.name().toLowerCase() + "@example.com", unauthorized);
                mockMvc.perform(get("/api/task-assignments/" + assignment.getId())
                                .header("Authorization", "Bearer " + createToken(caller)))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("Authorized roles can GET assignments by task and employee; Candidate gets 403")
        void authorizedRolesCanGetAssignmentsByTaskAndEmployee() throws Exception {
            Task task = createTask("Shared Task");
            User employee = createUser("emp.shared@example.com", Role.EMPLOYEE);
            createAssignment(task, employee);

            User candidate = createUser("cand.reader@example.com", Role.CANDIDATE);
            String candToken = createToken(candidate);
            mockMvc.perform(get("/api/task-assignments/task/" + task.getId())
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/task-assignments/employee/" + employee.getId())
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            String empToken = createToken(employee);
            mockMvc.perform(get("/api/task-assignments/task/" + task.getId())
                            .header("Authorization", "Bearer " + empToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].taskId", is(task.getId().intValue())));

            mockMvc.perform(get("/api/task-assignments/employee/" + employee.getId())
                            .header("Authorization", "Bearer " + empToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].employeeId", is(employee.getId().intValue())));
        }
    }

    @Nested
    @DisplayName("Create Authorization Tests")
    class CreateAuthorizationTests {

        @Test
        @DisplayName("Manager and Admin can create task assignment (201 Created)")
        void hrAndManagerCanCreateAssignment() throws Exception {
            Task task1 = createTask("Admin Task");
            Task task2 = createTask("Manager Task");
            User employee = createUser("emp.worker@example.com", Role.EMPLOYEE);

            User admin = createUser("admin.creator@example.com", Role.ADMIN);
            String adminBody = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, task1.getId(), employee.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(admin))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(adminBody))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id", notNullValue()))
                    .andExpect(jsonPath("$.taskId", is(task1.getId().intValue())))
                    .andExpect(jsonPath("$.employeeId", is(employee.getId().intValue())));

            User manager = createUser("mgr.creator@example.com", Role.MANAGER);
            String mgrBody = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, task2.getId(), employee.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(manager))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mgrBody))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id", notNullValue()))
                    .andExpect(jsonPath("$.taskId", is(task2.getId().intValue())));
        }

        @Test
        @DisplayName("Candidate, Employee, and HR cannot create task assignment (403 Forbidden)")
        void candidateEmployeeAdminCannotCreateAssignment() throws Exception {
            Task task = createTask("Restricted Task");
            User employee = createUser("emp.assigned@example.com", Role.EMPLOYEE);

            User candidate = createUser("cand.forbid@example.com", Role.CANDIDATE);
            User callingEmployee = createUser("emp.caller@example.com", Role.EMPLOYEE);
            User hr = createUser("hr.forbid@example.com", Role.HR);

            String body = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, task.getId(), employee.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(candidate))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(callingEmployee))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(hr))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Delete Authorization Tests")
    class DeleteAuthorizationTests {

        @Test
        @DisplayName("Manager and Admin can delete task assignment (204 No Content)")
        void hrAndManagerCanDeleteAssignment() throws Exception {
            Task task1 = createTask("Delete Task 1");
            Task task2 = createTask("Delete Task 2");
            User employee = createUser("emp.del@example.com", Role.EMPLOYEE);

            createAssignment(task1, employee);
            createAssignment(task2, employee);

            User admin = createUser("admin.deleter@example.com", Role.ADMIN);
            mockMvc.perform(delete("/api/task-assignments/task/" + task1.getId() + "/employee/" + employee.getId())
                            .header("Authorization", "Bearer " + createToken(admin)))
                    .andExpect(status().isNoContent());

            assertThat(taskAssignmentRepository.findByTaskIdAndEmployeeId(task1.getId(), employee.getId())).isEmpty();

            User manager = createUser("mgr.deleter@example.com", Role.MANAGER);
            mockMvc.perform(delete("/api/task-assignments/task/" + task2.getId() + "/employee/" + employee.getId())
                            .header("Authorization", "Bearer " + createToken(manager)))
                    .andExpect(status().isNoContent());

            assertThat(taskAssignmentRepository.findByTaskIdAndEmployeeId(task2.getId(), employee.getId())).isEmpty();
        }

        @Test
        @DisplayName("Candidate, Employee, and HR cannot delete task assignment (403 Forbidden)")
        void candidateEmployeeAdminCannotDeleteAssignment() throws Exception {
            Task task = createTask("Task Protected");
            User employee = createUser("emp.protected@example.com", Role.EMPLOYEE);
            createAssignment(task, employee);

            User candidate = createUser("cand.delforbid@example.com", Role.CANDIDATE);
            User otherEmployee = createUser("emp.other@example.com", Role.EMPLOYEE);
            User hr = createUser("hr.delforbid@example.com", Role.HR);

            mockMvc.perform(delete("/api/task-assignments/task/" + task.getId() + "/employee/" + employee.getId())
                            .header("Authorization", "Bearer " + createToken(candidate)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(delete("/api/task-assignments/task/" + task.getId() + "/employee/" + employee.getId())
                            .header("Authorization", "Bearer " + createToken(otherEmployee)))
                    .andExpect(status().isForbidden());

            mockMvc.perform(delete("/api/task-assignments/task/" + task.getId() + "/employee/" + employee.getId())
                            .header("Authorization", "Bearer " + createToken(hr)))
                    .andExpect(status().isForbidden());

            assertThat(taskAssignmentRepository.findByTaskIdAndEmployeeId(task.getId(), employee.getId())).isPresent();
        }
    }

    @Nested
    @DisplayName("Functional and Error Handling Tests")
    class FunctionalAndErrorHandlingTests {

        @Test
        @DisplayName("Duplicate assignment returns 409 Conflict")
        void duplicateAssignmentReturns409() throws Exception {
            Task task = createTask("Dupe Task");
            User employee = createUser("emp.dupefunc@example.com", Role.EMPLOYEE);
            createAssignment(task, employee);

            User manager = createUser("mgr.dupe@example.com", Role.MANAGER);
            String body = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, task.getId(), employee.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(manager))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("Assigning non-employee user returns 400 Bad Request")
        void assigningNonEmployeeReturns400() throws Exception {
            Task task = createTask("Non-Employee Task");
            User candidate = createUser("cand.notanemp@example.com", Role.CANDIDATE);

            User manager = createUser("mgr.nonemp@example.com", Role.MANAGER);
            String body = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, task.getId(), candidate.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(manager))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Assigning missing task or missing employee returns 404 Not Found")
        void missingTaskOrEmployeeReturns404() throws Exception {
            Task task = createTask("Valid Task");
            User employee = createUser("emp.exists@example.com", Role.EMPLOYEE);
            User manager = createUser("mgr.missing@example.com", Role.MANAGER);

            // Missing task
            String missingTaskBody = String.format("""
                    {
                        "taskId": 99999,
                        "employeeId": %d
                    }
                    """, employee.getId());
            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(manager))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(missingTaskBody))
                    .andExpect(status().isNotFound());

            // Missing employee
            String missingEmployeeBody = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": 99999
                    }
                    """, task.getId());
            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(manager))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(missingEmployeeBody))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("Invalid request body (null fields) returns 400 Bad Request")
        void invalidRequestBodyReturns400() throws Exception {
            User manager = createUser("mgr.invalid@example.com", Role.MANAGER);

            String bodyNullTask = """
                    {
                        "taskId": null,
                        "employeeId": 1
                    }
                    """;
            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(manager))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(bodyNullTask))
                    .andExpect(status().isBadRequest());

            String bodyNullEmployee = """
                    {
                        "taskId": 1,
                        "employeeId": null
                    }
                    """;
            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(manager))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(bodyNullEmployee))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Unassigning missing assignment returns 404 Not Found")
        void unassigningMissingAssignmentReturns404() throws Exception {
            User manager = createUser("mgr.unassignmissing@example.com", Role.MANAGER);

            mockMvc.perform(delete("/api/task-assignments/task/99999/employee/99999")
                            .header("Authorization", "Bearer " + createToken(manager)))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("GET non-existent assignment ID returns 404 Not Found")
        void getNonExistentAssignmentReturns404() throws Exception {
            User manager = createUser("mgr.getmissing@example.com", Role.MANAGER);

            mockMvc.perform(get("/api/task-assignments/99999")
                            .header("Authorization", "Bearer " + createToken(manager)))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("Stage 6.11 Assignment Query Refinement Integration Tests")
    class AssignmentQueryRefinementIntegrationTests {

        @Test
        @DisplayName("Unauthenticated GET /api/task-assignments returns 401 Unauthorized")
        void unauthenticatedGetAllAssignmentsReturns401() throws Exception {
            mockMvc.perform(get("/api/task-assignments"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("MANAGER and ADMIN can GET /api/task-assignments; CANDIDATE, EMPLOYEE, HR get 403")
        void authenticatedUserCanGetAllAssignments() throws Exception {
            User employee1 = createUser("emp1.q@example.com", Role.EMPLOYEE);
            User employee2 = createUser("emp2.q@example.com", Role.EMPLOYEE);
            Task task1 = createTask("Task Query 1");
            Task task2 = createTask("Task Query 2");

            taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, employee1));
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(task2, employee2));

            User manager = createUser("mgr.q@example.com", Role.MANAGER);
            mockMvc.perform(get("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(manager)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            User candidate = createUser("cand.q@example.com", Role.CANDIDATE);
            mockMvc.perform(get("/api/task-assignments")
                            .header("Authorization", "Bearer " + createToken(candidate)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/task-assignments returns empty list when no assignments exist")
        void getAllAssignmentsReturnsEmptyListWhenNoneExist() throws Exception {
            User manager = createUser("mgr.empty.q@example.com", Role.MANAGER);
            String token = createToken(manager);

            mockMvc.perform(get("/api/task-assignments")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("Unauthenticated GET /api/task-assignments/task/{taskId}/employee/{employeeId} returns 401")
        void unauthenticatedGetByTaskAndEmployeeReturns401() throws Exception {
            mockMvc.perform(get("/api/task-assignments/task/1/employee/1"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Authenticated user can GET assignment by taskId and employeeId")
        void authenticatedUserCanGetAssignmentByTaskAndEmployee() throws Exception {
            User employee = createUser("emp.spec.q@example.com", Role.EMPLOYEE);
            Task task = createTask("Task Spec Query");
            TaskAssignment assignment = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employee));

            User admin = createUser("admin.spec.q@example.com", Role.ADMIN);
            String token = createToken(admin);

            mockMvc.perform(get("/api/task-assignments/task/" + task.getId() + "/employee/" + employee.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(assignment.getId().intValue())))
                    .andExpect(jsonPath("$.taskId", is(task.getId().intValue())))
                    .andExpect(jsonPath("$.taskTitle", is("Task Spec Query")))
                    .andExpect(jsonPath("$.employeeId", is(employee.getId().intValue())))
                    .andExpect(jsonPath("$.assignedAt", notNullValue()))
                    .andExpect(jsonPath("$.updatedAt", notNullValue()))
                    .andExpect(jsonPath("$.password").doesNotExist())
                    .andExpect(jsonPath("$.employee").doesNotExist())
                    .andExpect(jsonPath("$.task").doesNotExist());
        }

        @Test
        @DisplayName("GET assignment by taskId and employeeId returns 404 when not found")
        void getAssignmentByTaskAndEmployeeNotFoundReturns404() throws Exception {
            User employee = createUser("emp.notfound.q@example.com", Role.EMPLOYEE);
            String token = createToken(employee);

            mockMvc.perform(get("/api/task-assignments/task/99999/employee/99999")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Task not found with ID: 99999")));
        }

        @Test
        @DisplayName("MANAGER and ADMIN can access GET /api/task-assignments; CANDIDATE, EMPLOYEE, HR get 403")
        void allRolesCanAccessGetAllAssignments() throws Exception {
            for (Role role : java.util.List.of(Role.MANAGER, Role.ADMIN)) {
                User user = createUser("user." + role.name().toLowerCase() + ".q@example.com", role);
                mockMvc.perform(get("/api/task-assignments")
                                .header("Authorization", "Bearer " + createToken(user)))
                        .andExpect(status().isOk());
            }
            for (Role unauthorized : java.util.List.of(Role.CANDIDATE, Role.EMPLOYEE, Role.HR)) {
                User user = createUser("forbid." + unauthorized.name().toLowerCase() + ".q@example.com", unauthorized);
                mockMvc.perform(get("/api/task-assignments")
                                .header("Authorization", "Bearer " + createToken(user)))
                        .andExpect(status().isForbidden());
            }
        }
    }

    @Nested
    @DisplayName("Stage 7.2 Step 3 Project Task Assignment Integration Tests")
    class Stage72Step3ProjectTaskAssignmentIntegrationTests {

        private User manager;
        private User hr;
        private User memberEmployeeA;
        private User memberEmployeeB;
        private User nonMemberEmployee;
        private com.taskmatch.project.Project projectA;
        private com.taskmatch.project.Project projectB;
        private Task projectATask;
        private Task projectBTask;
        private Task standaloneTask;

        @BeforeEach
        void setUpScenario() {
            manager = createUser("mgr.assign.int@example.com", Role.MANAGER);
            hr = createUser("hr.assign.int@example.com", Role.HR);
            memberEmployeeA = createUser("emp.a.int@example.com", Role.EMPLOYEE);
            memberEmployeeB = createUser("emp.b.int@example.com", Role.EMPLOYEE);
            nonMemberEmployee = createUser("emp.nomem.int@example.com", Role.EMPLOYEE);

            projectA = projectRepository.saveAndFlush(
                    new com.taskmatch.project.Project("Project A", "Desc A", manager, com.taskmatch.project.ProjectStatus.ACTIVE, null, null)
            );
            projectB = projectRepository.saveAndFlush(
                    new com.taskmatch.project.Project("Project B", "Desc B", manager, com.taskmatch.project.ProjectStatus.ACTIVE, null, null)
            );

            projectMembershipRepository.saveAndFlush(
                    new com.taskmatch.project.ProjectMembership(projectA, memberEmployeeA, com.taskmatch.project.ProjectMembershipRole.MEMBER)
            );

            projectMembershipRepository.saveAndFlush(
                    new com.taskmatch.project.ProjectMembership(projectB, memberEmployeeB, com.taskmatch.project.ProjectMembershipRole.MEMBER)
            );

            projectATask = taskRepository.saveAndFlush(
                    new Task("Task in Project A", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, null, projectA)
            );

            projectBTask = taskRepository.saveAndFlush(
                    new Task("Task in Project B", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 8, null, projectB)
            );

            standaloneTask = taskRepository.saveAndFlush(
                    new Task("Standalone Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 5, null)
            );
        }

        @Test
        @DisplayName("1. Assigning project member to project task succeeds with 201 Created")
        void shouldAssignProjectMemberToProjectTask() throws Exception {
            String token = createToken(manager);
            String body = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, projectATask.getId(), memberEmployeeA.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id", notNullValue()))
                    .andExpect(jsonPath("$.taskId", is(projectATask.getId().intValue())))
                    .andExpect(jsonPath("$.employeeId", is(memberEmployeeA.getId().intValue())));

            assertThat(taskAssignmentRepository.existsByTaskIdAndEmployeeId(projectATask.getId(), memberEmployeeA.getId())).isTrue();
        }

        @Test
        @DisplayName("2. Assigning non-member to project task fails with 400 Bad Request")
        void shouldRejectAssigningNonMemberToProjectTask() throws Exception {
            String token = createToken(manager);
            String body = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, projectATask.getId(), nonMemberEmployee.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", notNullValue()));

            assertThat(taskAssignmentRepository.existsByTaskIdAndEmployeeId(projectATask.getId(), nonMemberEmployee.getId())).isFalse();
        }

        @Test
        @DisplayName("3. Cross-project assignment fails: member of Project B cannot be assigned to Project A task")
        void shouldRejectCrossProjectAssignment() throws Exception {
            String token = createToken(manager);
            String body = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, projectATask.getId(), memberEmployeeB.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", notNullValue()));

            assertThat(taskAssignmentRepository.existsByTaskIdAndEmployeeId(projectATask.getId(), memberEmployeeB.getId())).isFalse();
        }

        @Test
        @DisplayName("4. Standalone task assignment remains functional for any employee")
        void shouldAssignAnyEmployeeToStandaloneTask() throws Exception {
            String token = createToken(manager);
            String body = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, standaloneTask.getId(), nonMemberEmployee.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.taskId", is(standaloneTask.getId().intValue())))
                    .andExpect(jsonPath("$.employeeId", is(nonMemberEmployee.getId().intValue())));

            assertThat(taskAssignmentRepository.existsByTaskIdAndEmployeeId(standaloneTask.getId(), nonMemberEmployee.getId())).isTrue();
        }

        @Test
        @DisplayName("5. Unassigning employee from project task does not delete Project membership")
        void unassigningEmployeePreservesProjectMembership() throws Exception {
            taskAssignmentRepository.saveAndFlush(
                    new TaskAssignment(projectATask, memberEmployeeA)
            );

            String token = createToken(manager);
            mockMvc.perform(delete("/api/task-assignments/task/" + projectATask.getId() + "/employee/" + memberEmployeeA.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNoContent());

            assertThat(taskAssignmentRepository.existsByTaskIdAndEmployeeId(projectATask.getId(), memberEmployeeA.getId())).isFalse();
            assertThat(projectMembershipRepository.existsByProjectIdAndEmployeeId(projectA.getId(), memberEmployeeA.getId())).isTrue();
        }

        @Test
        @DisplayName("6. Removing project membership does not delete historical task assignments")
        void removingProjectMembershipPreservesTaskAssignment() {
            TaskAssignment assignment = taskAssignmentRepository.saveAndFlush(
                    new TaskAssignment(projectATask, memberEmployeeA)
            );

            projectMembershipRepository.deleteAll();

            assertThat(taskAssignmentRepository.findById(assignment.getId())).isPresent();
        }

        @Test
        @DisplayName("7. Moving task with assignees to a project where an assignee is NOT a member is rejected")
        void updatingTaskToProjectRejectsIfAssigneeNotMember() throws Exception {
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(standaloneTask, memberEmployeeA));

            String token = createToken(manager);
            String updateBody = String.format("""
                    {
                        "title": "Standalone Moved to Project B",
                        "description": "Attempting invalid move",
                        "status": "TODO",
                        "priority": "HIGH",
                        "estimatedHours": 5,
                        "projectId": %d
                    }
                    """, projectB.getId());

            mockMvc.perform(put("/api/tasks/" + standaloneTask.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateBody))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", notNullValue()));

            Task task = taskRepository.findById(standaloneTask.getId()).orElseThrow();
            assertThat(task.getProject()).isNull();
        }

        @Test
        @DisplayName("8. Moving task with assignees to a project where all assignees ARE members succeeds")
        void updatingTaskToProjectSucceedsIfAllAssigneesAreMembers() throws Exception {
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(standaloneTask, memberEmployeeA));

            String token = createToken(manager);
            String updateBody = String.format("""
                    {
                        "title": "Standalone Moved to Project A",
                        "description": "Valid move",
                        "status": "TODO",
                        "priority": "HIGH",
                        "estimatedHours": 5,
                        "projectId": %d
                    }
                    """, projectA.getId());

            mockMvc.perform(put("/api/tasks/" + standaloneTask.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(projectA.getId().intValue())));

            Task task = taskRepository.findById(standaloneTask.getId()).orElseThrow();
            assertThat(task.getProject()).isNotNull();
            assertThat(task.getProject().getId()).isEqualTo(projectA.getId());
        }

        @Test
        @DisplayName("9. Clearing project for a task with assignees succeeds and preserves assignments")
        void clearingProjectPreservesAssignments() throws Exception {
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(projectATask, memberEmployeeA));

            String token = createToken(manager);
            String updateBody = """
                    {
                        "title": "Detached Task",
                        "description": "Clearing project",
                        "status": "TODO",
                        "priority": "HIGH",
                        "estimatedHours": 10,
                        "projectId": null
                    }
                    """;

            mockMvc.perform(put("/api/tasks/" + projectATask.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", org.hamcrest.Matchers.nullValue()));

            Task task = taskRepository.findById(projectATask.getId()).orElseThrow();
            assertThat(task.getProject()).isNull();
            assertThat(taskAssignmentRepository.existsByTaskIdAndEmployeeId(projectATask.getId(), memberEmployeeA.getId())).isTrue();
        }
    }
}
