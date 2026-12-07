package com.taskmatch.team;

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

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class TeamFormationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User manager1;
    private User manager2;
    private User employee1;
    private User employee2;
    private User adminUser;
    private User hrUser;
    private User candidateUser;

    private String managerToken1;
    private String managerToken2;
    private String employeeToken;
    private String adminToken;
    private String hrToken;
    private String candidateToken;

    private Project project1;
    private Project project2;
    private Skill javaSkill;

    @BeforeEach
    void setUp() {
        manager1 = userRepository.saveAndFlush(new User("mgr1.tf@test.com", passwordEncoder.encode("p"), Role.MANAGER));
        manager2 = userRepository.saveAndFlush(new User("mgr2.tf@test.com", passwordEncoder.encode("p"), Role.MANAGER));
        employee1 = userRepository.saveAndFlush(new User("emp1.tf@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        employee2 = userRepository.saveAndFlush(new User("emp2.tf@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        adminUser = userRepository.saveAndFlush(new User("admin.tf@test.com", passwordEncoder.encode("p"), Role.ADMIN));
        hrUser = userRepository.saveAndFlush(new User("hr.tf@test.com", passwordEncoder.encode("p"), Role.HR));
        candidateUser = userRepository.saveAndFlush(new User("cand.tf@test.com", passwordEncoder.encode("p"), Role.CANDIDATE));

        managerToken1 = jwtService.generateToken(manager1);
        managerToken2 = jwtService.generateToken(manager2);
        employeeToken = jwtService.generateToken(employee1);
        adminToken = jwtService.generateToken(adminUser);
        hrToken = jwtService.generateToken(hrUser);
        candidateToken = jwtService.generateToken(candidateUser);

        UserProfile p1 = new UserProfile(employee1);
        p1.updateBasicInfo("Alice", "Developer", "1234567890", "NYC", "Bio 1");
        p1.updateProfessionalInfo(4, "Software Engineer", "BS CS");
        userProfileRepository.saveAndFlush(p1);

        UserProfile p2 = new UserProfile(employee2);
        p2.updateBasicInfo("Bob", "Engineer", "1234567891", "SFO", "Bio 2");
        p2.updateProfessionalInfo(3, "Backend Engineer", "MS CS");
        userProfileRepository.saveAndFlush(p2);

        javaSkill = skillRepository.findByNameIgnoreCase("Java").orElseGet(() -> skillRepository.saveAndFlush(new Skill("Java")));
        userSkillRepository.saveAndFlush(new UserSkill(employee1, javaSkill, 4));
        userSkillRepository.saveAndFlush(new UserSkill(employee2, javaSkill, 3));

        project1 = new Project("Project Alpha", "Description 1", manager1);
        project1.setStatus(ProjectStatus.ACTIVE);
        project1 = projectRepository.saveAndFlush(project1);

        project2 = new Project("Project Beta", "Description 2", manager2);
        project2.setStatus(ProjectStatus.ACTIVE);
        project2 = projectRepository.saveAndFlush(project2);

        projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee1, ProjectMembershipRole.MEMBER));
        projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee2, ProjectMembershipRole.MEMBER));

        projectMembershipRepository.saveAndFlush(new ProjectMembership(project2, employee2, ProjectMembershipRole.MEMBER));
    }

    @Test
    @DisplayName("Evaluate Team: 401 unauthenticated, 403 CANDIDATE/EMPLOYEE/HR, 200 authorized MANAGER/ADMIN")
    void evaluate_securityMatrix() throws Exception {
        String payload = "{\"requestedTeamSize\": 2, \"minimumExperienceYears\": 2.0}";

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized());

        // CANDIDATE -> 403
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/evaluate")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // EMPLOYEE -> 403
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/evaluate")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // HR -> 403
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/evaluate")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // Manager 1 (owner) -> 200
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/evaluate")
                        .header("Authorization", "Bearer " + managerToken1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(project1.getId().intValue())))
                .andExpect(jsonPath("$.eligibleCandidateCount", is(2)))
                .andExpect(jsonPath("$.sufficientCandidates", is(true)));

        // Admin -> 200
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/evaluate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Evaluate Team: Manager cannot evaluate team formation for another manager's project (403)")
    void evaluate_crossManagerAccessRejected() throws Exception {
        String payload = "{\"requestedTeamSize\": 1}";

        // Manager 1 attempts to evaluate Manager 2's project
        mockMvc.perform(post("/api/projects/" + project2.getId() + "/team-formation/evaluate")
                        .header("Authorization", "Bearer " + managerToken1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // Manager 2 attempts to evaluate Manager 1's project
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/evaluate")
                        .header("Authorization", "Bearer " + managerToken2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Select Team: 401 unauth, 403 CANDIDATE/EMPLOYEE/HR, 200 authorized MANAGER/ADMIN")
    void select_securityMatrix() throws Exception {
        String payload = "{\"requestedTeamSize\": 2}";

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/select")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized());

        // CANDIDATE -> 403
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // EMPLOYEE -> 403
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // HR -> 403
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // Manager 1 (owner) -> 200
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + managerToken1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(project1.getId().intValue())))
                .andExpect(jsonPath("$.selectedTeamSize", is(2)));

        // Admin -> 200
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Select Team: Manager cannot select team for another manager's project (403)")
    void select_crossManagerAccessRejected() throws Exception {
        String payload = "{\"requestedTeamSize\": 1}";

        // Manager 1 attempts to select team for Manager 2's project -> 403
        mockMvc.perform(post("/api/projects/" + project2.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + managerToken1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // Manager 2 attempts to select team for Manager 1's project -> 403
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/select")
                        .header("Authorization", "Bearer " + managerToken2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Candidates list: 401 unauth, 403 CANDIDATE/EMPLOYEE/HR, 200 authorized MANAGER/ADMIN")
    void candidates_securityMatrix() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/projects/" + project1.getId() + "/team-formation/candidates"))
                .andExpect(status().isUnauthorized());

        // CANDIDATE -> 403
        mockMvc.perform(get("/api/projects/" + project1.getId() + "/team-formation/candidates")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        // EMPLOYEE -> 403
        mockMvc.perform(get("/api/projects/" + project1.getId() + "/team-formation/candidates")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        // HR -> 403
        mockMvc.perform(get("/api/projects/" + project1.getId() + "/team-formation/candidates")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());

        // Manager 1 (owner) -> 200
        mockMvc.perform(get("/api/projects/" + project1.getId() + "/team-formation/candidates")
                        .header("Authorization", "Bearer " + managerToken1))
                .andExpect(status().isOk());

        // Admin -> 200
        mockMvc.perform(get("/api/projects/" + project1.getId() + "/team-formation/candidates")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Candidates list: Manager cannot inspect candidate snapshots for another manager's project (403)")
    void candidates_crossManagerAccessRejected() throws Exception {
        // Manager 1 attempts to access Manager 2's project candidates -> 403
        mockMvc.perform(get("/api/projects/" + project2.getId() + "/team-formation/candidates")
                        .header("Authorization", "Bearer " + managerToken1))
                .andExpect(status().isForbidden());

        // Manager 2 attempts to access Manager 1's project candidates -> 403
        mockMvc.perform(get("/api/projects/" + project1.getId() + "/team-formation/candidates")
                        .header("Authorization", "Bearer " + managerToken2))
                .andExpect(status().isForbidden());

        // Manager 1 on own project -> 200
        mockMvc.perform(get("/api/projects/" + project1.getId() + "/team-formation/candidates")
                        .header("Authorization", "Bearer " + managerToken1))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Composition: 401 unauth, 403 CANDIDATE/EMPLOYEE/HR, 200 authorized MANAGER/ADMIN")
    void composition_securityMatrix() throws Exception {
        String payload = "{\"proposedEmployeeIds\": [" + employee1.getId() + "]}";

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/composition")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized());

        // CANDIDATE -> 403
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/composition")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // EMPLOYEE -> 403
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/composition")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // HR -> 403
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/composition")
                        .header("Authorization", "Bearer " + hrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // Manager 1 (owner) -> 200
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/composition")
                        .header("Authorization", "Bearer " + managerToken1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        // Admin -> 200
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/composition")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Composition: Manager cannot evaluate composition for another manager's project (403)")
    void composition_crossManagerAccessRejected() throws Exception {
        String payload = "{\"proposedEmployeeIds\": [" + employee2.getId() + "]}";

        // Manager 1 attempts to evaluate composition on Manager 2's project -> 403
        mockMvc.perform(post("/api/projects/" + project2.getId() + "/team-formation/composition")
                        .header("Authorization", "Bearer " + managerToken1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // Manager 2 attempts to evaluate composition on Manager 1's project -> 403
        mockMvc.perform(post("/api/projects/" + project1.getId() + "/team-formation/composition")
                        .header("Authorization", "Bearer " + managerToken2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());
    }
}
