package com.taskmatch.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Stage 12.9.1 security regression suite verifying object-level ownership (IDOR prevention),
 * cross-manager and cross-employee boundaries, JSON error-handler escaping, HTTP security
 * headers, and query-sort allowlisting.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityAuditIdorAndValidationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private User managerA;
    private User managerB;
    private User employeeEnrolled;
    private User employeeUnrelated;
    private User hrUser;
    private User candidateUser;
    private User adminUser;

    private Project projectA;
    private Project projectB;
    private ProjectMembership membershipA;
    private Task taskA;
    private Task taskB;
    private Skill skill;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        managerA = createUser("mgr.a.audit@taskmatch.com", Role.MANAGER);
        managerB = createUser("mgr.b.audit@taskmatch.com", Role.MANAGER);
        employeeEnrolled = createUser("emp.enrolled.audit@taskmatch.com", Role.EMPLOYEE);
        employeeUnrelated = createUser("emp.other.audit@taskmatch.com", Role.EMPLOYEE);
        hrUser = createUser("hr.audit@taskmatch.com", Role.HR);
        candidateUser = createUser("cand.audit@taskmatch.com", Role.CANDIDATE);
        adminUser = createUser("admin.audit@taskmatch.com", Role.ADMIN);

        projectA = projectRepository.saveAndFlush(
                new Project("Confidential Alpha", "Alpha Desc", managerA, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(2))
        );
        projectB = projectRepository.saveAndFlush(
                new Project("Confidential Beta", "Beta Desc", managerB, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(2))
        );
        membershipA = projectMembershipRepository.saveAndFlush(
                new ProjectMembership(projectA, employeeEnrolled, ProjectMembershipRole.MEMBER)
        );
        taskA = taskRepository.saveAndFlush(
                new Task("Alpha Task", "Alpha Task Desc", TaskStatus.TODO, TaskPriority.HIGH, 8, LocalDate.now().plusDays(5), projectA)
        );
        taskB = taskRepository.saveAndFlush(
                new Task("Beta Task", "Beta Task Desc", TaskStatus.TODO, TaskPriority.LOW, 4, LocalDate.now().plusDays(10), projectB)
        );
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(taskA, employeeEnrolled));
        skill = skillRepository.findByNameIgnoreCase("Java")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("Java")));
    }

    private User createUser(String email, Role role) {
        return userRepository.saveAndFlush(new User(email, passwordEncoder.encode("Password123!"), role));
    }

    @Test
    @DisplayName("Cross-manager IDOR blocked on project, membership, task, assignment, skill, and workforce endpoints")
    void crossManagerIdorBlockedAcrossDomainEndpoints() throws Exception {
        String tokenB = jwtService.generateToken(managerB);

        // Project read/write/status/delete/create-for-other-manager
        mockMvc.perform(get("/api/projects/" + projectA.getId()).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/projects/" + projectA.getId() + "/overview").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/projects/" + projectA.getId()).header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"name\":\"Hijacked\",\"managerId\":%d}", managerB.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/projects/" + projectA.getId() + "/status").header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/projects/" + projectA.getId()).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/projects").header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"name\":\"Spoofed\",\"managerId\":%d}", managerA.getId())))
                .andExpect(status().isForbidden());

        // Project memberships & project tasks
        mockMvc.perform(get("/api/projects/" + projectA.getId() + "/members").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/projects/" + projectA.getId() + "/members/" + membershipA.getId()).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/projects/" + projectA.getId() + "/members").header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"employeeId\":%d,\"membershipRole\":\"MEMBER\"}", employeeUnrelated.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/projects/" + projectA.getId() + "/members/" + membershipA.getId()).header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"membershipRole\":\"LEAD\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/projects/" + projectA.getId() + "/members/" + membershipA.getId()).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/projects/" + projectA.getId() + "/tasks").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/projects/" + projectA.getId() + "/tasks").header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Injected\",\"status\":\"TODO\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isForbidden());

        // Task CRUD & cross-project attach
        mockMvc.perform(get("/api/tasks/" + taskA.getId()).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/tasks").header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"title\":\"Injected\",\"status\":\"TODO\",\"priority\":\"HIGH\",\"projectId\":%d}", projectA.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/tasks/" + taskA.getId()).header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"title\":\"Hijacked\",\"status\":\"TODO\",\"priority\":\"HIGH\",\"projectId\":%d}", projectA.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/tasks/" + taskB.getId()).header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"title\":\"Steal Project\",\"status\":\"TODO\",\"priority\":\"HIGH\",\"projectId\":%d}", projectA.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/tasks/" + taskA.getId() + "/status").header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/tasks/" + taskA.getId() + "/execution").header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\",\"progressPercentage\":50}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/tasks/" + taskA.getId()).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // Task assignments & skills & workforce intelligence on another manager's task
        mockMvc.perform(post("/api/task-assignments").header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"taskId\":%d,\"employeeId\":%d}", taskA.getId(), employeeUnrelated.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/task-assignments/task/" + taskA.getId() + "/employee/" + employeeEnrolled.getId()).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/task-assignments/task/" + taskA.getId()).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/tasks/" + taskA.getId() + "/skills").header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"skillId\":%d,\"minimumProficiency\":3}", skill.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/tasks/" + taskA.getId() + "/skills").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/tasks/" + taskA.getId() + "/delivery-risk/remediation").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/tasks/" + taskA.getId() + "/reassignment-candidates").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/tasks/" + taskA.getId() + "/suitability/" + employeeEnrolled.getId()).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // Manager B task list and assignment list exclude Manager A's project tasks
        mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(taskB.getId().intValue())));
        mockMvc.perform(get("/api/task-assignments").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Admin retains full visibility
        String adminToken = jwtService.generateToken(adminUser);
        mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @DisplayName("Enrolled employee has scoped read access while unrelated employees, HR, and candidates are rejected")
    void enrolledEmployeeAllowedAndUnrelatedOrExternalRolesRejected() throws Exception {
        String enrolledToken = jwtService.generateToken(employeeEnrolled);
        String unrelatedToken = jwtService.generateToken(employeeUnrelated);
        String hrToken = jwtService.generateToken(hrUser);
        String candToken = jwtService.generateToken(candidateUser);

        mockMvc.perform(get("/api/projects/" + projectA.getId()).header("Authorization", "Bearer " + enrolledToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/projects/" + projectA.getId() + "/members").header("Authorization", "Bearer " + enrolledToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/projects/" + projectA.getId() + "/tasks").header("Authorization", "Bearer " + enrolledToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/tasks/" + taskA.getId()).header("Authorization", "Bearer " + enrolledToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/task-assignments/employee/" + employeeEnrolled.getId()).header("Authorization", "Bearer " + enrolledToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        for (String token : new String[]{unrelatedToken, hrToken, candToken}) {
            mockMvc.perform(get("/api/projects/" + projectA.getId()).header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/projects/" + projectA.getId() + "/members").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/projects/" + projectA.getId() + "/tasks").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/tasks/" + taskA.getId()).header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/task-assignments/employee/" + employeeEnrolled.getId()).header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    @DisplayName("Security error responses escape JSON safely, sanitize correlation IDs, and enforce security headers")
    void securityHandlersEscapeJsonAndEmitSecurityHeaders() throws Exception {
        MvcResult unauthResult = mockMvc.perform(get("/api/projects")
                        .header("X-Correlation-ID", "bad\"injected\\value"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
                .andReturn();

        JsonNode unauthJson = objectMapper.readTree(unauthResult.getResponse().getContentAsString());
        assertThat(unauthJson.get("status").asInt()).isEqualTo(401);
        assertThat(unauthJson.get("correlationId").asText()).matches("^[a-zA-Z0-9-]{1,64}$");
    }

    @Test
    @DisplayName("JobApplication sort allowlist rejects unsupported sort fields with 400 Bad Request")
    void jobApplicationSortAllowlistRejectsInvalidField() throws Exception {
        String hrToken = jwtService.generateToken(hrUser);
        mockMvc.perform(get("/api/applications/status/APPLIED?page=0&size=5&sort=user.password,asc")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Unsupported sort property: user.password")));
    }
}
