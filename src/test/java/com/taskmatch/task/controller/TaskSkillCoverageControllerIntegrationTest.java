package com.taskmatch.task.controller;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class TaskSkillCoverageControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private TaskSkillRepository taskSkillRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private Task testTask;
    private Skill testSkill;
    private User employeeUser;
    private String employeeToken;
    private String hrToken;
    private String mgrToken;
    private String adminToken;
    private String candToken;

    @BeforeEach
    void setUp() {
        taskSkillRepository.deleteAll();
        userSkillRepository.deleteAll();
        taskRepository.deleteAll();
        userRepository.deleteAll();

        testTask = new Task("Coverage Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 15, LocalDate.now().plusDays(4));
        testTask = taskRepository.saveAndFlush(testTask);

        testSkill = skillRepository.findByNameIgnoreCase("Java")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("Java")));

        taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill, 3));

        employeeUser = userRepository.saveAndFlush(new User("emp.cov@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        employeeToken = jwtService.generateToken(employeeUser);

        User hrUser = userRepository.saveAndFlush(new User("hr.cov@test.com", passwordEncoder.encode("p"), Role.HR));
        hrToken = jwtService.generateToken(hrUser);

        User mgrUser = userRepository.saveAndFlush(new User("mgr.cov@test.com", passwordEncoder.encode("p"), Role.MANAGER));
        mgrToken = jwtService.generateToken(mgrUser);

        User adminUser = userRepository.saveAndFlush(new User("admin.cov@test.com", passwordEncoder.encode("p"), Role.ADMIN));
        adminToken = jwtService.generateToken(adminUser);

        User candUser = userRepository.saveAndFlush(new User("cand.cov@test.com", passwordEncoder.encode("p"), Role.CANDIDATE));
        candToken = jwtService.generateToken(candUser);
    }

    @Nested
    @DisplayName("GET /api/tasks/skills/coverage Tests")
    class SkillCoverageEndpointTests {

        @Test
        @DisplayName("Should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Should return 403 when authenticated as CANDIDATE or EMPLOYEE")
        void shouldReturn403WhenCandidateOrEmployee() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage").header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/tasks/skills/coverage").header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should return 200 when authenticated as MANAGER or ADMIN; 403 for HR")
        void shouldReturn200WhenAuthorized() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage").header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/tasks/skills/coverage").header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].skillName", is("Java")))
                    .andExpect(jsonPath("$[0].coverageStatus", is("UNCOVERED")));

            mockMvc.perform(get("/api/tasks/skills/coverage").header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Should return 400 when capacityThreshold is negative")
        void shouldReturn400WhenThresholdNegative() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("capacityThreshold", "-5"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Should return 400 when coverageStatus is invalid")
        void shouldReturn400WhenCoverageStatusInvalid() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("coverageStatus", "NON_EXISTENT_STATUS"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("GET /api/tasks/skills/coverage/summary Tests")
    class SkillCoverageSummaryEndpointTests {

        @Test
        @DisplayName("Should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage/summary"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Should return 403 when authenticated as EMPLOYEE")
        void shouldReturn403WhenEmployee() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage/summary").header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should return 200 with summary metrics when authorized")
        void shouldReturn200WithSummaryMetrics() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage/summary").header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalActiveTasks", is(1)))
                    .andExpect(jsonPath("$.totalActiveTasksWithSkills", is(1)))
                    .andExpect(jsonPath("$.totalUniqueSkillsDemanded", is(1)))
                    .andExpect(jsonPath("$.uncoveredSkillsCount", is(1)))
                    .andExpect(jsonPath("$.unstaffableTasksCount", is(1)))
                    .andExpect(jsonPath("$.unstaffableTasksPercentage", is(100.0)));
        }

        @Test
        @DisplayName("Should return 400 when capacityThreshold is negative")
        void shouldReturn400WhenThresholdNegative() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage/summary")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("capacityThreshold", "-1"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("GET /api/tasks/skills/coverage/{skillId} Tests")
    class SkillCoverageDetailEndpointTests {

        @Test
        @DisplayName("Should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage/" + testSkill.getId()))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Should return 404 when skillId does not exist")
        void shouldReturn404WhenSkillNotFound() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage/999999").header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("Should distinguish route /coverage/summary from /coverage/{skillId}")
        void shouldDistinguishSummaryFromDetailRoute() throws Exception {
            mockMvc.perform(get("/api/tasks/skills/coverage/summary").header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalActiveTasks").exists());

            mockMvc.perform(get("/api/tasks/skills/coverage/" + testSkill.getId()).header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.skillId", is(testSkill.getId().intValue())))
                    .andExpect(jsonPath("$.demandingTasks").exists());
        }

        @Test
        @DisplayName("Should return full detail with demanding tasks and supplying employees")
        void shouldReturnFullDetail() throws Exception {
            userSkillRepository.saveAndFlush(new UserSkill(employeeUser, testSkill, 4));

            mockMvc.perform(get("/api/tasks/skills/coverage/" + testSkill.getId()).header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.skillId", is(testSkill.getId().intValue())))
                    .andExpect(jsonPath("$.demandedTaskCount", is(1)))
                    .andExpect(jsonPath("$.demandingTasks", hasSize(1)))
                    .andExpect(jsonPath("$.demandingTasks[0].taskId", is(testTask.getId().intValue())))
                    .andExpect(jsonPath("$.demandingTasks[0].requiredProficiency", is(3)))
                    .andExpect(jsonPath("$.supplyingEmployees", hasSize(1)))
                    .andExpect(jsonPath("$.supplyingEmployees[0].employeeId", is(employeeUser.getId().intValue())))
                    .andExpect(jsonPath("$.supplyingEmployees[0].meetsRequirement", is(true)))
                    .andExpect(jsonPath("$.coverageStatus", is("FULL_COVERAGE")));
        }
    }

    @Nested
    @DisplayName("GET /api/tasks/unstaffable Tests")
    class UnstaffableTasksEndpointTests {

        @Test
        @DisplayName("Should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/tasks/unstaffable"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Should return 403 when authenticated as EMPLOYEE")
        void shouldReturn403WhenEmployee() throws Exception {
            mockMvc.perform(get("/api/tasks/unstaffable").header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should return 200 with unstaffable tasks list when authorized")
        void shouldReturn200WithUnstaffableTasks() throws Exception {
            mockMvc.perform(get("/api/tasks/unstaffable").header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].taskId", is(testTask.getId().intValue())))
                    .andExpect(jsonPath("$[0].blockingSkills", hasSize(1)))
                    .andExpect(jsonPath("$[0].blockingSkills[0].skillName", is("Java")))
                    .andExpect(jsonPath("$[0].blockingSkills[0].blockReason", is("UNCOVERED")));
        }

        @Test
        @DisplayName("Should filter unstaffable tasks by priority")
        void shouldFilterByPriority() throws Exception {
            mockMvc.perform(get("/api/tasks/unstaffable")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("priority", "HIGH"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));

            mockMvc.perform(get("/api/tasks/unstaffable")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("priority", "LOW"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("Should return 400 when priority is invalid")
        void shouldReturn400WhenPriorityInvalid() throws Exception {
            mockMvc.perform(get("/api/tasks/unstaffable")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("priority", "INVALID_PRIORITY"))
                    .andExpect(status().isBadRequest());
        }
    }
}
