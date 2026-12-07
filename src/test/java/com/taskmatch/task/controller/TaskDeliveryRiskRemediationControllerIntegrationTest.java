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
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class TaskDeliveryRiskRemediationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private TaskSkillRepository taskSkillRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private String employeeToken;
    private String candidateToken;
    private String hrToken;
    private String managerToken;
    private String adminToken;

    private Task activeTask;
    private Task completedTask;
    private User employeeUser;
    private User otherEmployee;
    private User candidateUser;
    private Skill javaSkill;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskSkillRepository.deleteAll();
        userSkillRepository.deleteAll();
        taskRepository.deleteAll();
        skillRepository.deleteAll();
        userRepository.deleteAll();

        employeeUser = userRepository.saveAndFlush(new User("emp.remed@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        employeeToken = jwtService.generateToken(employeeUser);

        otherEmployee = userRepository.saveAndFlush(new User("other.emp.remed@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));

        candidateUser = userRepository.saveAndFlush(new User("cand.remed@test.com", passwordEncoder.encode("p"), Role.CANDIDATE));
        candidateToken = jwtService.generateToken(candidateUser);

        User hrUser = userRepository.saveAndFlush(new User("hr.remed@test.com", passwordEncoder.encode("p"), Role.HR));
        hrToken = jwtService.generateToken(hrUser);

        User managerUser = userRepository.saveAndFlush(new User("mgr.remed@test.com", passwordEncoder.encode("p"), Role.MANAGER));
        managerToken = jwtService.generateToken(managerUser);

        User adminUser = userRepository.saveAndFlush(new User("admin.remed@test.com", passwordEncoder.encode("p"), Role.ADMIN));
        adminToken = jwtService.generateToken(adminUser);

        javaSkill = skillRepository.saveAndFlush(new Skill("Java"));

        // activeTask requires Java level 3, 15h, due in 2 days (imminent) -> HIGH risk when unassigned
        activeTask = taskRepository.saveAndFlush(new Task(
                "Active Critical Project",
                "Remediation test task",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                15,
                LocalDate.now().plusDays(2)
        ));
        taskSkillRepository.saveAndFlush(new TaskSkill(activeTask, javaSkill, 3));

        // employeeUser has Java level 4 (fully qualified)
        userSkillRepository.saveAndFlush(new UserSkill(employeeUser, javaSkill, 4));

        completedTask = taskRepository.saveAndFlush(new Task(
                "Completed Task",
                "Done task",
                TaskStatus.COMPLETED,
                TaskPriority.LOW,
                5,
                LocalDate.now().minusDays(5)
        ));
    }

    // ==========================================
    // 1. Security Matrix Tests
    // ==========================================

    @Test
    @DisplayName("GET /api/tasks/delivery-risk/remediation - Security matrix: 401 unauth, 403 EMPLOYEE/CANDIDATE, 200 HR/MANAGER/ADMIN")
    void getRemediationPlans_securityMatrix() throws Exception {
        mockMvc.perform(get("/api/tasks/delivery-risk/remediation"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/remediation - Security matrix: 401 unauth, 403 EMPLOYEE/CANDIDATE/HR, 200 MANAGER/ADMIN")
    void getTaskRemediationPlan_securityMatrix() throws Exception {
        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/remediation"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/simulate - Security matrix: 401 unauth, 403 EMPLOYEE/CANDIDATE/HR, 200 MANAGER/ADMIN")
    void simulateStaffingRemediation_securityMatrix() throws Exception {
        String url = "/api/tasks/" + activeTask.getId() + "/delivery-risk/simulate?targetEmployeeId=" + employeeUser.getId();

        mockMvc.perform(get(url))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(url)
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(url)
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(url)
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(url)
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get(url)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    // ==========================================
    // 2. Portfolio Remediation Plans & Filtering
    // ==========================================

    @Test
    @DisplayName("GET /api/tasks/delivery-risk/remediation returns list of plans with expected JSON fields")
    void getRemediationPlans_returnsExpectedJson() throws Exception {
        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].taskId", is(activeTask.getId().intValue())))
                .andExpect(jsonPath("$[0].taskTitle", is("Active Critical Project")))
                .andExpect(jsonPath("$[0].currentRiskLevel", is("HIGH")))
                .andExpect(jsonPath("$[0].primaryStrategy", is("ASSIGN_AVAILABLE_CANDIDATE")))
                .andExpect(jsonPath("$[0].feasibility", is("IMMEDIATE_ACTION_AVAILABLE")))
                .andExpect(jsonPath("$[0].remediationOptions", hasSize(3)))
                .andExpect(jsonPath("$[0].remediationOptions[0].recommendedEmployeeId", is(employeeUser.getId().intValue())))
                .andExpect(jsonPath("$[0].remediationOptions[0].strategy", is("ASSIGN_AVAILABLE_CANDIDATE")))
                .andExpect(jsonPath("$[0].remediationOptions[0].projectedTaskRisk", is("MEDIUM")));
    }

    @Test
    @DisplayName("GET /api/tasks/delivery-risk/remediation filters by riskLevel and strategy")
    void getRemediationPlans_filtering() throws Exception {
        // Matching riskLevel=HIGH
        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .param("riskLevel", "HIGH")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Non-matching riskLevel=LOW
        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .param("riskLevel", "LOW")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Matching strategy=ASSIGN_AVAILABLE_CANDIDATE
        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .param("remediationStrategy", "ASSIGN_AVAILABLE_CANDIDATE")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Non-matching strategy=REASSIGN_TO_QUALIFIED_CANDIDATE
        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .param("remediationStrategy", "REASSIGN_TO_QUALIFIED_CANDIDATE")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("GET /api/tasks/delivery-risk/remediation parameter validations return 400")
    void getRemediationPlans_validations() throws Exception {
        // Negative capacityThreshold
        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .param("capacityThreshold", "-1")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());

        // Zero imminentDueDays
        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .param("imminentDueDays", "0")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());

        // Zero maxOptionsPerTask
        mockMvc.perform(get("/api/tasks/delivery-risk/remediation")
                        .param("maxOptionsPerTask", "0")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());
    }

    // ==========================================
    // 3. Single Task Remediation Plan
    // ==========================================

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/remediation returns detailed plan for single task")
    void getTaskRemediationPlan_returnsPlan() throws Exception {
        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId", is(activeTask.getId().intValue())))
                .andExpect(jsonPath("$.taskTitle", is("Active Critical Project")))
                .andExpect(jsonPath("$.currentRiskLevel", is("HIGH")))
                .andExpect(jsonPath("$.primaryStrategy", is("ASSIGN_AVAILABLE_CANDIDATE")))
                .andExpect(jsonPath("$.feasibility", is("IMMEDIATE_ACTION_AVAILABLE")))
                .andExpect(jsonPath("$.remediationOptions", hasSize(3)));
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/remediation returns 404 for non-existent task")
    void getTaskRemediationPlan_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/tasks/999999/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/remediation returns 400 for completed/inactive task")
    void getTaskRemediationPlan_inactiveTask_returns400() throws Exception {
        mockMvc.perform(get("/api/tasks/" + completedTask.getId() + "/delivery-risk/remediation")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/remediation validates parameters with 400")
    void getTaskRemediationPlan_validations() throws Exception {
        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/remediation")
                        .param("capacityThreshold", "-10")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/remediation")
                        .param("imminentDueDays", "-1")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/remediation")
                        .param("maxOptionsPerTask", "0")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());
    }

    // ==========================================
    // 4. Staffing Remediation Simulation
    // ==========================================

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/simulate simulates assigning unassigned task to target")
    void simulateStaffingRemediation_unassignedSuccess() throws Exception {
        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/simulate")
                        .param("targetEmployeeId", employeeUser.getId().toString())
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId", is(activeTask.getId().intValue())))
                .andExpect(jsonPath("$.targetEmployeeId", is(employeeUser.getId().intValue())))
                .andExpect(jsonPath("$.targetEmployeeEmail", is(employeeUser.getEmail())))
                .andExpect(jsonPath("$.baselineRiskLevel", is("HIGH")))
                .andExpect(jsonPath("$.targetBaselineHours", is(0)))
                .andExpect(jsonPath("$.simulatedRiskLevel", is("MEDIUM")))
                .andExpect(jsonPath("$.targetSimulatedHours", is(15)));
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/simulate simulates reassignment from source to target")
    void simulateStaffingRemediation_reassignmentWithSourceSuccess() throws Exception {
        // Assign task to otherEmployee
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(activeTask, otherEmployee));

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/simulate")
                        .param("targetEmployeeId", employeeUser.getId().toString())
                        .param("sourceEmployeeId", otherEmployee.getId().toString())
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId", is(activeTask.getId().intValue())))
                .andExpect(jsonPath("$.targetEmployeeId", is(employeeUser.getId().intValue())))
                .andExpect(jsonPath("$.sourceEmployeeId", is(otherEmployee.getId().intValue())))
                .andExpect(jsonPath("$.sourceEmployeeEmail", is(otherEmployee.getEmail())))
                .andExpect(jsonPath("$.sourceBaselineHours", is(15)))
                .andExpect(jsonPath("$.sourceSimulatedHours", is(0)))
                .andExpect(jsonPath("$.targetSimulatedHours", is(15)));
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/simulate returns 400 when sourceEmployeeId is missing on multi-assignee task")
    void simulateStaffingRemediation_multiAssigneeMissingSource_returns400() throws Exception {
        // Assign to both employeeUser and otherEmployee
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(activeTask, employeeUser));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(activeTask, otherEmployee));

        // Create a 3rd employee as target
        User thirdEmployee = userRepository.saveAndFlush(new User("emp3@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/simulate")
                        .param("targetEmployeeId", thirdEmployee.getId().toString())
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/simulate returns 404 for non-existent task")
    void simulateStaffingRemediation_nonExistentTask_returns404() throws Exception {
        mockMvc.perform(get("/api/tasks/999999/delivery-risk/simulate")
                        .param("targetEmployeeId", employeeUser.getId().toString())
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/simulate returns 404 for non-existent target employee")
    void simulateStaffingRemediation_nonExistentTarget_returns404() throws Exception {
        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/simulate")
                        .param("targetEmployeeId", "999999")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/simulate returns 400 when target user is not an EMPLOYEE")
    void simulateStaffingRemediation_targetNotEmployee_returns400() throws Exception {
        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/simulate")
                        .param("targetEmployeeId", candidateUser.getId().toString())
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/simulate returns 400 for completed/inactive task")
    void simulateStaffingRemediation_inactiveTask_returns400() throws Exception {
        mockMvc.perform(get("/api/tasks/" + completedTask.getId() + "/delivery-risk/simulate")
                        .param("targetEmployeeId", employeeUser.getId().toString())
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk/simulate validates thresholds returning 400")
    void simulateStaffingRemediation_validatesThresholds() throws Exception {
        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/simulate")
                        .param("targetEmployeeId", employeeUser.getId().toString())
                        .param("capacityThreshold", "-1")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk/simulate")
                        .param("targetEmployeeId", employeeUser.getId().toString())
                        .param("imminentDueDays", "0")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());
    }
}
