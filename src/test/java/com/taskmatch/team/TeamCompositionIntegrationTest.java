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

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TeamCompositionIntegrationTest {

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
    private TaskSkillRepository taskSkillRepository;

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
    private Skill skillDocker;

    @BeforeEach
    void setUp() {
        taskSkillRepository.deleteAll();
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

        project = new Project("Cloud Engine", "Microservices platform", managerUser);
        project = projectRepository.saveAndFlush(project);

        skillJava = skillRepository.saveAndFlush(new Skill("Java"));
        skillSpring = skillRepository.saveAndFlush(new Skill("Spring Boot"));
        skillDocker = skillRepository.saveAndFlush(new Skill("Docker"));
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

    private Task createTask(String title, TaskStatus status, Integer hours, Project p) {
        Task task = new Task(title, "Description", status, TaskPriority.MEDIUM, hours, null, p);
        return taskRepository.saveAndFlush(task);
    }

    private TaskAssignment assignTask(Task task, User employee) {
        TaskAssignment assignment = new TaskAssignment(task, employee);
        return taskAssignmentRepository.saveAndFlush(assignment);
    }

    private TaskSkill addTaskSkill(Task task, Skill skill, int minProficiency) {
        TaskSkill ts = new TaskSkill(task, skill, minProficiency);
        return taskSkillRepository.saveAndFlush(ts);
    }

    @Nested
    @DisplayName("Security & RBAC Authorization Tests")
    class SecurityRbacTests {

        @Test
        @DisplayName("MANAGER, ADMIN can evaluate team composition (200 OK); HR receives 403 Forbidden")
        void authorizedRolesCanEvaluate() throws Exception {
            addMember(project, employee1, ProjectMembershipRole.CONTRIBUTOR);

            TeamCompositionRequest req = new TeamCompositionRequest(
                    project.getId(), List.of(employee1.getId()), 1, Set.of(), Map.of()
            );
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("EMPLOYEE receives 403 Forbidden")
        void employeeReceives403Forbidden() throws Exception {
            TeamCompositionRequest req = new TeamCompositionRequest(
                    project.getId(), List.of(employee1.getId())
            );
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + employeeToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("CANDIDATE receives 403 Forbidden")
        void candidateReceives403Forbidden() throws Exception {
            TeamCompositionRequest req = new TeamCompositionRequest(
                    project.getId(), List.of(employee1.getId())
            );
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + candidateToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Unauthenticated request receives 401 Unauthorized")
        void unauthenticatedReceives401Unauthorized() throws Exception {
            TeamCompositionRequest req = new TeamCompositionRequest(
                    project.getId(), List.of(employee1.getId())
            );
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Validation and Error Handling Tests")
    class ValidationTests {

        @Test
        @DisplayName("Nonexistent project returns 404 Not Found")
        void nonexistentProjectReturns404() throws Exception {
            TeamCompositionRequest req = new TeamCompositionRequest(99999L, List.of(employee1.getId()));
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/99999/team-formation/composition")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Project not found with ID: 99999")));
        }

        @Test
        @DisplayName("Nonexistent skill in requirements returns 404 Not Found")
        void nonexistentSkillReturns404() throws Exception {
            TeamCompositionRequest req = new TeamCompositionRequest(
                    project.getId(), List.of(employee1.getId()), 1, Set.of(77777L), Map.of(77777L, 3)
            );
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Skill not found with ID: 77777")));
        }

        @Test
        @DisplayName("Duplicate employee IDs returns 400 Bad Request")
        void duplicateEmployeeIdsReturns400() throws Exception {
            String duplicateJson = """
                    {
                        "proposedEmployeeIds": [%d, %d]
                    }
                    """.formatted(employee1.getId(), employee1.getId());

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(duplicateJson))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("Proposed employee IDs must not contain duplicates")));
        }

        @Test
        @DisplayName("Empty proposed employee IDs returns 400 Bad Request")
        void emptyProposedEmployeeIdsReturns400() throws Exception {
            String emptyJson = """
                    {
                        "proposedEmployeeIds": []
                    }
                    """;

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(emptyJson))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Proposed employee IDs must not be null or empty")));
        }

        @Test
        @DisplayName("Invalid proficiency value (>5) returns 400 Bad Request")
        void invalidProficiencyReturns400() throws Exception {
            String invalidJson = """
                    {
                        "proposedEmployeeIds": [%d],
                        "requiredSkillIds": [%d],
                        "requiredSkillProficiencies": {"%d": 7}
                    }
                    """.formatted(employee1.getId(), skillJava.getId(), skillJava.getId());

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidJson))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Skill proficiency must be between 1 and 5: 7")));
        }

        @Test
        @DisplayName("Invalid requested team size (<=0) returns 400 Bad Request")
        void invalidRequestedTeamSizeReturns400() throws Exception {
            String invalidJson = """
                    {
                        "proposedEmployeeIds": [%d],
                        "requestedTeamSize": -1
                    }
                    """.formatted(employee1.getId());

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidJson))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Requested team size must be positive: -1")));
        }
    }

    @Nested
    @DisplayName("End-to-End Team Composition Workflows")
    class WorkflowTests {

        @Test
        @DisplayName("Full team composition evaluation with complementary skills, contributions, and workloads")
        void testFullCompositionWorkflow() throws Exception {
            addMember(project, employee1, ProjectMembershipRole.CONTRIBUTOR);
            addMember(project, employee2, ProjectMembershipRole.LEAD);

            createProfile(employee1, "Alice", "Smith", 4);
            createProfile(employee2, "Bob", "Jones", 6);

            // emp1: Java (4), Spring (2)
            // emp2: Spring (4), Docker (3)
            addSkill(employee1, skillJava, 4);
            addSkill(employee1, skillSpring, 2); // deficient for Spring (req 3)

            addSkill(employee2, skillSpring, 4); // covers Spring (req 3)
            addSkill(employee2, skillDocker, 3); // covers Docker (req 3)

            // Workload for emp1: 20h (AVAILABLE)
            Task t1 = createTask("Task 1", TaskStatus.IN_PROGRESS, 20, project);
            assignTask(t1, employee1);

            // Workload for emp2: 40h (UNAVAILABLE / AT_CAPACITY)
            Task t2 = createTask("Task 2", TaskStatus.IN_PROGRESS, 40, project);
            assignTask(t2, employee2);

            TeamCompositionRequest req = new TeamCompositionRequest(
                    project.getId(),
                    List.of(employee1.getId(), employee2.getId()),
                    2,
                    Set.of(skillJava.getId(), skillSpring.getId(), skillDocker.getId()),
                    Map.of(skillJava.getId(), 3, skillSpring.getId(), 3, skillDocker.getId(), 3)
            );
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(project.getId().intValue())))
                    .andExpect(jsonPath("$.proposedTeamSize", is(2)))
                    .andExpect(jsonPath("$.eligibleTeamSize", is(2)))
                    .andExpect(jsonPath("$.teamSizeSatisfied", is(true)))
                    .andExpect(jsonPath("$.requiredSkillCount", is(3)))
                    .andExpect(jsonPath("$.coveredSkillCount", is(3)))
                    .andExpect(jsonPath("$.missingSkillCount", is(0)))
                    .andExpect(jsonPath("$.skillCoveragePercentage", is(100.0)))
                    .andExpect(jsonPath("$.compositionStatus", is("COMPLETE")))
                    .andExpect(jsonPath("$.coveredSkills", hasSize(3)))
                    .andExpect(jsonPath("$.coveredSkills", hasItem("Java")))
                    .andExpect(jsonPath("$.coveredSkills", hasItem("Spring Boot")))
                    .andExpect(jsonPath("$.coveredSkills", hasItem("Docker")))
                    .andExpect(jsonPath("$.missingSkills", hasSize(0)))
                    .andExpect(jsonPath("$.skillContributions", hasSize(3)))
                    .andExpect(jsonPath("$.teamMembers", hasSize(2)))
                    // Member 1 (Alice)
                    .andExpect(jsonPath("$.teamMembers[0].employeeId", is(employee1.getId().intValue())))
                    .andExpect(jsonPath("$.teamMembers[0].firstName", is("Alice")))
                    .andExpect(jsonPath("$.teamMembers[0].workloadHours", is(20.0)))
                    .andExpect(jsonPath("$.teamMembers[0].available", is(true)))
                    .andExpect(jsonPath("$.teamMembers[0].availabilityStatus", is("AVAILABLE")))
                    // Member 2 (Bob)
                    .andExpect(jsonPath("$.teamMembers[1].employeeId", is(employee2.getId().intValue())))
                    .andExpect(jsonPath("$.teamMembers[1].firstName", is("Bob")))
                    .andExpect(jsonPath("$.teamMembers[1].workloadHours", is(40.0)))
                    .andExpect(jsonPath("$.teamMembers[1].available", is(false)))
                    .andExpect(jsonPath("$.teamMembers[1].availabilityStatus", is("UNAVAILABLE")));
        }

        @Test
        @DisplayName("Derives project requirements from project tasks when request skills omitted")
        void testDerivationFromProjectTasks() throws Exception {
            addMember(project, employee1, ProjectMembershipRole.CONTRIBUTOR);
            addSkill(employee1, skillJava, 4);

            Task task = createTask("Core API", TaskStatus.IN_PROGRESS, 10, project);
            addTaskSkill(task, skillJava, 3);

            TeamCompositionRequest req = new TeamCompositionRequest(
                    project.getId(), List.of(employee1.getId()), 1
            );
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.requiredSkillCount", is(1)))
                    .andExpect(jsonPath("$.coveredSkillCount", is(1)))
                    .andExpect(jsonPath("$.skillCoveragePercentage", is(100.0)))
                    .andExpect(jsonPath("$.compositionStatus", is("COMPLETE")))
                    .andExpect(jsonPath("$.coveredSkills[0]", is("Java")));
        }

        @Test
        @DisplayName("Zero database writes: evaluation never alters entity counts")
        void testZeroDatabaseWrites() throws Exception {
            addMember(project, employee1, ProjectMembershipRole.CONTRIBUTOR);

            long userCountBefore = userRepository.count();
            long projectCountBefore = projectRepository.count();
            long membershipCountBefore = projectMembershipRepository.count();
            long skillCountBefore = skillRepository.count();
            long taskCountBefore = taskRepository.count();

            TeamCompositionRequest req = new TeamCompositionRequest(
                    project.getId(), List.of(employee1.getId()), 1
            );
            String json = objectMapper.writeValueAsString(req);

            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/composition")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isOk());

            assertThat(userRepository.count()).isEqualTo(userCountBefore);
            assertThat(projectRepository.count()).isEqualTo(projectCountBefore);
            assertThat(projectMembershipRepository.count()).isEqualTo(membershipCountBefore);
            assertThat(skillRepository.count()).isEqualTo(skillCountBefore);
            assertThat(taskRepository.count()).isEqualTo(taskCountBefore);
        }

        @Test
        @DisplayName("Stage 9.3 endpoints remain fully functional and regression-free")
        void testStage93EndpointsUnaffected() throws Exception {
            addMember(project, employee1, ProjectMembershipRole.CONTRIBUTOR);

            mockMvc.perform(get("/api/projects/" + project.getId() + "/team-formation/candidates")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));

            String stage93Json = """
                    {
                        "requestedTeamSize": 1
                    }
                    """;
            mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/evaluate")
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(stage93Json))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.eligibleCandidateCount", is(1)));
        }
    }
}
