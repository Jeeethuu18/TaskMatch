package com.taskmatch.task.controller;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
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
public class WorkforceCapacityForecastControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User employeeUser;
    private User secondEmployee;
    private User candidateUser;
    private User hrUser;
    private User managerUser;
    private User adminUser;

    private String employeeToken;
    private String candidateToken;
    private String hrToken;
    private String managerToken;
    private String adminToken;

    private Task taskImmediate;
    private Task taskMidTerm;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        userRepository.deleteAll();

        employeeUser = userRepository.saveAndFlush(new User("emp.forecast@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));
        employeeToken = jwtService.generateToken(employeeUser);

        secondEmployee = userRepository.saveAndFlush(new User("emp2.forecast@test.com", passwordEncoder.encode("p"), Role.EMPLOYEE));

        candidateUser = userRepository.saveAndFlush(new User("cand.forecast@test.com", passwordEncoder.encode("p"), Role.CANDIDATE));
        candidateToken = jwtService.generateToken(candidateUser);

        hrUser = userRepository.saveAndFlush(new User("hr.forecast@test.com", passwordEncoder.encode("p"), Role.HR));
        hrToken = jwtService.generateToken(hrUser);

        managerUser = userRepository.saveAndFlush(new User("mgr.forecast@test.com", passwordEncoder.encode("p"), Role.MANAGER));
        managerToken = jwtService.generateToken(managerUser);

        adminUser = userRepository.saveAndFlush(new User("admin.forecast@test.com", passwordEncoder.encode("p"), Role.ADMIN));
        adminToken = jwtService.generateToken(adminUser);

        // Immediate horizon task: 15h, due in 3 days
        taskImmediate = taskRepository.saveAndFlush(new Task("Immediate Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 15, LocalDate.now().plusDays(3)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(taskImmediate, employeeUser));

        // Mid term task: 20h, due in 20 days
        taskMidTerm = taskRepository.saveAndFlush(new Task("MidTerm Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 20, LocalDate.now().plusDays(20)));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(taskMidTerm, employeeUser));
    }

    // ==========================================
    // 1. Security Matrix Tests
    // ==========================================

    @Test
    @DisplayName("GET /api/tasks/capacity/forecast - Security matrix: 401 unauth, 403 EMPLOYEE/CANDIDATE, 200 HR/MANAGER/ADMIN")
    void forecast_securityMatrix() throws Exception {
        mockMvc.perform(get("/api/tasks/capacity/forecast"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/tasks/capacity/forecast")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/capacity/forecast")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/capacity/forecast")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/capacity/forecast")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks/capacity/forecast")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/tasks/capacity/forecast/summary - Security matrix: 401 unauth, 403 EMPLOYEE/CANDIDATE/HR, 200 MANAGER/ADMIN")
    void summary_securityMatrix() throws Exception {
        mockMvc.perform(get("/api/tasks/capacity/forecast/summary"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/tasks/capacity/forecast/summary")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/capacity/forecast/summary")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/capacity/forecast/summary")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/capacity/forecast/summary")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks/capacity/forecast/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/tasks/employee/{employeeId}/capacity/forecast - Security matrix: 401 unauth, 403 EMPLOYEE/CANDIDATE/HR, 200 MANAGER/ADMIN")
    void employeeForecast_securityMatrix() throws Exception {
        String url = "/api/tasks/employee/" + employeeUser.getId() + "/capacity/forecast";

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

    @Test
    @DisplayName("GET /api/tasks/my/capacity/forecast - Security matrix: 401 unauth, 403 CANDIDATE, 200 EMPLOYEE")
    void myForecast_securityMatrix() throws Exception {
        mockMvc.perform(get("/api/tasks/my/capacity/forecast"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/tasks/my/capacity/forecast")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/tasks/my/capacity/forecast")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk());
    }

    // ==========================================
    // 2. JSON Structure & Business Logic Tests
    // ==========================================

    @Test
    @DisplayName("GET /api/tasks/capacity/forecast returns list of forecasts with expected JSON fields")
    void forecast_returnsExpectedJson() throws Exception {
        mockMvc.perform(get("/api/tasks/capacity/forecast")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())))
                .andExpect(jsonPath("$[0].employeeEmail", is(employeeUser.getEmail())))
                .andExpect(jsonPath("$[0].totalActiveHours", is(35)))
                .andExpect(jsonPath("$[0].totalActiveTasks", is(2)))
                .andExpect(jsonPath("$[0].dailyVelocity", is(3.0)))
                .andExpect(jsonPath("$[0].burnoutRisk", is("BALANCED")))
                .andExpect(jsonPath("$[0].hasOverdueTasks", is(false)))
                .andExpect(jsonPath("$[0].projectedReleaseDate", notNullValue()))
                .andExpect(jsonPath("$[0].daysUntilRelease", is(20)))
                .andExpect(jsonPath("$[0].immediatelyAvailable", is(false)))
                .andExpect(jsonPath("$[0].horizons", hasSize(4)))
                .andExpect(jsonPath("$[0].horizons[0].period", is("IMMEDIATE_7D")))
                .andExpect(jsonPath("$[0].horizons[0].assignedHours", is(15)))
                .andExpect(jsonPath("$[0].horizons[0].assignedTaskCount", is(1)))
                .andExpect(jsonPath("$[0].horizons[0].capacityLimitHours", is(40)))
                .andExpect(jsonPath("$[0].horizons[0].remainingCapacityHours", is(25)))
                .andExpect(jsonPath("$[0].horizons[0].overloaded", is(false)))
                .andExpect(jsonPath("$[0].horizons[2].period", is("MID_TERM_30D")))
                .andExpect(jsonPath("$[0].horizons[2].assignedHours", is(20)))
                .andExpect(jsonPath("$[0].horizons[2].capacityLimitHours", is(80)));
    }

    @Test
    @DisplayName("GET /api/tasks/capacity/forecast/summary returns summary JSON with 4 horizon bandwidths")
    void summary_returnsExpectedJson() throws Exception {
        mockMvc.perform(get("/api/tasks/capacity/forecast/summary")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEmployees", is(2)))
                .andExpect(jsonPath("$.totalActiveTasks", is(2)))
                .andExpect(jsonPath("$.totalActiveHours", is(35)))
                .andExpect(jsonPath("$.criticalCrunchCount", is(0)))
                .andExpect(jsonPath("$.elevatedBurnoutCount", is(0)))
                .andExpect(jsonPath("$.balancedCount", is(1)))
                .andExpect(jsonPath("$.underutilizedCount", is(1)))
                .andExpect(jsonPath("$.horizonBandwidths", hasSize(4)))
                .andExpect(jsonPath("$.horizonBandwidths[0].period", is("IMMEDIATE_7D")))
                .andExpect(jsonPath("$.horizonBandwidths[0].totalDemandedHours", is(15)))
                .andExpect(jsonPath("$.horizonBandwidths[0].totalWorkforceCapacity", is(80)))
                .andExpect(jsonPath("$.horizonBandwidths[0].netBandwidthHours", is(65)))
                .andExpect(jsonPath("$.horizonBandwidths[0].utilizationPercentage", is(18.75)));
    }

    @Test
    @DisplayName("GET /api/tasks/employee/{employeeId}/capacity/forecast returns individual employee forecast")
    void employeeForecast_returnsIndividualForecast() throws Exception {
        mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/capacity/forecast")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeId", is(employeeUser.getId().intValue())))
                .andExpect(jsonPath("$.totalActiveHours", is(35)))
                .andExpect(jsonPath("$.horizons", hasSize(4)));
    }

    @Test
    @DisplayName("GET /api/tasks/my/capacity/forecast resolves current employee from JWT")
    void myCapacityForecast_resolvesAuthenticatedEmployee() throws Exception {
        mockMvc.perform(get("/api/tasks/my/capacity/forecast")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeId", is(employeeUser.getId().intValue())))
                .andExpect(jsonPath("$.employeeEmail", is(employeeUser.getEmail())))
                .andExpect(jsonPath("$.totalActiveHours", is(35)));
    }

    @Test
    @DisplayName("Filtering: burnoutRisk and horizon query parameters work properly")
    void forecast_filtering() throws Exception {
        // Matching burnoutRisk=BALANCED -> returns employeeUser
        mockMvc.perform(get("/api/tasks/capacity/forecast")
                        .param("burnoutRisk", "BALANCED")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())));

        // Non-matching burnoutRisk=CRITICAL_CRUNCH -> returns empty
        mockMvc.perform(get("/api/tasks/capacity/forecast")
                        .param("burnoutRisk", "CRITICAL_CRUNCH")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Matching horizon=MID_TERM_30D -> returns employeeUser
        mockMvc.perform(get("/api/tasks/capacity/forecast")
                        .param("horizon", "MID_TERM_30D")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())));

        // Non-matching horizon=SHORT_TERM_14D -> returns empty (secondEmployee has 0 tasks, not overloaded)
        mockMvc.perform(get("/api/tasks/capacity/forecast")
                        .param("horizon", "SHORT_TERM_14D")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("Validation: negative capacityThreshold returns 400")
    void validation_negativeCapacityThreshold_returns400() throws Exception {
        mockMvc.perform(get("/api/tasks/capacity/forecast")
                        .param("capacityThreshold", "-1")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/tasks/capacity/forecast/summary")
                        .param("capacityThreshold", "-1")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/capacity/forecast")
                        .param("capacityThreshold", "-1")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/tasks/my/capacity/forecast")
                        .param("capacityThreshold", "-1")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Error handling: non-existent employee ID returns 404")
    void employeeForecast_nonExistentEmployee_returns404() throws Exception {
        mockMvc.perform(get("/api/tasks/employee/999999/capacity/forecast")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Error handling: non-employee user ID returns 400")
    void employeeForecast_nonEmployeeUser_returns400() throws Exception {
        mockMvc.perform(get("/api/tasks/employee/" + candidateUser.getId() + "/capacity/forecast")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isBadRequest());
    }
}
