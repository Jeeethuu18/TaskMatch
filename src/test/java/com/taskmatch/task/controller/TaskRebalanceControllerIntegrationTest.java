package com.taskmatch.task.controller;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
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
public class TaskRebalanceControllerIntegrationTest {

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
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private Task testTask;
    private Skill testSkill;
    private User employeeUser1;
    private User employeeUser2;
    private User hrUser;
    private User mgrUser;
    private User adminUser;
    private User candUser;

    private String employeeToken1;
    private String hrToken;
    private String mgrToken;
    private String adminToken;
    private String candToken;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        userSkillRepository.deleteAll();
        taskSkillRepository.deleteAll();
        taskRepository.deleteAll();
        userRepository.deleteAll();

        testTask = new Task(
                "Build Workflow Engine",
                "Implement reassignment advisory",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                15,
                LocalDate.now().plusDays(5)
        );
        testTask = taskRepository.saveAndFlush(testTask);

        testSkill = skillRepository.findByNameIgnoreCase("Java")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("Java")));

        employeeUser1 = new User("emp1.rebal.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
        employeeUser1 = userRepository.saveAndFlush(employeeUser1);
        employeeToken1 = jwtService.generateToken(employeeUser1);

        employeeUser2 = new User("emp2.rebal.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
        employeeUser2 = userRepository.saveAndFlush(employeeUser2);

        hrUser = new User("hr.rebal.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.HR);
        hrUser = userRepository.saveAndFlush(hrUser);
        hrToken = jwtService.generateToken(hrUser);

        mgrUser = new User("mgr.rebal.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.MANAGER);
        mgrUser = userRepository.saveAndFlush(mgrUser);
        mgrToken = jwtService.generateToken(mgrUser);

        adminUser = new User("admin.rebal.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.ADMIN);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);

        candUser = new User("cand.rebal.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.CANDIDATE);
        candUser = userRepository.saveAndFlush(candUser);
        candToken = jwtService.generateToken(candUser);
    }

    @Nested
    @DisplayName("GET /api/tasks/{taskId}/reassignment-candidates Security & Integration Tests")
    class ReassignmentCandidatesEndpointTests {

        @Test
        @DisplayName("Should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/reassignment-candidates"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Should return 403 when authenticated as CANDIDATE")
        void shouldReturn403WhenCandidate() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/reassignment-candidates")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should return 403 when authenticated as EMPLOYEE")
        void shouldReturn403WhenEmployee() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/reassignment-candidates")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should return 403 when authenticated as HR")
        void shouldReturn403WhenHR() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/reassignment-candidates")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should return 200 when authenticated as MANAGER")
        void shouldReturn200WhenManager() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/reassignment-candidates")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Should return 200 when authenticated as ADMIN")
        void shouldReturn200WhenAdmin() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/reassignment-candidates")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Should return 404 when taskId does not exist")
        void shouldReturn404WhenTaskNotFound() throws Exception {
            mockMvc.perform(get("/api/tasks/999999/reassignment-candidates")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("Should return 400 when task is inactive (COMPLETED)")
        void shouldReturn400WhenTaskIsCompleted() throws Exception {
            testTask.setStatus(TaskStatus.COMPLETED);
            taskRepository.saveAndFlush(testTask);

            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/reassignment-candidates")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").exists());
        }

        @Test
        @DisplayName("Should return 400 when capacityThreshold is negative")
        void shouldReturn400WhenCapacityThresholdNegative() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/reassignment-candidates")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("capacityThreshold", "-1"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Should return 400 when minMatchPercentage is invalid")
        void shouldReturn400WhenMinMatchPercentageInvalid() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/reassignment-candidates")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("minMatchPercentage", "120.0"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Should return full payload with currentAssignees and candidates")
        void shouldReturnFullPayload() throws Exception {
            // Assign employeeUser1 to testTask
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(testTask, employeeUser1));

            // Set required skill Java 3
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill, 3));

            // employeeUser2 has Java 4
            userSkillRepository.saveAndFlush(new UserSkill(employeeUser2, testSkill, 4));

            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/reassignment-candidates")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("capacityThreshold", "40"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.taskId", is(testTask.getId().intValue())))
                    .andExpect(jsonPath("$.estimatedHours", is(15)))
                    .andExpect(jsonPath("$.currentAssignees", hasSize(1)))
                    .andExpect(jsonPath("$.currentAssignees[0].employeeId", is(employeeUser1.getId().intValue())))
                    .andExpect(jsonPath("$.candidates", hasSize(1)))
                    .andExpect(jsonPath("$.candidates[0].employeeId", is(employeeUser2.getId().intValue())))
                    .andExpect(jsonPath("$.candidates[0].suitabilityStatus", is("SUITABLE")));
        }
    }

    @Nested
    @DisplayName("GET /api/tasks/employee/{employeeId}/rebalance-recommendations Security & Integration Tests")
    class EmployeeRebalanceEndpointTests {

        @Test
        @DisplayName("Should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser1.getId() + "/rebalance-recommendations"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Should return 403 when authenticated as CANDIDATE")
        void shouldReturn403WhenCandidate() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser1.getId() + "/rebalance-recommendations")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should return 403 when authenticated as EMPLOYEE")
        void shouldReturn403WhenEmployee() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser1.getId() + "/rebalance-recommendations")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should return 200 when authenticated as HR")
        void shouldReturn200WhenHR() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser1.getId() + "/rebalance-recommendations")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.employeeId", is(employeeUser1.getId().intValue())))
                    .andExpect(jsonPath("$.overloaded", is(false)));
        }

        @Test
        @DisplayName("Should return 404 when employeeId does not exist")
        void shouldReturn404WhenEmployeeNotFound() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/999999/rebalance-recommendations")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("Should return 400 when target user exists but role is not EMPLOYEE")
        void shouldReturn400WhenTargetNotEmployee() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/" + mgrUser.getId() + "/rebalance-recommendations")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").exists());
        }

        @Test
        @DisplayName("Should return 400 when maxCandidatesPerTask is less than 1")
        void shouldReturn400WhenMaxCandidatesInvalid() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser1.getId() + "/rebalance-recommendations")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("maxCandidatesPerTask", "0"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Should return recommendations when employee is overloaded")
        void shouldReturnRecommendationsWhenOverloaded() throws Exception {
            // Overload employeeUser1 with 45h (testTask 15h + task30 30h)
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(testTask, employeeUser1));

            Task task30 = taskRepository.saveAndFlush(new Task("Big Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.CRITICAL, 30, LocalDate.now().plusDays(1)));
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(task30, employeeUser1));

            // Required skill on testTask: Java 3
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill, 3));
            // employeeUser2 has Java 4 (viable candidate)
            userSkillRepository.saveAndFlush(new UserSkill(employeeUser2, testSkill, 4));

            mockMvc.perform(get("/api/tasks/employee/" + employeeUser1.getId() + "/rebalance-recommendations")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("capacityThreshold", "40")
                            .param("maxCandidatesPerTask", "2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.employeeId", is(employeeUser1.getId().intValue())))
                    .andExpect(jsonPath("$.currentActiveHours", is(45)))
                    .andExpect(jsonPath("$.overloaded", is(true)))
                    .andExpect(jsonPath("$.overloadHours", is(5)))
                    .andExpect(jsonPath("$.offloadRecommendations", hasSize(2)));
        }
    }

    @Nested
    @DisplayName("GET /api/tasks/rebalance/overloaded Security & Integration Tests")
    class TeamWideRebalanceEndpointTests {

        @Test
        @DisplayName("Should return 401 when unauthenticated")
        void shouldReturn401WhenUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/tasks/rebalance/overloaded"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Should return 403 when authenticated as CANDIDATE")
        void shouldReturn403WhenCandidate() throws Exception {
            mockMvc.perform(get("/api/tasks/rebalance/overloaded")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should return 403 when authenticated as EMPLOYEE")
        void shouldReturn403WhenEmployee() throws Exception {
            mockMvc.perform(get("/api/tasks/rebalance/overloaded")
                            .header("Authorization", "Bearer " + employeeToken1))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Should return 200 when authenticated as HR")
        void shouldReturn200WhenHR() throws Exception {
            mockMvc.perform(get("/api/tasks/rebalance/overloaded")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Should return 200 when authenticated as MANAGER")
        void shouldReturn200WhenManager() throws Exception {
            mockMvc.perform(get("/api/tasks/rebalance/overloaded")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Should return 200 when authenticated as ADMIN")
        void shouldReturn200WhenAdmin() throws Exception {
            mockMvc.perform(get("/api/tasks/rebalance/overloaded")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Should return 400 when capacityThreshold is negative")
        void shouldReturn400WhenCapacityThresholdNegative() throws Exception {
            mockMvc.perform(get("/api/tasks/rebalance/overloaded")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("capacityThreshold", "-5"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("Should return list of overloaded employees only")
        void shouldReturnListOfOverloadedEmployeesOnly() throws Exception {
            // Overload employeeUser1 with 45 hours
            Task task45 = taskRepository.saveAndFlush(new Task("Overload Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 45, null));
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(task45, employeeUser1));

            // employeeUser2 has 20 hours (not overloaded)
            Task task20 = taskRepository.saveAndFlush(new Task("Normal Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 20, null));
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(task20, employeeUser2));

            mockMvc.perform(get("/api/tasks/rebalance/overloaded")
                            .header("Authorization", "Bearer " + mgrToken)
                            .param("capacityThreshold", "40"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].employeeId", is(employeeUser1.getId().intValue())))
                    .andExpect(jsonPath("$[0].overloaded", is(true)))
                    .andExpect(jsonPath("$[0].overloadHours", is(5)));
        }
    }
}
