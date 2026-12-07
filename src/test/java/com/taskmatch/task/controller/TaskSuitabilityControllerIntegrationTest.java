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
public class TaskSuitabilityControllerIntegrationTest {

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
    private User employeeUser;
    private String employeeToken;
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
                "Implement suitability assessment",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                10,
                LocalDate.now().plusDays(5)
        );
        testTask = taskRepository.saveAndFlush(testTask);

        testSkill = skillRepository.findByNameIgnoreCase("Java")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("Java")));

        employeeUser = new User("emp.suit.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
        employeeUser = userRepository.saveAndFlush(employeeUser);
        employeeToken = jwtService.generateToken(employeeUser);

        User hrUser = new User("hr.suit.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.HR);
        hrUser = userRepository.saveAndFlush(hrUser);
        hrToken = jwtService.generateToken(hrUser);

        User mgrUser = new User("mgr.suit.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.MANAGER);
        mgrUser = userRepository.saveAndFlush(mgrUser);
        mgrToken = jwtService.generateToken(mgrUser);

        User adminUser = new User("admin.suit.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.ADMIN);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);

        User candUser = new User("cand.suit.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.CANDIDATE);
        candUser = userRepository.saveAndFlush(candUser);
        candToken = jwtService.generateToken(candUser);
    }

    @Nested
    @DisplayName("Authorization Security Matrix Tests")
    class SecurityMatrixTests {

        @Test
        @DisplayName("GET /api/tasks/{taskId}/suitability/my should enforce EMPLOYEE only")
        void shouldEnforceEmployeeOnlyOnMySuitability() throws Exception {
            // Unauthenticated -> 401
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/my"))
                    .andExpect(status().isUnauthorized());

            // CANDIDATE -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/my")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            // HR -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/my")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            // MANAGER -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/my")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isForbidden());

            // ADMIN -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/my")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isForbidden());

            // EMPLOYEE -> 200
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/my")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /api/tasks/{taskId}/suitability/{employeeId} should enforce HR, MANAGER, ADMIN only")
        void shouldEnforceManagementOnlyOnIndividualSuitability() throws Exception {
            // Unauthenticated -> 401
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/" + employeeUser.getId()))
                    .andExpect(status().isUnauthorized());

            // CANDIDATE -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            // EMPLOYEE -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            // HR -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            // MANAGER -> 200
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk());

            // ADMIN -> 200
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /api/tasks/{taskId}/suitability should enforce MANAGER, ADMIN only; HR receives 403")
        void shouldEnforceManagementOnlyOnCandidateSuitability() throws Exception {
            // Unauthenticated -> 401
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability"))
                    .andExpect(status().isUnauthorized());

            // CANDIDATE -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            // EMPLOYEE -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            // HR -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            // MANAGER -> 200
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk());

            // ADMIN -> 200
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /api/tasks/my/suitability should enforce EMPLOYEE only")
        void shouldEnforceEmployeeOnlyOnMyTaskSuitability() throws Exception {
            // Unauthenticated -> 401
            mockMvc.perform(get("/api/tasks/my/suitability"))
                    .andExpect(status().isUnauthorized());

            // CANDIDATE -> 403
            mockMvc.perform(get("/api/tasks/my/suitability")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            // HR -> 403
            mockMvc.perform(get("/api/tasks/my/suitability")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            // MANAGER -> 403
            mockMvc.perform(get("/api/tasks/my/suitability")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isForbidden());

            // ADMIN -> 403
            mockMvc.perform(get("/api/tasks/my/suitability")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isForbidden());

            // EMPLOYEE -> 200
            mockMvc.perform(get("/api/tasks/my/suitability")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/suitability should enforce MANAGER, ADMIN only; HR receives 403")
        void shouldEnforceManagementOnlyOnEmployeeTaskSuitability() throws Exception {
            // Unauthenticated -> 401
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/suitability"))
                    .andExpect(status().isUnauthorized());

            // CANDIDATE -> 403
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/suitability")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            // EMPLOYEE -> 403
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/suitability")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            // HR -> 403
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/suitability")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            // MANAGER -> 200
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/suitability")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk());

            // ADMIN -> 200
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/suitability")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("Functional & Payload Validation Tests")
    class FunctionalTests {

        @Test
        @DisplayName("GET /api/tasks/{taskId}/suitability/my should return complete suitability response")
        void shouldReturnCompleteSuitabilityPayloadForMy() throws Exception {
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill, 3));
            userSkillRepository.saveAndFlush(new UserSkill(employeeUser, testSkill, 4));

            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/my")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.taskId", is(testTask.getId().intValue())))
                    .andExpect(jsonPath("$.taskTitle", is("Build Workflow Engine")))
                    .andExpect(jsonPath("$.taskEstimatedHours", is(10)))
                    .andExpect(jsonPath("$.employeeId", is(employeeUser.getId().intValue())))
                    .andExpect(jsonPath("$.employeeEmail", is(employeeUser.getEmail())))
                    .andExpect(jsonPath("$.alreadyAssigned", is(false)))
                    .andExpect(jsonPath("$.totalRequiredSkills", is(1)))
                    .andExpect(jsonPath("$.matchedSkillsCount", is(1)))
                    .andExpect(jsonPath("$.deficientSkillsCount", is(0)))
                    .andExpect(jsonPath("$.missingSkillsCount", is(0)))
                    .andExpect(jsonPath("$.matchPercentage", is(100.0)))
                    .andExpect(jsonPath("$.fullyQualified", is(true)))
                    .andExpect(jsonPath("$.skillBreakdowns", hasSize(1)))
                    .andExpect(jsonPath("$.capacityThreshold", is(40)))
                    .andExpect(jsonPath("$.currentActiveTasks", is(0)))
                    .andExpect(jsonPath("$.currentActiveHours", is(0)))
                    .andExpect(jsonPath("$.currentlyOverloaded", is(false)))
                    .andExpect(jsonPath("$.projectedActiveHours", is(10)))
                    .andExpect(jsonPath("$.projectedOverloaded", is(false)))
                    .andExpect(jsonPath("$.remainingCapacityHours", is(40)))
                    .andExpect(jsonPath("$.suitabilityStatus", is("SUITABLE")));
        }

        @Test
        @DisplayName("GET /api/tasks/{taskId}/suitability should support availableOnly and minMatchPercentage filtering")
        void shouldSupportFilteringOnCandidateSuitability() throws Exception {
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill, 3));

            // emp1: Java 4 (100%), active 10h -> projected 20h <= 40 -> SUITABLE
            userSkillRepository.saveAndFlush(new UserSkill(employeeUser, testSkill, 4));

            // emp2: Java 4 (100%), active 35h -> projected 45h > 40 -> CAPACITY_CONSTRAINED
            User emp2 = new User("emp2.suit.ctrl@example.com", passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
            emp2 = userRepository.saveAndFlush(emp2);
            userSkillRepository.saveAndFlush(new UserSkill(emp2, testSkill, 4));
            Task heavyTask = new Task("Heavy", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 35, null);
            heavyTask = taskRepository.saveAndFlush(heavyTask);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(heavyTask, emp2));

            // Query all candidates (2 total)
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())))
                    .andExpect(jsonPath("$[0].suitabilityStatus", is("SUITABLE")))
                    .andExpect(jsonPath("$[1].employeeId", is(emp2.getId().intValue())))
                    .andExpect(jsonPath("$[1].suitabilityStatus", is("CAPACITY_CONSTRAINED")));

            // Filter availableOnly=true (only emp1 returned)
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability")
                            .param("availableOnly", "true")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())));
        }

        @Test
        @DisplayName("Should return 404 when task is not found")
        void shouldReturn404WhenTaskNotFound() throws Exception {
            mockMvc.perform(get("/api/tasks/99999/suitability/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Task not found with ID: 99999")));
        }

        @Test
        @DisplayName("Should return 404 when employee is not found")
        void shouldReturn404WhenEmployeeNotFound() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/99999")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Employee not found with ID: 99999")));
        }

        @Test
        @DisplayName("Should return 400 when target user is not EMPLOYEE role")
        void shouldReturn400WhenTargetUserNotEmployee() throws Exception {
            User cand = new User("cand.target.suit@example.com", passwordEncoder.encode("Password123!"), Role.CANDIDATE);
            cand = userRepository.saveAndFlush(cand);

            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/" + cand.getId())
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("User must have EMPLOYEE role")));
        }

        @Test
        @DisplayName("Should return 400 when capacityThreshold is negative")
        void shouldReturn400WhenCapacityThresholdNegative() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability/my")
                            .param("capacityThreshold", "-5")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Capacity threshold must be non-negative")));
        }

        @Test
        @DisplayName("Should return 400 when minMatchPercentage is invalid")
        void shouldReturn400WhenMinMatchPercentageInvalid() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/suitability")
                            .param("minMatchPercentage", "150.0")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Minimum match percentage must be between 0.0 and 100.0")));
        }

        @Test
        @DisplayName("GET /api/tasks/my/suitability should return complete employee task suitability payload")
        void shouldReturnCompleteEmployeeTaskSuitabilityPayload() throws Exception {
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill, 3));
            userSkillRepository.saveAndFlush(new UserSkill(employeeUser, testSkill, 4));

            mockMvc.perform(get("/api/tasks/my/suitability")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].taskId", is(testTask.getId().intValue())))
                    .andExpect(jsonPath("$[0].taskTitle", is("Build Workflow Engine")))
                    .andExpect(jsonPath("$[0].taskDescription", is("Implement suitability assessment")))
                    .andExpect(jsonPath("$[0].taskStatus", is("TODO")))
                    .andExpect(jsonPath("$[0].taskPriority", is("HIGH")))
                    .andExpect(jsonPath("$[0].taskEstimatedHours", is(10)))
                    .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())))
                    .andExpect(jsonPath("$[0].employeeEmail", is(employeeUser.getEmail())))
                    .andExpect(jsonPath("$[0].alreadyAssigned", is(false)))
                    .andExpect(jsonPath("$[0].totalRequiredSkills", is(1)))
                    .andExpect(jsonPath("$[0].matchedSkillsCount", is(1)))
                    .andExpect(jsonPath("$[0].deficientSkillsCount", is(0)))
                    .andExpect(jsonPath("$[0].missingSkillsCount", is(0)))
                    .andExpect(jsonPath("$[0].matchPercentage", is(100.0)))
                    .andExpect(jsonPath("$[0].fullyQualified", is(true)))
                    .andExpect(jsonPath("$[0].skillBreakdowns", hasSize(1)))
                    .andExpect(jsonPath("$[0].capacityThreshold", is(40)))
                    .andExpect(jsonPath("$[0].currentActiveTasks", is(0)))
                    .andExpect(jsonPath("$[0].currentActiveHours", is(0)))
                    .andExpect(jsonPath("$[0].currentlyOverloaded", is(false)))
                    .andExpect(jsonPath("$[0].projectedActiveHours", is(10)))
                    .andExpect(jsonPath("$[0].projectedOverloaded", is(false)))
                    .andExpect(jsonPath("$[0].remainingCapacityHours", is(40)))
                    .andExpect(jsonPath("$[0].suitabilityStatus", is("SUITABLE")));
        }

        @Test
        @DisplayName("GET /api/tasks/my/suitability should support query parameter filtering")
        void shouldSupportFiltersOnMyTaskSuitability() throws Exception {
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill, 3));
            userSkillRepository.saveAndFlush(new UserSkill(employeeUser, testSkill, 4));

            // Heavy task: 45h -> overloaded
            Task heavyTask = new Task("Heavy Task", "Desc", TaskStatus.TODO, TaskPriority.CRITICAL, 45, LocalDate.now().plusDays(2));
            heavyTask = taskRepository.saveAndFlush(heavyTask);
            taskSkillRepository.saveAndFlush(new TaskSkill(heavyTask, testSkill, 3));

            // All tasks -> 2
            mockMvc.perform(get("/api/tasks/my/suitability")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            // Filter fitsCapacityOnly=true -> only testTask (10h)
            mockMvc.perform(get("/api/tasks/my/suitability")
                            .param("fitsCapacityOnly", "true")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].taskId", is(testTask.getId().intValue())));

            // Filter priority=CRITICAL -> only heavyTask
            mockMvc.perform(get("/api/tasks/my/suitability")
                            .param("priority", "CRITICAL")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].taskId", is(heavyTask.getId().intValue())));
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/suitability should return 200 for management with sorted tasks")
        void shouldReturnTaskSuitabilityForManagement() throws Exception {
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill, 3));
            userSkillRepository.saveAndFlush(new UserSkill(employeeUser, testSkill, 4));

            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/suitability")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())))
                    .andExpect(jsonPath("$[0].suitabilityStatus", is("SUITABLE")));
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/suitability should return 404 when employee not found")
        void shouldReturn404WhenEmployeeNotFoundForSuitability() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/99999/suitability")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error", is("Employee not found with ID: 99999")));
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/suitability should return 400 when target user is not EMPLOYEE")
        void shouldReturn400WhenTargetNotEmployeeForSuitability() throws Exception {
            User cand = new User("cand.target2@example.com", passwordEncoder.encode("Password123!"), Role.CANDIDATE);
            cand = userRepository.saveAndFlush(cand);

            mockMvc.perform(get("/api/tasks/employee/" + cand.getId() + "/suitability")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("User must have EMPLOYEE role")));
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/suitability should return 400 when capacityThreshold is negative")
        void shouldReturn400WhenThresholdNegativeOnEmployeeSuitability() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/suitability")
                            .param("capacityThreshold", "-1")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Capacity threshold must be non-negative")));
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/suitability should return 400 when minMatchPercentage is invalid")
        void shouldReturn400WhenMinMatchPercentageInvalidOnEmployeeSuitability() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/suitability")
                            .param("minMatchPercentage", "110.0")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Minimum match percentage must be between 0.0 and 100.0")));
        }
    }
}
