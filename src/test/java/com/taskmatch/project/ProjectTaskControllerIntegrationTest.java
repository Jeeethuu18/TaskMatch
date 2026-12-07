package com.taskmatch.project;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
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

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectTaskControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User managerUser;
    private User hrUser;
    private User adminUser;
    private User employeeUser;
    private User candidateUser;

    private Project alphaProject;
    private Project betaProject;

    @BeforeEach
    void setUp() {
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        managerUser = createUser("manager.ptc@example.com", Role.MANAGER);
        hrUser = createUser("hr.ptc@example.com", Role.HR);
        adminUser = createUser("admin.ptc@example.com", Role.ADMIN);
        employeeUser = createUser("employee.ptc@example.com", Role.EMPLOYEE);
        candidateUser = createUser("candidate.ptc@example.com", Role.CANDIDATE);

        alphaProject = projectRepository.saveAndFlush(
                new Project("Alpha Project", "Alpha Description", managerUser, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(3))
        );
        betaProject = projectRepository.saveAndFlush(
                new Project("Beta Project", "Beta Description", managerUser, ProjectStatus.PLANNING, LocalDate.now(), LocalDate.now().plusMonths(6))
        );
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private String createToken(User user) {
        return jwtService.generateToken(user);
    }

    @Nested
    @DisplayName("POST /api/projects/{projectId}/tasks - Project-Scoped Task Creation")
    class CreateProjectTaskTests {

        @Test
        @DisplayName("1. POST project task with valid Project returns 201 Created and associates project")
        void shouldCreateProjectTaskSuccessfully() throws Exception {
            String token = createToken(managerUser);
            String body = """
                    {
                        "title": "Alpha Setup Pipeline",
                        "description": "Configure CI/CD pipeline for Alpha",
                        "status": "TODO",
                        "priority": "HIGH",
                        "estimatedHours": 16,
                        "dueDate": "2026-11-15"
                    }
                    """;

            mockMvc.perform(post("/api/projects/" + alphaProject.getId() + "/tasks")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id", notNullValue()))
                    .andExpect(jsonPath("$.title", is("Alpha Setup Pipeline")))
                    .andExpect(jsonPath("$.description", is("Configure CI/CD pipeline for Alpha")))
                    .andExpect(jsonPath("$.status", is("TODO")))
                    .andExpect(jsonPath("$.priority", is("HIGH")))
                    .andExpect(jsonPath("$.estimatedHours", is(16)))
                    .andExpect(jsonPath("$.dueDate", is("2026-11-15")))
                    .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$.projectName", is("Alpha Project")));

            List<Task> tasks = taskRepository.findByProjectId(alphaProject.getId());
            assertThat(tasks).hasSize(1);
            assertThat(tasks.get(0).getTitle()).isEqualTo("Alpha Setup Pipeline");
            assertThat(tasks.get(0).getProject().getId()).isEqualTo(alphaProject.getId());
        }

        @Test
        @DisplayName("2. POST project task with nonexistent Project returns 404 Not Found")
        void shouldReturn404WhenProjectDoesNotExist() throws Exception {
            String token = createToken(managerUser);
            String body = """
                    {
                        "title": "Orphan Task",
                        "description": "Task for missing project",
                        "status": "TODO",
                        "priority": "MEDIUM",
                        "estimatedHours": 8
                    }
                    """;

            mockMvc.perform(post("/api/projects/99999/tasks")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", notNullValue()));
        }

        @Test
        @DisplayName("3. POST project task with invalid Task data returns 400 Bad Request")
        void shouldRejectInvalidTaskData() throws Exception {
            String token = createToken(managerUser);

            // Blank title
            String blankTitleBody = """
                    {
                        "title": "   ",
                        "status": "TODO",
                        "priority": "HIGH"
                    }
                    """;
            mockMvc.perform(post("/api/projects/" + alphaProject.getId() + "/tasks")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(blankTitleBody))
                    .andExpect(status().isBadRequest());

            // Null status
            String nullStatusBody = """
                    {
                        "title": "Valid Title",
                        "priority": "HIGH"
                    }
                    """;
            mockMvc.perform(post("/api/projects/" + alphaProject.getId() + "/tasks")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(nullStatusBody))
                    .andExpect(status().isBadRequest());

            // Negative estimated hours
            String negativeHoursBody = """
                    {
                        "title": "Valid Title",
                        "status": "TODO",
                        "priority": "LOW",
                        "estimatedHours": -5
                    }
                    """;
            mockMvc.perform(post("/api/projects/" + alphaProject.getId() + "/tasks")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(negativeHoursBody))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("4. MANAGER and ADMIN roles can create project tasks (201 Created)")
        void authorizedRolesCanCreateProjectTasks() throws Exception {
            for (User authorizedUser : List.of(managerUser, adminUser)) {
                String token = createToken(authorizedUser);
                String body = String.format("""
                        {
                            "title": "Task by %s",
                            "status": "TODO",
                            "priority": "MEDIUM",
                            "estimatedHours": 10
                        }
                        """, authorizedUser.getRole());

                mockMvc.perform(post("/api/projects/" + alphaProject.getId() + "/tasks")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())));
            }
        }

        @Test
        @DisplayName("5. HR, EMPLOYEE, and CANDIDATE roles receive 403 Forbidden on POST project task")
        void unauthorizedRolesReceiveForbiddenOnPost() throws Exception {
            String body = """
                    {
                        "title": "Forbidden Task",
                        "status": "TODO",
                        "priority": "HIGH"
                    }
                    """;

            for (User forbiddenUser : List.of(hrUser, employeeUser, candidateUser)) {
                String token = createToken(forbiddenUser);
                mockMvc.perform(post("/api/projects/" + alphaProject.getId() + "/tasks")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("6. Unauthenticated request to POST project task returns 401 Unauthorized")
        void unauthenticatedPostReturns401() throws Exception {
            String body = """
                    {
                        "title": "Unauth Task",
                        "status": "TODO",
                        "priority": "LOW"
                    }
                    """;

            mockMvc.perform(post("/api/projects/" + alphaProject.getId() + "/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("7. Path projectId takes precedence over body projectId")
        void pathProjectIdTakesPrecedence() throws Exception {
            String token = createToken(managerUser);
            // Body specifies betaProject ID, but path specifies alphaProject ID
            String body = String.format("""
                    {
                        "title": "Precedence Task",
                        "status": "TODO",
                        "priority": "HIGH",
                        "projectId": %d
                    }
                    """, betaProject.getId());

            mockMvc.perform(post("/api/projects/" + alphaProject.getId() + "/tasks")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$.projectName", is("Alpha Project")));
        }
    }

    @Nested
    @DisplayName("GET /api/projects/{projectId}/tasks - Project-Scoped Task Listing & Filtering")
    class GetProjectTasksTests {

        private Task alphaTask1;
        private Task alphaTask2;
        private Task betaTask1;
        private Task standaloneTask;

        @BeforeEach
        void createSampleTasks() {
            projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(alphaProject, employeeUser, ProjectMembershipRole.MEMBER)
            );
            alphaTask1 = taskRepository.saveAndFlush(
                    new Task("Alpha Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.HIGH, 8, LocalDate.now().plusDays(5), alphaProject)
            );
            alphaTask2 = taskRepository.saveAndFlush(
                    new Task("Alpha Task 2", "Desc 2", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 12, LocalDate.now().plusDays(10), alphaProject)
            );
            betaTask1 = taskRepository.saveAndFlush(
                    new Task("Beta Task 1", "Desc Beta", TaskStatus.TODO, TaskPriority.LOW, 4, LocalDate.now().plusDays(2), betaProject)
            );
            standaloneTask = taskRepository.saveAndFlush(
                    new Task("Standalone Task", "Desc Solo", TaskStatus.TODO, TaskPriority.HIGH, 6, LocalDate.now().plusDays(3))
            );
        }

        @Test
        @DisplayName("8. GET project tasks returns 200 OK with only tasks belonging to requested project")
        void shouldReturnOnlyTasksBelongingToRequestedProject() throws Exception {
            String token = createToken(employeeUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/tasks")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$[0].projectName", is("Alpha Project")))
                    .andExpect(jsonPath("$[1].projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$[1].projectName", is("Alpha Project")));
        }

        @Test
        @DisplayName("9. GET project tasks excludes standalone tasks and tasks belonging to other projects")
        void shouldExcludeOtherProjectTasksAndStandaloneTasks() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + betaProject.getId() + "/tasks")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(betaTask1.getId().intValue())))
                    .andExpect(jsonPath("$[0].title", is("Beta Task 1")))
                    .andExpect(jsonPath("$[0].projectId", is(betaProject.getId().intValue())))
                    .andExpect(jsonPath("$[0].projectName", is("Beta Project")));
        }

        @Test
        @DisplayName("10. GET project tasks for nonexistent Project returns 404 Not Found")
        void shouldReturn404WhenGettingTasksForNonexistentProject() throws Exception {
            String token = createToken(employeeUser);

            mockMvc.perform(get("/api/projects/99999/tasks")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", notNullValue()));
        }

        @Test
        @DisplayName("11. GET project tasks with valid status filter returns only matching tasks")
        void shouldFilterProjectTasksByStatus() throws Exception {
            String token = createToken(employeeUser);

            // Filter status=TODO -> matches alphaTask1
            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/tasks?status=TODO")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(alphaTask1.getId().intValue())))
                    .andExpect(jsonPath("$[0].status", is("TODO")))
                    .andExpect(jsonPath("$[0].projectName", is("Alpha Project")));

            // Filter status=IN_PROGRESS -> matches alphaTask2
            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/tasks?status=IN_PROGRESS")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(alphaTask2.getId().intValue())))
                    .andExpect(jsonPath("$[0].status", is("IN_PROGRESS")));

            // Filter status=COMPLETED -> 0 matching tasks
            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/tasks?status=COMPLETED")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("12. GET project tasks with invalid status returns 400 Bad Request")
        void shouldReturn400ForInvalidStatusFilter() throws Exception {
            String token = createToken(employeeUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/tasks?status=INVALID_STATUS")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", notNullValue()));
        }

        @Test
        @DisplayName("13. Unauthenticated request to GET project tasks returns 401 Unauthorized")
        void unauthenticatedGetReturns401() throws Exception {
            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/tasks"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("14. Enrolled EMPLOYEE, owning MANAGER, and ADMIN can GET project tasks (200 OK), others get 403")
        void authorizedRolesCanGetProjectTasks() throws Exception {
            for (User user : List.of(employeeUser, managerUser, adminUser)) {
                String token = createToken(user);
                mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/tasks")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$", hasSize(2)));
            }
            for (User unauthorized : List.of(candidateUser, hrUser)) {
                String token = createToken(unauthorized);
                mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/tasks")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }
    }

    @Nested
    @DisplayName("Backward Compatibility & Existing Task APIs Integration")
    class BackwardCompatibilityTests {

        @Test
        @DisplayName("15. Existing POST /api/tasks creates standalone task when projectId is omitted")
        void shouldCreateStandaloneTaskViaGenericTaskEndpoint() throws Exception {
            String token = createToken(managerUser);
            String body = """
                    {
                        "title": "Standalone Task via Generic API",
                        "description": "No project assigned",
                        "status": "TODO",
                        "priority": "HIGH",
                        "estimatedHours": 20
                    }
                    """;

            mockMvc.perform(post("/api/tasks")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id", notNullValue()))
                    .andExpect(jsonPath("$.title", is("Standalone Task via Generic API")))
                    .andExpect(jsonPath("$.projectId", nullValue()))
                    .andExpect(jsonPath("$.projectName", nullValue()));
        }

        @Test
        @DisplayName("16. Existing POST /api/tasks can associate project if projectId is supplied in body")
        void shouldCreateProjectTaskViaGenericTaskEndpointWhenProjectIdSupplied() throws Exception {
            String mgrToken = createToken(managerUser);
            String body = String.format("""
                    {
                        "title": "Project Task via Generic API",
                        "description": "Project ID in body",
                        "status": "TODO",
                        "priority": "HIGH",
                        "estimatedHours": 10,
                        "projectId": %d
                    }
                    """, alphaProject.getId());

            mockMvc.perform(post("/api/tasks")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$.projectName", is("Alpha Project")));
        }

        @Test
        @DisplayName("17. Existing PUT /api/tasks/{id} can assign project to standalone task")
        void shouldAssignProjectToStandaloneTaskViaUpdate() throws Exception {
            Task standalone = taskRepository.saveAndFlush(
                    new Task("Solo Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 5, null)
            );
            assertThat(standalone.getProject()).isNull();

            String mgrToken = createToken(managerUser);
            String updateBody = String.format("""
                    {
                        "title": "Solo Task Attached",
                        "description": "Now attached to project",
                        "status": "IN_PROGRESS",
                        "priority": "MEDIUM",
                        "estimatedHours": 5,
                        "projectId": %d
                    }
                    """, alphaProject.getId());

            mockMvc.perform(put("/api/tasks/" + standalone.getId())
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(standalone.getId().intValue())))
                    .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$.projectName", is("Alpha Project")));

            Task updated = taskRepository.findById(standalone.getId()).orElseThrow();
            assertThat(updated.getProject()).isNotNull();
            assertThat(updated.getProject().getId()).isEqualTo(alphaProject.getId());
        }

        @Test
        @DisplayName("18. Existing PUT /api/tasks/{id} can clear project association")
        void shouldClearProjectAssociationViaUpdate() throws Exception {
            Task projectTask = taskRepository.saveAndFlush(
                    new Task("Attached Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 5, null, alphaProject)
            );
            assertThat(projectTask.getProject()).isNotNull();

            String mgrToken = createToken(managerUser);
            String updateBody = """
                    {
                        "title": "Attached Task Detached",
                        "description": "Cleared project",
                        "status": "TODO",
                        "priority": "LOW",
                        "estimatedHours": 5,
                        "projectId": null
                    }
                    """;

            mockMvc.perform(put("/api/tasks/" + projectTask.getId())
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", nullValue()))
                    .andExpect(jsonPath("$.projectName", nullValue()));

            Task updated = taskRepository.findById(projectTask.getId()).orElseThrow();
            assertThat(updated.getProject()).isNull();
        }

        @Test
        @DisplayName("19. Generic GET /api/tasks returns manager-accessible tasks (both project and standalone)")
        void genericGetTasksReturnsAllTasks() throws Exception {
            taskRepository.saveAndFlush(new Task("Alpha Task", "D", TaskStatus.TODO, TaskPriority.LOW, 2, null, alphaProject));
            taskRepository.saveAndFlush(new Task("Beta Task", "D", TaskStatus.TODO, TaskPriority.LOW, 2, null, betaProject));
            taskRepository.saveAndFlush(new Task("Solo Task", "D", TaskStatus.TODO, TaskPriority.LOW, 2, null));

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/tasks")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3)));
        }
    }
}
