package com.taskmatch.recommendation;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Database-backed security integration tests verifying manager project-ownership enforcement
 * on GET /api/recommendations/tasks/{taskId}/employees.
 *
 * <p>Validates the complete 7-role authorization matrix, cross-manager data isolation,
 * standalone task ownership policy, 404 preservation on nonexistent tasks,
 * parameter-tampering immunity, and non-mutation guarantees.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class TaskRecommendationAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private TaskSkillRepository taskSkillRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    // Tokens
    private String tokenManagerA;
    private String tokenManagerB;
    private String tokenAdmin;
    private String tokenHr;
    private String tokenEmployee;
    private String tokenCandidate;

    // Entities
    private User managerA;
    private User managerB;
    private Project projectA;
    private Project projectB;
    private Task taskA;
    private Task taskB;
    private Task standaloneTask;
    private User empA;
    private User empB;
    private Skill javaSkill;
    private Skill pythonSkill;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskSkillRepository.deleteAll();
        taskRepository.deleteAll();
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userSkillRepository.deleteAll();
        userProfileRepository.deleteAll();
        userRepository.deleteAll();
        skillRepository.deleteAll();

        // 1. Create Skills
        javaSkill = skillRepository.saveAndFlush(new Skill("Java"));
        pythonSkill = skillRepository.saveAndFlush(new Skill("Python"));

        // 2. Create Managers
        managerA = createRoleUser("manager.a@taskmatch.com", Role.MANAGER);
        managerB = createRoleUser("manager.b@taskmatch.com", Role.MANAGER);
        tokenManagerA = jwtService.generateToken(managerA);
        tokenManagerB = jwtService.generateToken(managerB);

        // 3. Create Other Roles
        User admin = createRoleUser("admin.sec@taskmatch.com", Role.ADMIN);
        User hr = createRoleUser("hr.sec@taskmatch.com", Role.HR);
        User candidate = createRoleUser("candidate.sec@taskmatch.com", Role.CANDIDATE);
        tokenAdmin = jwtService.generateToken(admin);
        tokenHr = jwtService.generateToken(hr);
        tokenCandidate = jwtService.generateToken(candidate);

        // 4. Create Employees with Profiles and Skills
        empA = createEmployee("emp.alpha@taskmatch.com", "Alice", "Alpha", "Senior Java Engineer", javaSkill, 4);
        empB = createEmployee("emp.beta@taskmatch.com", "Bob", "Beta", "Senior Python Engineer", pythonSkill, 4);
        tokenEmployee = jwtService.generateToken(empA);

        // 5. Create Projects
        projectA = projectRepository.saveAndFlush(new Project("Project Alpha", "Manager A's Project", managerA));
        projectB = projectRepository.saveAndFlush(new Project("Project Beta", "Manager B's Project", managerB));

        // 6. Assign Project Memberships
        projectMembershipRepository.saveAndFlush(new ProjectMembership(projectA, empA, ProjectMembershipRole.MEMBER));
        projectMembershipRepository.saveAndFlush(new ProjectMembership(projectB, empB, ProjectMembershipRole.MEMBER));

        // 7. Create Tasks
        taskA = new Task("Task Alpha", "Develop backend microservice", TaskStatus.TODO, TaskPriority.HIGH, 15, LocalDate.now().plusWeeks(2));
        taskA.setProject(projectA);
        taskA = taskRepository.saveAndFlush(taskA);
        taskSkillRepository.saveAndFlush(new TaskSkill(taskA, javaSkill, 3));

        taskB = new Task("Task Beta", "Develop ML pipeline", TaskStatus.TODO, TaskPriority.HIGH, 20, LocalDate.now().plusWeeks(3));
        taskB.setProject(projectB);
        taskB = taskRepository.saveAndFlush(taskB);
        taskSkillRepository.saveAndFlush(new TaskSkill(taskB, pythonSkill, 3));

        standaloneTask = new Task("Standalone Task", "General unowned work", TaskStatus.TODO, TaskPriority.MEDIUM, 8, LocalDate.now().plusWeeks(1));
        standaloneTask.setProject(null);
        standaloneTask = taskRepository.saveAndFlush(standaloneTask);
        taskSkillRepository.saveAndFlush(new TaskSkill(standaloneTask, javaSkill, 2));
    }

    private User createRoleUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private User createEmployee(String email, String first, String last, String title, Skill skill, int proficiency) {
        User user = new User(email, passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
        user = userRepository.saveAndFlush(user);

        UserProfile profile = new UserProfile(user);
        profile.updateBasicInfo(first, last, "555-0100", "City, State", "Professional Bio");
        profile.updateProfessionalInfo(6, title, "B.S. CS");
        userProfileRepository.saveAndFlush(profile);

        if (skill != null) {
            userSkillRepository.saveAndFlush(new UserSkill(user, skill, proficiency));
        }
        return user;
    }

    // =========================================================================
    // 1. Complete Authorization Matrix Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Role Authorization Matrix")
    class AuthorizationMatrixTests {

        @Test
        @DisplayName("Unauthenticated request -> 401 Unauthorized")
        void unauthenticatedRequestsRejected() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + taskA.getId() + "/employees")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/recommendations/tasks/" + taskB.getId() + "/employees")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("CANDIDATE request -> 403 Forbidden")
        void candidateRequestsRejected() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + taskA.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenCandidate)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/tasks/" + taskB.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenCandidate)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("EMPLOYEE request -> 403 Forbidden")
        void employeeRequestsRejected() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + taskA.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenEmployee)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/tasks/" + taskB.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenEmployee)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("HR request -> 403 Forbidden")
        void hrRequestsRejected() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + taskA.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenHr)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/tasks/" + taskB.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenHr)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER A: 200 OK for Task A (own project), 403 Forbidden for Task B (Manager B's project)")
        void managerAScopedAccess() throws Exception {
            // Own task
            mockMvc.perform(get("/api/recommendations/tasks/" + taskA.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.targetType", is("TASK")))
                    .andExpect(jsonPath("$.targetId", is(taskA.getId().intValue())));

            // Other manager's task
            mockMvc.perform(get("/api/recommendations/tasks/" + taskB.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("MANAGER B: 200 OK for Task B (own project), 403 Forbidden for Task A (Manager A's project)")
        void managerBScopedAccess() throws Exception {
            // Own task
            mockMvc.perform(get("/api/recommendations/tasks/" + taskB.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenManagerB)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.targetType", is("TASK")))
                    .andExpect(jsonPath("$.targetId", is(taskB.getId().intValue())));

            // Other manager's task
            mockMvc.perform(get("/api/recommendations/tasks/" + taskA.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenManagerB)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("ADMIN: 200 OK for Task A and 200 OK for Task B (system-wide visibility)")
        void adminSystemWideAccess() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + taskA.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenAdmin)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.targetId", is(taskA.getId().intValue())));

            mockMvc.perform(get("/api/recommendations/tasks/" + taskB.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenAdmin)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.targetId", is(taskB.getId().intValue())));
        }
    }

    // =========================================================================
    // 2. Data Leakage & Tenant Isolation Verification
    // =========================================================================
    @Nested
    @DisplayName("2. Data Isolation & Privacy Guarantees")
    class DataIsolationTests {

        @Test
        @DisplayName("Manager A cannot retrieve employee names, emails, skills, or workloads from Manager B's project")
        void managerACannotRetrieveManagerBProjectData() throws Exception {
            // Manager A attempts to request recommendations for Task B
            mockMvc.perform(get("/api/recommendations/tasks/" + taskB.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.items").doesNotExist())
                    .andExpect(jsonPath("$.message").value(containsString("not authorized")));

            // Ensure no employee data from Project B is returned
            String responseBody = mockMvc.perform(get("/api/recommendations/tasks/" + taskA.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(responseBody).doesNotContain("emp.beta@taskmatch.com");
            assertThat(responseBody).doesNotContain("Bob Beta");
            assertThat(responseBody).doesNotContain("Python");
        }

        @Test
        @DisplayName("Changing query parameters cannot bypass ownership checks")
        void parameterTamperingCannotBypassOwnership() throws Exception {
            // Tamper with managerId, limit, etc.
            mockMvc.perform(get("/api/recommendations/tasks/" + taskB.getId() + "/employees?managerId=" + managerA.getId())
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/tasks/" + taskB.getId() + "/employees?limit=100")
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/recommendations/tasks/" + taskB.getId() + "/employees?capacityThreshold=50")
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden());
        }
    }

    // =========================================================================
    // 3. Standalone Tasks & Nonexistent Entity Verification
    // =========================================================================
    @Nested
    @DisplayName("3. Standalone Tasks & Nonexistent Entities")
    class StandaloneAndNotFoundTests {

        @Test
        @DisplayName("Nonexistent task preserves HTTP 404 Not Found for both Manager and Admin")
        void nonexistentTaskReturns404() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/99999/employees")
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value(containsString("Task not found with ID: 99999")));

            mockMvc.perform(get("/api/recommendations/tasks/99999/employees")
                            .header("Authorization", "Bearer " + tokenAdmin)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value(containsString("Task not found with ID: 99999")));
        }

        @Test
        @DisplayName("Standalone task (no project): denied for Manager (403), permitted for Admin (200)")
        void standaloneTaskAccessPolicy() throws Exception {
            // Manager A has no ownership over standalone tasks -> 403 Forbidden
            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value(containsString("not authorized")));

            // Manager B has no ownership over standalone tasks -> 403 Forbidden
            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenManagerB)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value(containsString("not authorized")));

            // Admin retains system-wide visibility -> 200 OK
            mockMvc.perform(get("/api/recommendations/tasks/" + standaloneTask.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenAdmin)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.targetId", is(standaloneTask.getId().intValue())));
        }
    }

    // =========================================================================
    // 4. Recommendation Quality & Integrity Preserved
    // =========================================================================
    @Nested
    @DisplayName("4. Scoring Behavior & Mutation Invariance")
    class RecommendationIntegrityTests {

        @Test
        @DisplayName("Valid manager request returns expected recommendation scoring, metadata, and explanations")
        void validRequestReturnsAccurateScoring() throws Exception {
            mockMvc.perform(get("/api/recommendations/tasks/" + taskA.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEvaluated", is(1)))
                    .andExpect(jsonPath("$.items", hasSize(1)))
                    .andExpect(jsonPath("$.items[0].subjectId", is(empA.getId().intValue())))
                    .andExpect(jsonPath("$.items[0].subjectEmail", is("emp.alpha@taskmatch.com")))
                    .andExpect(jsonPath("$.items[0].subjectName", is("Alice Alpha")))
                    .andExpect(jsonPath("$.items[0].score", is(100.0)))
                    .andExpect(jsonPath("$.items[0].metadata.suitabilityStatus", is("SUITABLE")))
                    .andExpect(jsonPath("$.items[0].metadata.skillScore", is(100.0)))
                    .andExpect(jsonPath("$.items[0].metadata.capacityScore", is(100.0)))
                    .andExpect(jsonPath("$.items[0].metadata.projectId", is(projectA.getId().intValue())));
        }

        @Test
        @DisplayName("Recommendation execution has zero database side-effects (no assignments created, memberships unaltered)")
        void recommendationOperationDoesNotMutateState() throws Exception {
            long initialAssignmentCount = taskAssignmentRepository.count();
            long initialMembershipCount = projectMembershipRepository.count();

            mockMvc.perform(get("/api/recommendations/tasks/" + taskA.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk());

            assertThat(taskAssignmentRepository.count()).isEqualTo(initialAssignmentCount);
            assertThat(projectMembershipRepository.count()).isEqualTo(initialMembershipCount);
        }

        @Test
        @DisplayName("Correlation-ID header propagates seamlessly across recommendation requests")
        void correlationIdPropagatesSeamlessly() throws Exception {
            String testCorrelationId = "test-corr-id-stage12-7-2-12345";
            mockMvc.perform(get("/api/recommendations/tasks/" + taskA.getId() + "/employees")
                            .header("Authorization", "Bearer " + tokenManagerA)
                            .header("X-Correlation-ID", testCorrelationId)
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(header().string("X-Correlation-ID", is(testCorrelationId)));
        }
    }
}
