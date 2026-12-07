package com.taskmatch.team;

import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TeamFormationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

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

    private User managerUser;
    private User employee1;
    private User employee2;
    private Project project;
    private Skill skillJava;
    private Skill skillSpring;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        userSkillRepository.deleteAll();
        userProfileRepository.deleteAll();
        skillRepository.deleteAll();
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        hrToken = createToken("hr@taskmatch.com", Role.HR);
        managerUser = createUser("manager@taskmatch.com", Role.MANAGER);
        managerToken = jwtService.generateToken(managerUser);
        adminToken = createToken("admin@taskmatch.com", Role.ADMIN);
        employeeToken = createToken("employee@taskmatch.com", Role.EMPLOYEE);
        candidateToken = createToken("candidate@taskmatch.com", Role.CANDIDATE);

        employee1 = createUser("emp1@taskmatch.com", Role.EMPLOYEE);
        employee2 = createUser("emp2@taskmatch.com", Role.EMPLOYEE);

        project = new Project("Core Platform", "Infrastructure project", managerUser);
        project = projectRepository.saveAndFlush(project);

        skillJava = skillRepository.saveAndFlush(new Skill("Java"));
        skillSpring = skillRepository.saveAndFlush(new Skill("Spring"));
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private String createToken(String email, Role role) {
        User user = createUser(email, role);
        return jwtService.generateToken(user);
    }

    private ProjectMembership addMember(Project p, User u, ProjectMembershipRole role) {
        ProjectMembership pm = new ProjectMembership(p, u, role);
        return projectMembershipRepository.saveAndFlush(pm);
    }

    private UserProfile createProfile(User u, String first, String last, int experience) {
        UserProfile profile = new UserProfile(u);
        profile.updateBasicInfo(first, last, null, null, null);
        profile.updateProfessionalInfo(experience, "Engineer", null);
        return userProfileRepository.saveAndFlush(profile);
    }

    private UserSkill addSkill(User u, Skill s, int proficiency) {
        UserSkill us = new UserSkill(u, s, proficiency);
        return userSkillRepository.saveAndFlush(us);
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
        @DisplayName("MANAGER, ADMIN can evaluate team formation (200 OK); HR receives 403 Forbidden")
        void authorizedRolesCanEvaluate() throws Exception {
            TeamFormationRequest req = new TeamFormationRequest(project.getId(), Set.of(), Map.of(), null, null);
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("EMPLOYEE receives 403 Forbidden")
        void employeeReceives403Forbidden() throws Exception {
            TeamFormationRequest req = new TeamFormationRequest(project.getId(), Set.of(), Map.of(), null, null);
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + employeeToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/projects/" + project.getId() + "/team-formation/candidates")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE receives 403 Forbidden")
        void candidateReceives403Forbidden() throws Exception {
            TeamFormationRequest req = new TeamFormationRequest(project.getId(), Set.of(), Map.of(), null, null);
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + candidateToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Unauthenticated request receives 401 Unauthorized")
        void unauthenticatedReceives401Unauthorized() throws Exception {
            TeamFormationRequest req = new TeamFormationRequest(project.getId(), Set.of(), Map.of(), null, null);
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/projects/" + project.getId() + "/team-formation/candidates"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Validation and Error Handling Tests")
    class ValidationTests {

        @Test
        @DisplayName("Nonexistent project returns 404 Not Found")
        void nonexistentProjectReturns404() throws Exception {
            TeamFormationRequest req = new TeamFormationRequest(99999L, Set.of(), Map.of(), null, null);
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/99999/team-formation/evaluate")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Project not found with ID: 99999")));
        }

        @Test
        @DisplayName("Invalid skill ID in request returns 404 Not Found")
        void invalidSkillReturns404() throws Exception {
            TeamFormationRequest req = new TeamFormationRequest(project.getId(), Set.of(88888L), Map.of(), null, null);
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Skill not found with ID: 88888")));
        }

        @Test
        @DisplayName("Invalid proficiency value (<1 or >5) returns 400 Bad Request")
        void invalidProficiencyReturns400() throws Exception {
            String invalidJson = """
                    {
                        "requiredSkillIds": [%d],
                        "requiredSkillProficiencies": {"%d": 6}
                    }
                    """.formatted(skillJava.getId(), skillJava.getId());

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidJson))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Skill proficiency must be between 1 and 5: 6")));
        }

        @Test
        @DisplayName("Invalid requested team size (<=0) returns 400 Bad Request")
        void invalidTeamSizeReturns400() throws Exception {
            String invalidJson = """
                    {
                        "requestedTeamSize": 0
                    }
                    """;

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidJson))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Requested team size must be positive: 0")));
        }

        @Test
        @DisplayName("Invalid minimum experience (<0) returns 400 Bad Request")
        void invalidExperienceReturns400() throws Exception {
            String invalidJson = """
                    {
                        "minimumExperienceYears": -2.0
                    }
                    """;

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidJson))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Minimum experience years must be non-negative: -2.0")));
        }
    }

    @Nested
    @DisplayName("End-to-End Team Formation Workflows")
    class WorkflowTests {

        @Test
        @DisplayName("Full project evaluation with multiple employees, skills, experience, and workload")
        void testFullProjectEvaluationWorkflow() throws Exception {
            addMember(project, employee1, ProjectMembershipRole.CONTRIBUTOR);
            addMember(project, employee2, ProjectMembershipRole.LEAD);
            addMember(project, managerUser, ProjectMembershipRole.LEAD); // should be excluded

            createProfile(employee1, "Alice", "Smith", 4);
            createProfile(employee2, "Bob", "Jones", 6);

            addSkill(employee1, skillJava, 4);
            addSkill(employee1, skillSpring, 2); // partial for Spring (req 3)

            addSkill(employee2, skillJava, 5);
            addSkill(employee2, skillSpring, 4); // full for Spring (req 3)

            // Workload for employee1: 20h (50% util, AVAILABLE)
            Task t1 = createTask("Task 1", TaskStatus.IN_PROGRESS, 20);
            assignTask(t1, employee1);

            // Workload for employee2: 40h (100% util, UNAVAILABLE)
            Task t2 = createTask("Task 2", TaskStatus.IN_PROGRESS, 40);
            assignTask(t2, employee2);

            TeamFormationRequest req = new TeamFormationRequest(
                    project.getId(),
                    Set.of(skillJava.getId(), skillSpring.getId()),
                    Map.of(skillJava.getId(), 3, skillSpring.getId(), 3),
                    3.0,
                    2
            );
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(project.getId().intValue())))
                    .andExpect(jsonPath("$.eligibleCandidateCount", is(2)))
                    .andExpect(jsonPath("$.requestedTeamSize", is(2)))
                    .andExpect(jsonPath("$.sufficientCandidates", is(true)))
                    .andExpect(jsonPath("$.requiredSkillCount", is(2)))
                    .andExpect(jsonPath("$.coveredSkillCount", is(2)))
                    .andExpect(jsonPath("$.skillCoveragePercentage", is(100.0)))
                    .andExpect(jsonPath("$.averageCandidateExperience", is(5.0)))
                    .andExpect(jsonPath("$.averageCandidateUtilization", is(75.0)))
                    .andExpect(jsonPath("$.candidates", hasSize(2)))
                    // Candidate 1 (Alice)
                    .andExpect(jsonPath("$.candidates[0].employeeId", is(employee1.getId().intValue())))
                    .andExpect(jsonPath("$.candidates[0].firstName", is("Alice")))
                    .andExpect(jsonPath("$.candidates[0].yearsOfExperience", is(4.0)))
                    .andExpect(jsonPath("$.candidates[0].experienceSatisfied", is(true)))
                    .andExpect(jsonPath("$.candidates[0].matchedSkillCount", is(1))) // Java only (Spring is partial 2 < 3)
                    .andExpect(jsonPath("$.candidates[0].skillCoveragePercentage", is(50.0)))
                    .andExpect(jsonPath("$.candidates[0].workloadHours", is(20.0)))
                    .andExpect(jsonPath("$.candidates[0].available", is(true)))
                    .andExpect(jsonPath("$.candidates[0].availabilityStatus", is("AVAILABLE")))
                    // Candidate 2 (Bob)
                    .andExpect(jsonPath("$.candidates[1].employeeId", is(employee2.getId().intValue())))
                    .andExpect(jsonPath("$.candidates[1].firstName", is("Bob")))
                    .andExpect(jsonPath("$.candidates[1].yearsOfExperience", is(6.0)))
                    .andExpect(jsonPath("$.candidates[1].experienceSatisfied", is(true)))
                    .andExpect(jsonPath("$.candidates[1].matchedSkillCount", is(2)))
                    .andExpect(jsonPath("$.candidates[1].skillCoveragePercentage", is(100.0)))
                    .andExpect(jsonPath("$.candidates[1].workloadHours", is(40.0)))
                    .andExpect(jsonPath("$.candidates[1].available", is(false)))
                    .andExpect(jsonPath("$.candidates[1].availabilityStatus", is("UNAVAILABLE")));
        }

        @Test
        @DisplayName("Candidates endpoint returns eligible project employee members")
        void testCandidatesEndpoint() throws Exception {
            addMember(project, employee1, ProjectMembershipRole.CONTRIBUTOR);

            mockMvc.perform(get("/api/projects/" + project.getId() + "/team-formation/candidates")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].employeeId", is(employee1.getId().intValue())));
        }

        @Test
        @DisplayName("Team formation evaluation requests never mutate database entities")
        void testZeroDatabaseWrites() throws Exception {
            long projectCountBefore = projectRepository.count();
            long membershipCountBefore = projectMembershipRepository.count();
            long userCountBefore = userRepository.count();
            long taskCountBefore = taskRepository.count();

            TeamFormationRequest req = new TeamFormationRequest(project.getId(), Set.of(), Map.of(), null, null);
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isOk());

            assertThat(projectRepository.count()).isEqualTo(projectCountBefore);
            assertThat(projectMembershipRepository.count()).isEqualTo(membershipCountBefore);
            assertThat(userRepository.count()).isEqualTo(userCountBefore);
            assertThat(taskRepository.count()).isEqualTo(taskCountBefore);
        }
    }
}
