package com.taskmatch.task.controller;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class TaskDeliveryRiskControllerIntegrationTest {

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
    private ProjectRepository projectRepository;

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

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskSkillRepository.deleteAll();
        userSkillRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        skillRepository.deleteAll();
        userRepository.deleteAll();

        employeeUser = userRepository.saveAndFlush(new User("emp.risk@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        employeeToken = jwtService.generateToken(employeeUser);

        User candidateUser = userRepository.saveAndFlush(new User("cand.risk@test.com", passwordEncoder.encode("p"), Role.CANDIDATE));
        candidateToken = jwtService.generateToken(candidateUser);

        User hrUser = userRepository.saveAndFlush(new User("hr.risk@test.com", passwordEncoder.encode("p"), Role.HR));
        hrToken = jwtService.generateToken(hrUser);

        User managerUser = userRepository.saveAndFlush(new User("mgr.risk@test.com", passwordEncoder.encode("p"), Role.MANAGER));
        managerToken = jwtService.generateToken(managerUser);

        User adminUser = userRepository.saveAndFlush(new User("admin.risk@test.com", passwordEncoder.encode("p"), Role.ADMIN));
        adminToken = jwtService.generateToken(adminUser);

        Project project = projectRepository.saveAndFlush(new Project("Manager Risk Project", "Description", managerUser));

        activeTask = taskRepository.saveAndFlush(new Task(
                "Active Risk Task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                15,
                LocalDate.now().plusDays(2), // Imminent
                project
        ));

        completedTask = taskRepository.saveAndFlush(new Task(
                "Completed Task",
                "Description",
                TaskStatus.COMPLETED,
                TaskPriority.LOW,
                5,
                LocalDate.now().minusDays(5),
                project
        ));
    }

    @Test
    @DisplayName("GET /api/tasks/delivery-risk - Security matrix: 401 unauth, 403 EMPLOYEE/CANDIDATE, 200 HR/MANAGER/ADMIN")
    void deliveryRisk_securityMatrix() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/tasks/delivery-risk"))
                .andExpect(status().isUnauthorized());

        // CANDIDATE -> 403
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        // EMPLOYEE -> 403
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        // HR -> 403
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());

        // MANAGER -> 200
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());

        // ADMIN -> 200
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/tasks/delivery-risk/summary - Security matrix: 401 unauth, 403 CANDIDATE/EMPLOYEE/HR, 200 MANAGER/ADMIN")
    void deliveryRiskSummary_securityMatrix() throws Exception {
        mockMvc.perform(get("/api/tasks/delivery-risk/summary"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk - Security matrix: 401 unauth, 403 CANDIDATE/EMPLOYEE/HR, 200 MANAGER/ADMIN")
    void taskDeliveryRisk_securityMatrix() throws Exception {
        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/tasks/delivery-risk returns expected JSON structure and active tasks")
    void deliveryRisk_returnsExpectedJson() throws Exception {
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(activeTask, employeeUser));

        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].taskId", is(activeTask.getId().intValue())))
                .andExpect(jsonPath("$[0].taskTitle", is("Active Risk Task")))
                .andExpect(jsonPath("$[0].taskStatus", is("TODO")))
                .andExpect(jsonPath("$[0].taskPriority", is("HIGH")))
                .andExpect(jsonPath("$[0].estimatedHours", is(15)))
                .andExpect(jsonPath("$[0].assigned", is(true)))
                .andExpect(jsonPath("$[0].assignees", hasSize(1)))
                .andExpect(jsonPath("$[0].assignees[0].employeeId", is(employeeUser.getId().intValue())))
                .andExpect(jsonPath("$[0].assignees[0].email", is(employeeUser.getEmail())))
                .andExpect(jsonPath("$[0].riskLevel", is("MEDIUM")))
                .andExpect(jsonPath("$[0].riskFactors[0]", is("DEADLINE_IMMINENT")));
    }

    @Test
    @DisplayName("GET /api/tasks/delivery-risk/summary returns expected summary metrics JSON")
    void deliveryRiskSummary_returnsExpectedMetrics() throws Exception {
        mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalActiveTasks", is(1)))
                .andExpect(jsonPath("$.criticalRiskTasksCount", is(0)))
                .andExpect(jsonPath("$.highRiskTasksCount", is(1)))
                .andExpect(jsonPath("$.mediumRiskTasksCount", is(0)))
                .andExpect(jsonPath("$.lowRiskTasksCount", is(0)))
                .andExpect(jsonPath("$.healthIndexScore", is(0.0)))
                .andExpect(jsonPath("$.overdueTasksCount", is(0)))
                .andExpect(jsonPath("$.unassignedAtRiskTasksCount", is(1)));
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk returns detailed risk assessment for single task")
    void taskDeliveryRisk_returnsDetailedEvaluation() throws Exception {
        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId", is(activeTask.getId().intValue())))
                .andExpect(jsonPath("$.taskTitle", is("Active Risk Task")))
                .andExpect(jsonPath("$.assigned", is(false)))
                .andExpect(jsonPath("$.riskLevel", is("HIGH")));
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk returns 404 for non-existent task")
    void taskDeliveryRisk_nonExistentTask_returns404() throws Exception {
        mockMvc.perform(get("/api/tasks/999999/delivery-risk")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/tasks/{taskId}/delivery-risk returns 400 for inactive task (COMPLETED)")
    void taskDeliveryRisk_inactiveTask_returns400() throws Exception {
        mockMvc.perform(get("/api/tasks/" + completedTask.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Validation: negative capacityThreshold returns 400")
    void validation_negativeCapacityThreshold_returns400() throws Exception {
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .param("capacityThreshold", "-5")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Validation: zero or negative imminentDueDays returns 400")
    void validation_invalidImminentDueDays_returns400() throws Exception {
        mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                        .param("imminentDueDays", "0")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Filtering by riskLevel, priority, and assigned works via query parameters")
    void deliveryRisk_filteringQueryParams() throws Exception {
        // Create second task: assigned, LOW risk
        Task lowTask = taskRepository.saveAndFlush(new Task("Low Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 5, LocalDate.now().plusDays(20), activeTask.getProject()));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(lowTask, employeeUser));

        // Filter riskLevel=LOW
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .param("riskLevel", "LOW")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].taskId", is(lowTask.getId().intValue())));

        // Filter assigned=false
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .param("assigned", "false")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].taskId", is(activeTask.getId().intValue())));

        // Filter priority=HIGH
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .param("priority", "HIGH")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].taskId", is(activeTask.getId().intValue())));
    }

    @Test
    @DisplayName("Delivery risk cross-manager isolation and admin system-wide scope verification")
    void deliveryRisk_crossManagerIsolationAndAdminScope() throws Exception {
        // Manager 2 and project
        User managerUser2 = userRepository.saveAndFlush(new User("mgr2.risk@test.com", passwordEncoder.encode("p"), Role.MANAGER));
        String managerToken2 = jwtService.generateToken(managerUser2);
        Project project2 = projectRepository.saveAndFlush(new Project("Manager 2 Project", "Description", managerUser2));
        Task mgr2Task = taskRepository.saveAndFlush(new Task(
                "Manager 2 Task",
                "Description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                10,
                LocalDate.now().plusDays(5),
                project2
        ));

        // 1. Manager 1 cannot retrieve risk for Manager 2's task -> 403
        mockMvc.perform(get("/api/tasks/" + mgr2Task.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isForbidden());

        // 2. Manager 2 cannot retrieve risk for Manager 1's task -> 403
        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + managerToken2))
                .andExpect(status().isForbidden());

        // 3. Manager 2 can retrieve own task risk -> 200
        mockMvc.perform(get("/api/tasks/" + mgr2Task.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + managerToken2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId", is(mgr2Task.getId().intValue())));

        // 4. Admin can retrieve either task risk -> 200
        mockMvc.perform(get("/api/tasks/" + activeTask.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId", is(activeTask.getId().intValue())));
        mockMvc.perform(get("/api/tasks/" + mgr2Task.getId() + "/delivery-risk")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId", is(mgr2Task.getId().intValue())));

        // 5. GET /api/tasks/delivery-risk list scoping:
        // Manager 1 sees only activeTask (1 item)
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].taskId", is(activeTask.getId().intValue())));

        // Manager 2 sees only mgr2Task (1 item)
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .header("Authorization", "Bearer " + managerToken2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].taskId", is(mgr2Task.getId().intValue())));

        // Admin sees both tasks system-wide (2 items)
        mockMvc.perform(get("/api/tasks/delivery-risk")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // 6. GET /api/tasks/delivery-risk/summary scoping:
        // Manager 1 sees totalActiveTasks = 1
        mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalActiveTasks", is(1)));

        // Manager 2 sees totalActiveTasks = 1
        mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                        .header("Authorization", "Bearer " + managerToken2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalActiveTasks", is(1)));

        // Admin sees totalActiveTasks = 2
        mockMvc.perform(get("/api/tasks/delivery-risk/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalActiveTasks", is(2)));
    }
}
