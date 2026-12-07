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
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TeamSelectionIntegrationTest {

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
    private User employee3;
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
        employee3 = createUser("emp3@taskmatch.com", Role.EMPLOYEE);

        createProfile(employee1, "Alice", "Smith");
        createProfile(employee2, "Bob", "Jones");
        createProfile(employee3, "Charlie", "Brown");

        project = new Project("Optimization Engine", "High performance platform", managerUser);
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

    private UserProfile createProfile(User u, String first, String last) {
        UserProfile profile = new UserProfile(u);
        profile.updateBasicInfo(first, last, null, null, null);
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

    // --- Security & RBAC Tests ---

    @Test
    @DisplayName("MANAGER, ADMIN can select team (200 OK); HR receives 403 Forbidden")
    void authorizedRolesCanSelect() throws Exception {
        addMember(project, employee1, ProjectMembershipRole.MEMBER);

        TeamSelectionRequest req = new TeamSelectionRequest(project.getId(), 1);
        String json = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("EMPLOYEE receives 403 Forbidden")
    void employeeReceives403Forbidden() throws Exception {
        TeamSelectionRequest req = new TeamSelectionRequest(project.getId(), 1);
        String json = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CANDIDATE receives 403 Forbidden")
    void candidateReceives403Forbidden() throws Exception {
        TeamSelectionRequest req = new TeamSelectionRequest(project.getId(), 1);
        String json = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Unauthenticated receives 401 Unauthorized")
    void unauthenticatedReceives401Unauthorized() throws Exception {
        TeamSelectionRequest req = new TeamSelectionRequest(project.getId(), 1);
        String json = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/select")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isUnauthorized());
    }

    // --- Validation Tests ---

    @Test
    @DisplayName("Non-existent project returns 404 Not Found")
    void nonExistentProjectReturns404() throws Exception {
        TeamSelectionRequest req = new TeamSelectionRequest(999999L, 1);
        String json = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/projects/999999/team-formation/select")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Invalid requested team size returns 400 Bad Request")
    void invalidTeamSizeReturns400() throws Exception {
        TeamSelectionRequest req = new TeamSelectionRequest(project.getId(), 0);
        String json = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    // --- End-to-End Optimization Workflows ---

    @Test
    @DisplayName("Returns NO_ELIGIBLE_EMPLOYEES when project has no members")
    void noEligibleEmployees() throws Exception {
        TeamSelectionRequest req = new TeamSelectionRequest(project.getId(), 2);
        String json = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectionStatus", is("NO_ELIGIBLE_EMPLOYEES")))
                .andExpect(jsonPath("$.selectedTeamSize", is(0)));
    }

    @Test
    @DisplayName("Returns INSUFFICIENT_CANDIDATES when eligible count is less than requested size")
    void insufficientCandidates() throws Exception {
        addMember(project, employee1, ProjectMembershipRole.MEMBER);

        TeamSelectionRequest req = new TeamSelectionRequest(project.getId(), 2);
        String json = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectionStatus", is("INSUFFICIENT_CANDIDATES")))
                .andExpect(jsonPath("$.selectedTeamSize", is(0)))
                .andExpect(jsonPath("$.requestedTeamSize", is(2)));
    }

    @Test
    @DisplayName("Optimizes team selecting complementary skills and healthy capacity, bypassing overloaded member")
    void optimizesSkillsAndWorkload() throws Exception {
        addMember(project, employee1, ProjectMembershipRole.MEMBER);
        addMember(project, employee2, ProjectMembershipRole.MEMBER);
        addMember(project, employee3, ProjectMembershipRole.MEMBER);

        addSkill(employee1, skillJava, 4);
        addSkill(employee2, skillSpring, 4);
        addSkill(employee3, skillJava, 5);
        addSkill(employee3, skillSpring, 5);

        Task heavyTask = createTask("Heavy Task", TaskStatus.IN_PROGRESS, 50, project);
        assignTask(heavyTask, employee3);

        TeamSelectionRequest req = new TeamSelectionRequest(
                project.getId(),
                2,
                Set.of(skillJava.getId(), skillSpring.getId()),
                Map.of(skillJava.getId(), 3, skillSpring.getId(), 3)
        );
        String json = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectionStatus", is("SELECTED")))
                .andExpect(jsonPath("$.selectedTeamSize", is(2)))
                .andExpect(jsonPath("$.skillCoveragePercentage", is(100.0)))
                .andExpect(jsonPath("$.coveredSkillCount", is(2)))
                .andExpect(jsonPath("$.missingSkillCount", is(0)))
                .andExpect(jsonPath("$.selectedEmployees", hasSize(2)))
                .andExpect(jsonPath("$.selectedEmployees[0].employeeId", is(employee1.getId().intValue())))
                .andExpect(jsonPath("$.selectedEmployees[1].employeeId", is(employee2.getId().intValue())))
                .andExpect(jsonPath("$.workloadSummary.overCapacityMemberCount", is(0)));
    }

    @Test
    @DisplayName("Read-only verification: selecting a team causes zero database mutations")
    void readOnlyVerification() throws Exception {
        addMember(project, employee1, ProjectMembershipRole.MEMBER);
        addMember(project, employee2, ProjectMembershipRole.MEMBER);
        addSkill(employee1, skillJava, 3);
        addSkill(employee2, skillSpring, 3);

        long userCountBefore = userRepository.count();
        long projectCountBefore = projectRepository.count();
        long memberCountBefore = projectMembershipRepository.count();
        long skillCountBefore = skillRepository.count();
        long userSkillCountBefore = userSkillRepository.count();
        long taskCountBefore = taskRepository.count();

        TeamSelectionRequest req = new TeamSelectionRequest(project.getId(), 2);
        String json = objectMapper.writeValueAsString(req);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());

        assertThat(userRepository.count()).isEqualTo(userCountBefore);
        assertThat(projectRepository.count()).isEqualTo(projectCountBefore);
        assertThat(projectMembershipRepository.count()).isEqualTo(memberCountBefore);
        assertThat(skillRepository.count()).isEqualTo(skillCountBefore);
        assertThat(userSkillRepository.count()).isEqualTo(userSkillCountBefore);
        assertThat(taskRepository.count()).isEqualTo(taskCountBefore);
    }
}
