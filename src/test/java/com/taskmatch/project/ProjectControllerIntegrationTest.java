package com.taskmatch.project;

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

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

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

    private User managerUser;
    private User managerUser2;
    private User hrUser;
    private User adminUser;
    private User employeeUser;
    private User candidateUser;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        managerUser = createUser("manager.proj@example.com", Role.MANAGER);
        managerUser2 = createUser("manager2.proj@example.com", Role.MANAGER);
        hrUser = createUser("hr.proj@example.com", Role.HR);
        adminUser = createUser("admin.proj@example.com", Role.ADMIN);
        employeeUser = createUser("employee.proj@example.com", Role.EMPLOYEE);
        candidateUser = createUser("candidate.proj@example.com", Role.CANDIDATE);
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private String createToken(User user) {
        return jwtService.generateToken(user);
    }

    private Project createProject(String name, User manager, ProjectStatus status) {
        Project project = new Project(name, "Description for " + name, manager, status, null, null);
        return projectRepository.saveAndFlush(project);
    }

    @Nested
    @DisplayName("POST /api/projects Tests")
    class CreateProjectTests {

        @Test
        @DisplayName("Unauthenticated POST /api/projects returns 401")
        void unauthenticatedPostReturns401() throws Exception {
            String body = """
                    {
                        "name": "Project Alpha",
                        "description": "Desc",
                        "managerId": 1
                    }
                    """;
            mockMvc.perform(post("/api/projects")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE role on POST /api/projects returns 403")
        void candidatePostReturns403() throws Exception {
            String token = createToken(candidateUser);
            String body = String.format("""
                    {
                        "name": "Project Alpha",
                        "description": "Desc",
                        "managerId": %d
                    }
                    """, managerUser.getId());

            mockMvc.perform(post("/api/projects")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("EMPLOYEE role on POST /api/projects returns 403")
        void employeePostReturns403() throws Exception {
            String token = createToken(employeeUser);
            String body = String.format("""
                    {
                        "name": "Project Alpha",
                        "description": "Desc",
                        "managerId": %d
                    }
                    """, managerUser.getId());

            mockMvc.perform(post("/api/projects")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR role on POST /api/projects returns 403")
        void hrPostReturns403() throws Exception {
            String token = createToken(hrUser);
            String body = String.format("""
                    {
                        "name": "HR Initiative",
                        "description": "Talent growth",
                        "managerId": %d
                    }
                    """, hrUser.getId());

            mockMvc.perform(post("/api/projects")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER role on POST /api/projects returns 201")
        void managerPostReturns201() throws Exception {
            String token = createToken(managerUser);
            String body = String.format("""
                    {
                        "name": "Manager Project",
                        "description": "Sprint work",
                        "managerId": %d,
                        "startDate": "2026-11-01",
                        "targetEndDate": "2027-01-31"
                    }
                    """, managerUser.getId());

            mockMvc.perform(post("/api/projects")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.name", is("Manager Project")))
                    .andExpect(jsonPath("$.startDate", is("2026-11-01")))
                    .andExpect(jsonPath("$.targetEndDate", is("2027-01-31")));
        }

        @Test
        @DisplayName("ADMIN role on POST /api/projects returns 201")
        void adminPostReturns201() throws Exception {
            String token = createToken(adminUser);
            String body = String.format("""
                    {
                        "name": "Admin Infrastructure",
                        "description": "Security overhaul",
                        "managerId": %d
                    }
                    """, adminUser.getId());

            mockMvc.perform(post("/api/projects")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.name", is("Admin Infrastructure")));
        }

        @Test
        @DisplayName("Invalid request body (blank name) returns 400")
        void invalidRequestBodyReturns400() throws Exception {
            String token = createToken(managerUser);
            String body = String.format("""
                    {
                        "name": "   ",
                        "managerId": %d
                    }
                    """, managerUser.getId());

            mockMvc.perform(post("/api/projects")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("GET /api/projects Tests")
    class GetProjectsTests {

        @Test
        @DisplayName("Unauthenticated GET /api/projects returns 401")
        void unauthenticatedGetProjectsReturns401() throws Exception {
            mockMvc.perform(get("/api/projects"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE role on GET /api/projects returns 403")
        void candidateGetProjectsReturns403() throws Exception {
            String token = createToken(candidateUser);
            mockMvc.perform(get("/api/projects")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("EMPLOYEE role on GET /api/projects returns 403")
        void employeeGetProjectsReturns403() throws Exception {
            String token = createToken(employeeUser);
            mockMvc.perform(get("/api/projects")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR role on GET /api/projects returns 403")
        void hrGetProjectsReturns403() throws Exception {
            createProject("P1", managerUser, ProjectStatus.PLANNING);
            String token = createToken(hrUser);
            mockMvc.perform(get("/api/projects")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER role on GET /api/projects returns 200")
        void managerGetProjectsReturns200() throws Exception {
            createProject("P1", managerUser, ProjectStatus.PLANNING);
            String token = createToken(managerUser);
            mockMvc.perform(get("/api/projects")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("ADMIN role on GET /api/projects returns 200")
        void adminGetProjectsReturns200() throws Exception {
            createProject("P1", managerUser, ProjectStatus.PLANNING);
            String token = createToken(adminUser);
            mockMvc.perform(get("/api/projects")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("Filter projects by managerId and status returns 200")
        void filterProjectsReturns200() throws Exception {
            Project p1 = createProject("P1", managerUser, ProjectStatus.PLANNING);
            createProject("P2", adminUser, ProjectStatus.ACTIVE);

            String managerToken = createToken(managerUser);
            String adminTokenStr = createToken(adminUser);

            // Manager queries with their own managerId
            mockMvc.perform(get("/api/projects?managerId=" + managerUser.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(p1.getId().intValue())));

            // Manager queries status ACTIVE: manager has no active projects, so receives 0
            mockMvc.perform(get("/api/projects?status=ACTIVE")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));

            // Admin queries status ACTIVE: receives P2
            mockMvc.perform(get("/api/projects?status=ACTIVE")
                            .header("Authorization", "Bearer " + adminTokenStr))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].name", is("P2")));
        }

        @Test
        @DisplayName("Manager project listing is strictly scoped to own projects and cross-manager queries are rejected (403)")
        void managerRoleScopedToOwnProjects_isolationVerified() throws Exception {
            Project projAlpha = createProject("Project Alpha", managerUser, ProjectStatus.ACTIVE);
            Project projBeta = createProject("Project Beta", managerUser2, ProjectStatus.ACTIVE);

            String token1 = createToken(managerUser);
            String token2 = createToken(managerUser2);
            String tokenAdmin = createToken(adminUser);

            // 1. Manager 1 receives only Manager 1's projects
            mockMvc.perform(get("/api/projects")
                            .header("Authorization", "Bearer " + token1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(projAlpha.getId().intValue())))
                    .andExpect(jsonPath("$[0].name", is("Project Alpha")));

            // 2. Manager 2 receives only Manager 2's projects
            mockMvc.perform(get("/api/projects")
                            .header("Authorization", "Bearer " + token2))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(projBeta.getId().intValue())))
                    .andExpect(jsonPath("$[0].name", is("Project Beta")));

            // 3. Manager 1 cannot obtain Manager 2's projects by supplying Manager 2's ID -> 403 Forbidden
            mockMvc.perform(get("/api/projects?managerId=" + managerUser2.getId())
                            .header("Authorization", "Bearer " + token1))
                    .andExpect(status().isForbidden());

            // 4. Manager 2 cannot obtain Manager 1's projects by supplying Manager 1's ID -> 403 Forbidden
            mockMvc.perform(get("/api/projects?managerId=" + managerUser.getId())
                            .header("Authorization", "Bearer " + token2))
                    .andExpect(status().isForbidden());

            // 5. Admin can retrieve all projects
            mockMvc.perform(get("/api/projects")
                            .header("Authorization", "Bearer " + tokenAdmin))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            // 6. Admin can filter by managerId
            mockMvc.perform(get("/api/projects?managerId=" + managerUser.getId())
                            .header("Authorization", "Bearer " + tokenAdmin))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(projAlpha.getId().intValue())));

            // 7. Admin can filter by status
            mockMvc.perform(get("/api/projects?status=ACTIVE")
                            .header("Authorization", "Bearer " + tokenAdmin))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            // 8. Manager status filtering applies within own scoped projects
            mockMvc.perform(get("/api/projects?status=PLANNING")
                            .header("Authorization", "Bearer " + token1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));

            mockMvc.perform(get("/api/projects?status=ACTIVE")
                            .header("Authorization", "Bearer " + token1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(projAlpha.getId().intValue())));
        }
    }

    @Nested
    @DisplayName("GET /api/projects/{id} Tests")
    class GetProjectByIdTests {

        @Test
        @DisplayName("Unauthenticated GET /api/projects/{id} returns 401")
        void unauthenticatedGetByIdReturns401() throws Exception {
            mockMvc.perform(get("/api/projects/1"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Authorized roles (enrolled EMPLOYEE, owning MANAGER, ADMIN) can GET /api/projects/{id}, unauthorized roles get 403")
        void authorizedRolesCanGetByIdAndUnauthorizedRejected() throws Exception {
            Project project = createProject("Target Project", managerUser, ProjectStatus.ACTIVE);
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project, employeeUser, ProjectMembershipRole.MEMBER));

            for (User user : List.of(employeeUser, managerUser, adminUser)) {
                String token = createToken(user);
                mockMvc.perform(get("/api/projects/" + project.getId())
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.id", is(project.getId().intValue())))
                        .andExpect(jsonPath("$.name", is("Target Project")));
            }

            for (User unauthorized : List.of(candidateUser, hrUser, managerUser2)) {
                String token = createToken(unauthorized);
                mockMvc.perform(get("/api/projects/" + project.getId())
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("Nonexistent project GET /api/projects/{id} returns 404")
        void nonexistentProjectReturns404() throws Exception {
            String token = createToken(managerUser);
            mockMvc.perform(get("/api/projects/99999")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("GET /api/projects/my Tests")
    class GetMyProjectsTests {

        @Test
        @DisplayName("Unauthenticated GET /api/projects/my returns 401")
        void unauthenticatedGetMyReturns401() throws Exception {
            mockMvc.perform(get("/api/projects/my"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE role on GET /api/projects/my returns 403")
        void candidateGetMyReturns403() throws Exception {
            String token = createToken(candidateUser);
            mockMvc.perform(get("/api/projects/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR, MANAGER, and ADMIN roles on GET /api/projects/my return 403")
        void nonEmployeeRolesGetMyReturn403() throws Exception {
            for (User user : List.of(hrUser, managerUser, adminUser)) {
                String token = createToken(user);
                mockMvc.perform(get("/api/projects/my")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isForbidden());
            }
        }

        @Test
        @DisplayName("EMPLOYEE role on GET /api/projects/my returns 200 with enrolled projects")
        void employeeGetMyReturnsEnrolledProjects() throws Exception {
            Project p1 = createProject("Project 1", managerUser, ProjectStatus.ACTIVE);
            Project p2 = createProject("Project 2", managerUser, ProjectStatus.ACTIVE);

            ProjectMembership membership = new ProjectMembership(p1, employeeUser, ProjectMembershipRole.LEAD);
            projectMembershipRepository.saveAndFlush(membership);

            String token = createToken(employeeUser);
            mockMvc.perform(get("/api/projects/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].projectId", is(p1.getId().intValue())))
                    .andExpect(jsonPath("$[0].membershipRole", is("LEAD")));
        }
    }

    @Nested
    @DisplayName("PUT /api/projects/{id} Tests")
    class UpdateProjectTests {

        @Test
        @DisplayName("Unauthenticated PUT /api/projects/{id} returns 401")
        void unauthenticatedPutReturns401() throws Exception {
            mockMvc.perform(put("/api/projects/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR on PUT /api/projects/{id} return 403")
        void nonManagerOrAdminPutReturn403() throws Exception {
            Project project = createProject("P1", managerUser, ProjectStatus.PLANNING);
            String body = String.format("""
                    {
                        "name": "Updated",
                        "managerId": %d
                    }
                    """, managerUser.getId());

            String candToken = createToken(candidateUser);
            mockMvc.perform(put("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + candToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            String empToken = createToken(employeeUser);
            mockMvc.perform(put("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + empToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            String hrToken = createToken(hrUser);
            mockMvc.perform(put("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER and ADMIN on PUT /api/projects/{id} return 200")
        void managerAndAdminPutReturn200() throws Exception {
            Project project = createProject("P1", managerUser, ProjectStatus.PLANNING);
            String token = createToken(managerUser);
            String body = String.format("""
                    {
                        "name": "Updated Title",
                        "description": "Updated Description",
                        "managerId": %d
                    }
                    """, hrUser.getId());

            mockMvc.perform(put("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name", is("Updated Title")))
                    .andExpect(jsonPath("$.managerId", is(hrUser.getId().intValue())));
        }

        @Test
        @DisplayName("PUT /api/projects/{id} with invalid request returns 400")
        void putInvalidRequestReturns400() throws Exception {
            Project project = createProject("P1", managerUser, ProjectStatus.PLANNING);
            String token = createToken(managerUser);
            String body = """
                    {
                        "name": "   ",
                        "managerId": null
                    }
                    """;

            mockMvc.perform(put("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("PUT /api/projects/{id} on nonexistent project returns 404")
        void putNonexistentProjectReturns404() throws Exception {
            String token = createToken(managerUser);
            String body = String.format("""
                    {
                        "name": "Updated",
                        "managerId": %d
                    }
                    """, managerUser.getId());

            mockMvc.perform(put("/api/projects/99999")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("PUT /api/projects/{id} on COMPLETED project returns 409 Conflict")
        void putCompletedProjectReturns409() throws Exception {
            Project project = createProject("Completed Project", managerUser, ProjectStatus.COMPLETED);
            String token = createToken(managerUser);
            String body = String.format("""
                    {
                        "name": "Updated",
                        "managerId": %d
                    }
                    """, managerUser.getId());

            mockMvc.perform(put("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    @DisplayName("PUT /api/projects/{id}/status Tests")
    class UpdateProjectStatusTests {

        @Test
        @DisplayName("Unauthenticated PUT /api/projects/{id}/status returns 401")
        void unauthenticatedPutStatusReturns401() throws Exception {
            mockMvc.perform(put("/api/projects/1/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"ACTIVE\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR on PUT /api/projects/{id}/status return 403")
        void nonManagerOrAdminPutStatusReturn403() throws Exception {
            Project project = createProject("P1", managerUser, ProjectStatus.PLANNING);
            String body = "{\"status\":\"ACTIVE\"}";

            String candToken = createToken(candidateUser);
            mockMvc.perform(put("/api/projects/" + project.getId() + "/status")
                            .header("Authorization", "Bearer " + candToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            String empToken = createToken(employeeUser);
            mockMvc.perform(put("/api/projects/" + project.getId() + "/status")
                            .header("Authorization", "Bearer " + empToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            String hrToken = createToken(hrUser);
            mockMvc.perform(put("/api/projects/" + project.getId() + "/status")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER and ADMIN on valid status transition return 200")
        void managerValidStatusTransitionReturns200() throws Exception {
            Project project = createProject("P1", managerUser, ProjectStatus.PLANNING);
            String token = createToken(managerUser);

            mockMvc.perform(put("/api/projects/" + project.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"ACTIVE\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("ACTIVE")));
        }

        @Test
        @DisplayName("Invalid status transition returns 409 Conflict")
        void invalidStatusTransitionReturns409() throws Exception {
            Project project = createProject("P1", managerUser, ProjectStatus.PLANNING);
            String token = createToken(managerUser);

            mockMvc.perform(put("/api/projects/" + project.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"ON_HOLD\"}"))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("Nonexistent project on PUT status returns 404")
        void nonexistentProjectPutStatusReturns404() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(put("/api/projects/99999/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"ACTIVE\"}"))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("DELETE /api/projects/{id} Tests")
    class DeleteProjectTests {

        @Test
        @DisplayName("Unauthenticated DELETE /api/projects/{id} returns 401")
        void unauthenticatedDeleteReturns401() throws Exception {
            mockMvc.perform(delete("/api/projects/1"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE, EMPLOYEE, and HR on DELETE /api/projects/{id} return 403")
        void nonManagerOrAdminDeleteReturn403() throws Exception {
            Project project = createProject("P1", managerUser, ProjectStatus.PLANNING);

            String candToken = createToken(candidateUser);
            mockMvc.perform(delete("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            String empToken = createToken(employeeUser);
            mockMvc.perform(delete("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + empToken))
                    .andExpect(status().isForbidden());

            String hrToken = createToken(hrUser);
            mockMvc.perform(delete("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER and ADMIN on DELETE /api/projects/{id} return 204")
        void managerDeleteReturns204() throws Exception {
            Project project = createProject("Open Project", managerUser, ProjectStatus.ACTIVE);
            String token = createToken(managerUser);

            mockMvc.perform(delete("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("DELETE /api/projects/{id} on nonexistent project returns 404")
        void deleteNonexistentReturns404() throws Exception {
            String token = createToken(managerUser);
            mockMvc.perform(delete("/api/projects/99999")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("DELETE /api/projects/{id} on COMPLETED project returns 409 Conflict")
        void deleteCompletedReturns409() throws Exception {
            Project project = createProject("Closed Project", managerUser, ProjectStatus.COMPLETED);
            String token = createToken(managerUser);

            mockMvc.perform(delete("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("DELETE /api/projects/{id} on project with tasks returns 409 Conflict and preserves tasks/memberships")
        void deleteProjectWithTasksReturns409AndPreservesData() throws Exception {
            Project project = createProject("Project with Tasks", managerUser, ProjectStatus.ACTIVE);
            ProjectMembership pm = projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(project, employeeUser, ProjectMembershipRole.MEMBER)
            );
            Task task = taskRepository.saveAndFlush(
                    new Task("Proj Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, null, project)
            );

            String token = createToken(managerUser);

            mockMvc.perform(delete("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error", is("Cannot delete project with associated tasks")));

            assertThat(projectRepository.findById(project.getId())).isPresent();
            assertThat(taskRepository.findById(task.getId())).isPresent();
            assertThat(projectMembershipRepository.findById(pm.getId())).isPresent();
        }

        @Test
        @DisplayName("DELETE /api/projects/{id} on project with assigned tasks returns 409 Conflict and preserves assignments")
        void deleteProjectWithAssignedTasksReturns409AndPreservesAssignments() throws Exception {
            Project project = createProject("Project with Assigned Tasks", managerUser, ProjectStatus.ACTIVE);
            ProjectMembership pm = projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(project, employeeUser, ProjectMembershipRole.MEMBER)
            );
            Task task = taskRepository.saveAndFlush(
                    new Task("Assigned Proj Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.CRITICAL, 8, null, project)
            );
            TaskAssignment assignment = taskAssignmentRepository.saveAndFlush(
                    new TaskAssignment(task, employeeUser)
            );

            String token = createToken(managerUser);

            mockMvc.perform(delete("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error", is("Cannot delete project with associated tasks")));

            assertThat(projectRepository.findById(project.getId())).isPresent();
            assertThat(taskRepository.findById(task.getId())).isPresent();
            assertThat(taskAssignmentRepository.findById(assignment.getId())).isPresent();
            assertThat(projectMembershipRepository.findById(pm.getId())).isPresent();
        }

        @Test
        @DisplayName("DELETE /api/projects/{id} succeeds for project without tasks and leaves standalone tasks independent")
        void deleteProjectWithoutTasksLeavesStandaloneTasksIndependent() throws Exception {
            Task standaloneTask = taskRepository.saveAndFlush(
                    new Task("Standalone Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 4, null, null)
            );
            Project project = createProject("Empty Project", managerUser, ProjectStatus.PLANNING);

            String token = createToken(managerUser);

            mockMvc.perform(delete("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNoContent());

            assertThat(projectRepository.findById(project.getId())).isEmpty();
            assertThat(taskRepository.findById(standaloneTask.getId())).isPresent();
            assertThat(taskRepository.findById(standaloneTask.getId()).get().getProject()).isNull();
        }
    }

    @Nested
    @DisplayName("GET /api/projects/managed/summary")
    class GetManagedSummary {

        @Test
        @DisplayName("Returns 200 with accurate aggregates scoped to authenticated manager")
        void returnsAggregatesScopedToManager() throws Exception {
            Project proj1 = createProject("Proj 1", managerUser, ProjectStatus.ACTIVE);
            Project proj2 = createProject("Proj 2", managerUser, ProjectStatus.PLANNING);

            // Project for another manager
            User otherManager = createUser("other.mgr@example.com", Role.MANAGER);
            Project otherProj = createProject("Other Proj", otherManager, ProjectStatus.ACTIVE);

            // Tasks for managerUser's projects
            Task t1 = new Task("Task 1", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 8, null, proj1);
            Task t2 = new Task("Task 2", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 16, null, proj1);
            Task t3 = new Task("Task 3", "Desc", TaskStatus.COMPLETED, TaskPriority.LOW, 4, null, proj2);
            taskRepository.saveAllAndFlush(List.of(t1, t2, t3));

            // Task for other manager
            Task otherTask = new Task("Other Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, null, otherProj);
            taskRepository.saveAndFlush(otherTask);

            // Enroll employee in managerUser's proj1
            projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(proj1, employeeUser, ProjectMembershipRole.MEMBER)
            );

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/managed/summary")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalProjects", is(2)))
                    .andExpect(jsonPath("$.activeProjects", is(1)))
                    .andExpect(jsonPath("$.totalTasks", is(3)))
                    .andExpect(jsonPath("$.openTasks", is(2)))
                    .andExpect(jsonPath("$.completedTasks", is(1)))
                    .andExpect(jsonPath("$.totalMembers", is(1)));
        }

        @Test
        @DisplayName("Returns 200 with all zeros when manager has no managed projects")
        void returnsZerosWhenNoProjectsManaged() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/managed/summary")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalProjects", is(0)))
                    .andExpect(jsonPath("$.activeProjects", is(0)))
                    .andExpect(jsonPath("$.totalTasks", is(0)))
                    .andExpect(jsonPath("$.openTasks", is(0)))
                    .andExpect(jsonPath("$.completedTasks", is(0)))
                    .andExpect(jsonPath("$.totalMembers", is(0)));
        }

        @Test
        @DisplayName("Returns 401 when request is unauthenticated")
        void returns401WhenUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/projects/managed/summary"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Returns 403 when authenticated as CANDIDATE or EMPLOYEE")
        void returns403WhenUnauthorizedRole() throws Exception {
            String candidateToken = createToken(candidateUser);
            mockMvc.perform(get("/api/projects/managed/summary")
                            .header("Authorization", "Bearer " + candidateToken))
                    .andExpect(status().isForbidden());

            String employeeToken = createToken(employeeUser);
            mockMvc.perform(get("/api/projects/managed/summary")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());
        }
    }
}
