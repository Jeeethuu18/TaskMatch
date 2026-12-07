package com.taskmatch.task.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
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
public class TaskSkillMatchControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProjectRepository projectRepository;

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

    private User managerUser;
    private String managerToken;

    private User otherManagerUser;
    private String otherManagerToken;

    private User adminUser;
    private String adminToken;

    private User employeeUser;
    private String employeeToken;

    private Project testProject;
    private Project otherProject;

    private Task testTask;
    private Task otherTask;
    private Task standaloneTask;

    private Skill testSkill1;
    private Skill testSkill2;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        userSkillRepository.deleteAll();
        taskSkillRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        // 1. Create Users
        managerUser = new User("mgr.owner@example.com", passwordEncoder.encode("Password123!"), Role.MANAGER);
        managerUser = userRepository.saveAndFlush(managerUser);
        managerToken = jwtService.generateToken(managerUser);

        otherManagerUser = new User("mgr.other@example.com", passwordEncoder.encode("Password123!"), Role.MANAGER);
        otherManagerUser = userRepository.saveAndFlush(otherManagerUser);
        otherManagerToken = jwtService.generateToken(otherManagerUser);

        adminUser = new User("admin.owner@example.com", passwordEncoder.encode("Password123!"), Role.ADMIN);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);

        employeeUser = new User("emp.match@example.com", passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
        employeeUser = userRepository.saveAndFlush(employeeUser);
        employeeToken = jwtService.generateToken(employeeUser);

        // 2. Create Projects
        testProject = new Project("Alpha Project", "Managed by managerUser", managerUser);
        testProject = projectRepository.saveAndFlush(testProject);

        otherProject = new Project("Beta Project", "Managed by otherManagerUser", otherManagerUser);
        otherProject = projectRepository.saveAndFlush(otherProject);

        // 3. Create Tasks
        testTask = new Task(
                "Build Matching Engine",
                "Implement deterministic skill matching",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                10,
                LocalDate.now().plusDays(5)
        );
        testTask.setProject(testProject);
        testTask = taskRepository.saveAndFlush(testTask);

        otherTask = new Task(
                "Other Manager Task",
                "Belongs to other manager project",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                8,
                LocalDate.now().plusDays(3)
        );
        otherTask.setProject(otherProject);
        otherTask = taskRepository.saveAndFlush(otherTask);

        standaloneTask = new Task(
                "Standalone Task",
                "No project assigned",
                TaskStatus.TODO,
                TaskPriority.LOW,
                4,
                LocalDate.now().plusDays(2)
        );
        standaloneTask.setProject(null);
        standaloneTask = taskRepository.saveAndFlush(standaloneTask);

        // 4. Skills
        testSkill1 = skillRepository.findByNameIgnoreCase("Java")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("Java")));

        testSkill2 = skillRepository.findByNameIgnoreCase("Spring Boot")
                .orElseGet(() -> skillRepository.saveAndFlush(new Skill("Spring Boot")));
    }

    private String createToken(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        User saved = userRepository.saveAndFlush(user);
        return jwtService.generateToken(saved);
    }

    @Nested
    @DisplayName("Security & Authorization Tests")
    class SecurityTests {

        @Test
        @DisplayName("GET /api/tasks/{taskId}/match/my should enforce EMPLOYEE only")
        void shouldEnforceEmployeeOnlyOnMyMatch() throws Exception {
            // Unauthenticated -> 401
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/my"))
                    .andExpect(status().isUnauthorized());

            // EMPLOYEE -> 200
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/my")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk());

            // CANDIDATE -> 403
            String candToken = createToken("cand@example.com", Role.CANDIDATE);
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/my")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            // HR -> 403
            String hrToken = createToken("hr@example.com", Role.HR);
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/my")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            // MANAGER -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/my")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());

            // ADMIN -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/my")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/tasks/{taskId}/match/{employeeId} should enforce object-level ownership for MANAGER and global for ADMIN")
        void shouldEnforceManagementOnlyOnEmployeeMatch() throws Exception {
            // Unauthenticated -> 401
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/" + employeeUser.getId()))
                    .andExpect(status().isUnauthorized());

            // CANDIDATE -> 403
            String candToken = createToken("cand2@example.com", Role.CANDIDATE);
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            // EMPLOYEE -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            // HR -> 403
            String hrToken = createToken("hr2@example.com", Role.HR);
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            // MANAGER A on Manager A's task -> 200 OK
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            // MANAGER A on Manager B's task (otherTask) -> 403 Forbidden
            mockMvc.perform(get("/api/tasks/" + otherTask.getId() + "/match/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());

            // MANAGER A on standalone task -> 403 Forbidden
            mockMvc.perform(get("/api/tasks/" + standaloneTask.getId() + "/match/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());

            // ADMIN on Manager A's task -> 200 OK
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            // ADMIN on standalone task -> 200 OK
            mockMvc.perform(get("/api/tasks/" + standaloneTask.getId() + "/match/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            // Alias /match/employee/{employeeId}:
            // Manager A on own task -> 200 OK
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/employee/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            // Manager A on Manager B's task via alias -> 403 Forbidden
            mockMvc.perform(get("/api/tasks/" + otherTask.getId() + "/match/employee/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/tasks/{taskId}/matches should enforce object-level ownership for MANAGER and global for ADMIN")
        void shouldEnforceManagementOnlyOnMatches() throws Exception {
            // Unauthenticated -> 401
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/matches"))
                    .andExpect(status().isUnauthorized());

            // CANDIDATE -> 403
            String candToken = createToken("cand3@example.com", Role.CANDIDATE);
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/matches")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            // EMPLOYEE -> 403
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/matches")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            // HR -> 403
            String hrToken = createToken("hr3@example.com", Role.HR);
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/matches")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            // MANAGER A on Manager A's task -> 200 OK
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/matches")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            // MANAGER A on Manager B's task -> 403 Forbidden
            mockMvc.perform(get("/api/tasks/" + otherTask.getId() + "/matches")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());

            // MANAGER A on standalone task -> 403 Forbidden
            mockMvc.perform(get("/api/tasks/" + standaloneTask.getId() + "/matches")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());

            // ADMIN on any project task -> 200 OK
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/matches")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            // ADMIN on standalone task -> 200 OK
            mockMvc.perform(get("/api/tasks/" + standaloneTask.getId() + "/matches")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            // Alias /match/candidates:
            // Manager A on own task -> 200 OK
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/candidates")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk());

            // Manager A on Manager B's task via alias -> 403 Forbidden
            mockMvc.perform(get("/api/tasks/" + otherTask.getId() + "/match/candidates")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/tasks/my/matches should enforce EMPLOYEE only")
        void shouldEnforceEmployeeOnlyOnMyMatchingTasks() throws Exception {
            // Unauthenticated -> 401
            mockMvc.perform(get("/api/tasks/my/matches"))
                    .andExpect(status().isUnauthorized());

            // EMPLOYEE -> 200
            mockMvc.perform(get("/api/tasks/my/matches")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk());

            // CANDIDATE -> 403
            String candToken = createToken("cand.my.match@example.com", Role.CANDIDATE);
            mockMvc.perform(get("/api/tasks/my/matches")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            // HR -> 403
            String hrToken = createToken("hr.my.match@example.com", Role.HR);
            mockMvc.perform(get("/api/tasks/my/matches")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            // MANAGER -> 403
            mockMvc.perform(get("/api/tasks/my/matches")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isForbidden());

            // ADMIN -> 403
            mockMvc.perform(get("/api/tasks/my/matches")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/matches should scope tasks strictly to manager projects")
        void shouldEnforceManagementOnlyOnEmployeeMatchingTasks() throws Exception {
            // Unauthenticated -> 401
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/matches"))
                    .andExpect(status().isUnauthorized());

            // CANDIDATE -> 403
            String candToken = createToken("cand.emp.match@example.com", Role.CANDIDATE);
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/matches")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            // EMPLOYEE -> 403
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/matches")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isForbidden());

            // HR -> 403
            String hrToken = createToken("hr.emp.match@example.com", Role.HR);
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/matches")
                            .header("Authorization", "Bearer " + hrToken))
                    .andExpect(status().isForbidden());

            // MANAGER A -> 200 OK, returns only tasks from Manager A's projects (testProject)
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/matches")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].taskId", is(testTask.getId().intValue())));

            // MANAGER B -> 200 OK, returns only tasks from Manager B's projects (otherProject)
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/matches")
                            .header("Authorization", "Bearer " + otherManagerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].taskId", is(otherTask.getId().intValue())));

            // ADMIN -> 200 OK, returns tasks globally (testTask, otherTask, and standaloneTask)
            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/matches")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3)));
        }
    }

    @Nested
    @DisplayName("Functional Matching & Calculation Tests")
    class FunctionalTests {

        @Test
        @DisplayName("Employee self-match should compute accurate metrics and breakdowns")
        void shouldComputeAccurateMetricsForSelfMatch() throws Exception {
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill1, 3));
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill2, 4));

            userSkillRepository.saveAndFlush(new UserSkill(employeeUser, testSkill1, 4));

            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/my")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.taskId", is(testTask.getId().intValue())))
                    .andExpect(jsonPath("$.taskTitle", is("Build Matching Engine")))
                    .andExpect(jsonPath("$.employeeId", is(employeeUser.getId().intValue())))
                    .andExpect(jsonPath("$.totalRequiredSkills", is(2)))
                    .andExpect(jsonPath("$.matchedSkillsCount", is(1)))
                    .andExpect(jsonPath("$.deficientSkillsCount", is(0)))
                    .andExpect(jsonPath("$.missingSkillsCount", is(1)))
                    .andExpect(jsonPath("$.matchPercentage", is(50.0)))
                    .andExpect(jsonPath("$.fullyQualified", is(false)))
                    .andExpect(jsonPath("$.skillBreakdowns", hasSize(2)));
        }

        @Test
        @DisplayName("Should return 404 when assessing match on non-existent task")
        void shouldReturn404ForNonExistentTask() throws Exception {
            mockMvc.perform(get("/api/tasks/99999/match/" + employeeUser.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("Task not found with ID: 99999"));
        }

        @Test
        @DisplayName("Should return 404 when assessing match on non-existent employee")
        void shouldReturn404ForNonExistentEmployee() throws Exception {
            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/99999")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("Employee not found with ID: 99999"));
        }

        @Test
        @DisplayName("Should return 400 when target user is not an EMPLOYEE")
        void shouldReturn400WhenTargetUserNotEmployee() throws Exception {
            User candidate = new User("cand.target@example.com", passwordEncoder.encode("Password123!"), Role.CANDIDATE);
            candidate = userRepository.saveAndFlush(candidate);

            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/match/" + candidate.getId())
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("User must have EMPLOYEE role"));
        }

        @Test
        @DisplayName("GET /api/tasks/{taskId}/matches should rank employees and support filtering")
        void shouldRankEmployeesAndFilter() throws Exception {
            User emp2 = new User("emp2@example.com", passwordEncoder.encode("Password123!"), Role.EMPLOYEE);
            emp2 = userRepository.saveAndFlush(emp2);

            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill1, 3));

            userSkillRepository.saveAndFlush(new UserSkill(employeeUser, testSkill1, 4));
            userSkillRepository.saveAndFlush(new UserSkill(emp2, testSkill1, 1));

            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/matches")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())))
                    .andExpect(jsonPath("$[0].matchPercentage", is(100.0)))
                    .andExpect(jsonPath("$[1].employeeId", is(emp2.getId().intValue())))
                    .andExpect(jsonPath("$[1].matchPercentage", is(0.0)));

            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/matches")
                            .param("fullyQualifiedOnly", "true")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())));

            mockMvc.perform(get("/api/tasks/" + testTask.getId() + "/matches")
                            .param("minMatchPercentage", "50.0")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())));
        }

        @Test
        @DisplayName("GET /api/tasks/my/matches should return open tasks matching employee skills with details")
        void shouldReturnOpenTasksMatchingEmployeeSkills() throws Exception {
            taskSkillRepository.saveAndFlush(new TaskSkill(testTask, testSkill1, 3));
            userSkillRepository.saveAndFlush(new UserSkill(employeeUser, testSkill1, 4));

            mockMvc.perform(get("/api/tasks/my/matches")
                            .header("Authorization", "Bearer " + employeeToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3)))
                    .andExpect(jsonPath("$[0].taskId", is(testTask.getId().intValue())))
                    .andExpect(jsonPath("$[0].taskTitle", is("Build Matching Engine")))
                    .andExpect(jsonPath("$[0].taskDescription", is("Implement deterministic skill matching")))
                    .andExpect(jsonPath("$[0].status", is("TODO")))
                    .andExpect(jsonPath("$[0].priority", is("HIGH")))
                    .andExpect(jsonPath("$[0].estimatedHours", is(10)))
                    .andExpect(jsonPath("$[0].assigned", is(false)))
                    .andExpect(jsonPath("$[0].employeeId", is(employeeUser.getId().intValue())))
                    .andExpect(jsonPath("$[0].employeeEmail", is(employeeUser.getEmail())))
                    .andExpect(jsonPath("$[0].matchPercentage", is(100.0)))
                    .andExpect(jsonPath("$[0].fullyQualified", is(true)))
                    .andExpect(jsonPath("$[0].skillBreakdowns", hasSize(1)));
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/matches should support unassignedOnly filter")
        void shouldSupportUnassignedOnlyFilter() throws Exception {
            Task task2 = new Task("Task 2", "Desc 2", TaskStatus.TODO, TaskPriority.LOW, 5, LocalDate.now().plusDays(3));
            task2.setProject(testProject);
            task2 = taskRepository.saveAndFlush(task2);

            taskAssignmentRepository.saveAndFlush(new com.taskmatch.task.TaskAssignment(testTask, employeeUser));

            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/matches")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            mockMvc.perform(get("/api/tasks/employee/" + employeeUser.getId() + "/matches")
                            .param("unassignedOnly", "true")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].taskId", is(task2.getId().intValue())))
                    .andExpect(jsonPath("$[0].assigned", is(false)));
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/matches should return 404 for non-existent employee")
        void shouldReturn404ForNonExistentEmployeeOnMatchingTasks() throws Exception {
            mockMvc.perform(get("/api/tasks/employee/99999/matches")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("Employee not found with ID: 99999"));
        }

        @Test
        @DisplayName("GET /api/tasks/employee/{employeeId}/matches should return 400 when target user is not EMPLOYEE")
        void shouldReturn400WhenTargetUserNotEmployeeOnMatchingTasks() throws Exception {
            User candidate = new User("candidate.target@example.com", passwordEncoder.encode("Password123!"), Role.CANDIDATE);
            candidate = userRepository.saveAndFlush(candidate);

            mockMvc.perform(get("/api/tasks/employee/" + candidate.getId() + "/matches")
                            .header("Authorization", "Bearer " + managerToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("User must have EMPLOYEE role"));
        }
    }
}
