package com.taskmatch.task;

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

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TaskExecutionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User managerUser;
    private User hrUser;
    private User adminUser;
    private User employeeUser1;
    private User employeeUser2;
    private User candidateUser;

    private Project alphaProject;
    private Project betaProject;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        managerUser = createUser("manager.exec@example.com", Role.MANAGER);
        hrUser = createUser("hr.exec@example.com", Role.HR);
        adminUser = createUser("admin.exec@example.com", Role.ADMIN);
        employeeUser1 = createUser("employee1.exec@example.com", Role.EMPLOYEE);
        employeeUser2 = createUser("employee2.exec@example.com", Role.EMPLOYEE);
        candidateUser = createUser("candidate.exec@example.com", Role.CANDIDATE);

        alphaProject = projectRepository.saveAndFlush(
                new Project("Alpha Project", "Alpha Description", managerUser, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(3))
        );
        betaProject = projectRepository.saveAndFlush(
                new Project("Beta Project", "Beta Description", managerUser, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(6))
        );

        // Add employee1 to alphaProject
        projectMembershipRepository.saveAndFlush(
                new ProjectMembership(alphaProject, employeeUser1, ProjectMembershipRole.MEMBER)
        );
        // Add employee1 to betaProject as well for project-move test
        projectMembershipRepository.saveAndFlush(
                new ProjectMembership(betaProject, employeeUser1, ProjectMembershipRole.MEMBER)
        );
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private String createToken(User user) {
        return jwtService.generateToken(user);
    }

    private Task createProjectTask(String title, Project project, TaskStatus taskStatus) {
        Task task = new Task(title, "Description for " + title, taskStatus, TaskPriority.HIGH, 10, LocalDate.now().plusDays(5), project);
        return taskRepository.saveAndFlush(task);
    }

    private Task createStandaloneTask(String title, TaskStatus taskStatus) {
        Task task = new Task(title, "Description for " + title, taskStatus, TaskPriority.MEDIUM, 8, LocalDate.now().plusDays(7));
        return taskRepository.saveAndFlush(task);
    }

    private TaskAssignment assignTask(Task task, User employee) {
        TaskAssignment assignment = new TaskAssignment(task, employee);
        return taskAssignmentRepository.saveAndFlush(assignment);
    }

    private String executionJson(TaskStatus status, Integer progress) {
        if (progress == null) {
            return String.format("{\"status\":\"%s\"}", status);
        }
        return String.format("{\"status\":\"%s\",\"progressPercentage\":%d}", status, progress);
    }

    private String updateTaskJson(String title, String desc, TaskStatus status, TaskPriority priority, Integer hours, LocalDate dueDate, Long projectId) {
        String dueDateStr = dueDate != null ? "\"" + dueDate + "\"" : "null";
        String projectIdStr = projectId != null ? projectId.toString() : "null";
        return String.format("""
                {
                    "title": "%s",
                    "description": "%s",
                    "status": "%s",
                    "priority": "%s",
                    "estimatedHours": %d,
                    "dueDate": %s,
                    "projectId": %s
                }
                """, title, desc, status, priority, hours, dueDateStr, projectIdStr);
    }

    @Nested
    @DisplayName("GET /api/tasks/my - Employee Task Execution View")
    class EmployeeTaskViewTests {

        @Test
        @DisplayName("1. Employee retrieves assigned project task with execution metadata")
        void employeeRetrievesAssignedTaskWithExecutionMetadata() throws Exception {
            Task task = createProjectTask("UI Redesign", alphaProject, TaskStatus.IN_PROGRESS);
            task.setProgressPercentage(40);
            task.setStartedAt(LocalDateTime.now().minusDays(1));
            taskRepository.saveAndFlush(task);

            assignTask(task, employeeUser1);

            String token = createToken(employeeUser1);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id", is(task.getId().intValue())))
                    .andExpect(jsonPath("$[0].title", is("UI Redesign")))
                    .andExpect(jsonPath("$[0].status", is("IN_PROGRESS")))
                    .andExpect(jsonPath("$[0].projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$[0].projectName", is("Alpha Project")))
                    .andExpect(jsonPath("$[0].progressPercentage", is(40)))
                    .andExpect(jsonPath("$[0].startedAt", notNullValue()))
                    .andExpect(jsonPath("$[0].completedAt", nullValue()));
        }

        @Test
        @DisplayName("2. Employee cannot see tasks assigned to another employee")
        void employeeCannotSeeOtherEmployeeTasks() throws Exception {
            Task task1 = createProjectTask("Task for Emp1", alphaProject, TaskStatus.TODO);
            Task task2 = createProjectTask("Task for Emp2", alphaProject, TaskStatus.TODO);

            assignTask(task1, employeeUser1);
            assignTask(task2, employeeUser2);

            String token = createToken(employeeUser1);

            mockMvc.perform(get("/api/tasks/my")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].title", is("Task for Emp1")));
        }

        @Test
        @DisplayName("3. Employee filters assigned tasks by status")
        void employeeFiltersAssignedTasksByStatus() throws Exception {
            Task task1 = createProjectTask("In Progress Task", alphaProject, TaskStatus.IN_PROGRESS);
            Task task2 = createProjectTask("Completed Task", alphaProject, TaskStatus.COMPLETED);

            assignTask(task1, employeeUser1);
            assignTask(task2, employeeUser1);

            String token = createToken(employeeUser1);

            mockMvc.perform(get("/api/tasks/my")
                            .param("status", "IN_PROGRESS")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].title", is("In Progress Task")));
        }
    }

    @Nested
    @DisplayName("PUT /api/tasks/{taskId}/execution - Authorization & RBAC")
    class AuthorizationTests {

        @Test
        @DisplayName("4. Employee updates execution of assigned task successfully")
        void employeeUpdatesAssignedTaskExecution() throws Exception {
            Task task = createProjectTask("Dev Task", alphaProject, TaskStatus.TODO);
            assignTask(task, employeeUser1);

            String body = executionJson(TaskStatus.IN_PROGRESS, 25);
            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id", is(task.getId().intValue())))
                    .andExpect(jsonPath("$.status", is("IN_PROGRESS")))
                    .andExpect(jsonPath("$.progressPercentage", is(25)))
                    .andExpect(jsonPath("$.startedAt", notNullValue()))
                    .andExpect(jsonPath("$.completedAt", nullValue()))
                    .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$.projectName", is("Alpha Project")));
        }

        @Test
        @DisplayName("5. Employee updating unassigned task returns 403 Forbidden")
        void employeeUpdatingUnassignedTaskReturns403() throws Exception {
            Task task = createProjectTask("Unassigned Task", alphaProject, TaskStatus.TODO);

            String body = executionJson(TaskStatus.IN_PROGRESS, 25);
            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("6. Employee updating task assigned to another employee returns 403 Forbidden")
        void employeeUpdatingAnotherEmployeeTaskReturns403() throws Exception {
            Task task = createProjectTask("Emp2 Task", alphaProject, TaskStatus.TODO);
            assignTask(task, employeeUser2);

            String body = executionJson(TaskStatus.IN_PROGRESS, 25);
            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("7. Manager can update execution of any task (200 OK)")
        void managerCanUpdateAnyTaskExecution() throws Exception {
            Task task = createProjectTask("Team Task", alphaProject, TaskStatus.TODO);
            assignTask(task, employeeUser1);

            String body = executionJson(TaskStatus.IN_PROGRESS, 50);
            String token = createToken(managerUser);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.progressPercentage", is(50)));
        }

        @Test
        @DisplayName("8. HR cannot update execution of any task (403 Forbidden)")
        void hrCanUpdateAnyTaskExecution() throws Exception {
            Task task = createProjectTask("HR Tracked Task", alphaProject, TaskStatus.TODO);

            String body = executionJson(TaskStatus.IN_PROGRESS, 30);
            String token = createToken(hrUser);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("9. Admin can update execution of any task (200 OK)")
        void adminCanUpdateAnyTaskExecution() throws Exception {
            Task task = createProjectTask("Admin Tracked Task", alphaProject, TaskStatus.TODO);

            String body = executionJson(TaskStatus.IN_PROGRESS, 60);
            String token = createToken(adminUser);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.progressPercentage", is(60)));
        }

        @Test
        @DisplayName("10. Candidate receives 403 Forbidden")
        void candidateReceives403Forbidden() throws Exception {
            Task task = createProjectTask("Restricted Task", alphaProject, TaskStatus.TODO);

            String body = executionJson(TaskStatus.IN_PROGRESS, 10);
            String token = createToken(candidateUser);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("11. Unauthenticated request receives 401 Unauthorized")
        void unauthenticatedReceives401Unauthorized() throws Exception {
            Task task = createProjectTask("Public Check Task", alphaProject, TaskStatus.TODO);

            String body = executionJson(TaskStatus.IN_PROGRESS, 10);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("PUT /api/tasks/{taskId}/execution - Validation & Lifecycle Invariants")
    class LifecycleAndValidationTests {

        @Test
        @DisplayName("12. Progress percentage < 0 returns 400 Bad Request")
        void negativeProgressReturns400() throws Exception {
            Task task = createProjectTask("Negative Progress", alphaProject, TaskStatus.TODO);
            assignTask(task, employeeUser1);

            String body = executionJson(TaskStatus.IN_PROGRESS, -1);
            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("13. Progress percentage > 100 returns 400 Bad Request")
        void excessiveProgressReturns400() throws Exception {
            Task task = createProjectTask("Excessive Progress", alphaProject, TaskStatus.TODO);
            assignTask(task, employeeUser1);

            String body = executionJson(TaskStatus.IN_PROGRESS, 101);
            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("14. Missing status returns 400 Bad Request")
        void nullStatusReturns400() throws Exception {
            Task task = createProjectTask("Null Status Task", alphaProject, TaskStatus.TODO);
            assignTask(task, employeeUser1);

            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"progressPercentage\": 50}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("15. First transition to IN_PROGRESS sets startedAt and keeps completedAt null")
        void transitionToInProgressSetsStartedAt() throws Exception {
            Task task = createProjectTask("New Work", alphaProject, TaskStatus.TODO);
            assignTask(task, employeeUser1);

            String body = executionJson(TaskStatus.IN_PROGRESS, 15);
            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("IN_PROGRESS")))
                    .andExpect(jsonPath("$.progressPercentage", is(15)))
                    .andExpect(jsonPath("$.startedAt", notNullValue()))
                    .andExpect(jsonPath("$.completedAt", nullValue()));
        }

        @Test
        @DisplayName("16. Subsequent IN_PROGRESS updates preserve original startedAt")
        void subsequentUpdatesPreserveOriginalStartedAt() throws Exception {
            Task task = createProjectTask("Ongoing Work", alphaProject, TaskStatus.TODO);
            assignTask(task, employeeUser1);
            String token = createToken(employeeUser1);

            // First update
            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(executionJson(TaskStatus.IN_PROGRESS, 20)))
                    .andExpect(status().isOk());

            Task afterFirst = taskRepository.findById(task.getId()).orElseThrow();
            LocalDateTime firstStartedAt = afterFirst.getStartedAt();
            assertThat(firstStartedAt).isNotNull();

            // Second update
            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(executionJson(TaskStatus.IN_PROGRESS, 50)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.progressPercentage", is(50)));

            Task afterSecond = taskRepository.findById(task.getId()).orElseThrow();
            assertThat(afterSecond.getStartedAt()).isEqualTo(firstStartedAt);
        }

        @Test
        @DisplayName("17. Transition to COMPLETED sets completedAt and forces progressPercentage to 100")
        void transitionToCompletedForcesProgress100() throws Exception {
            Task task = createProjectTask("Finishing Work", alphaProject, TaskStatus.IN_PROGRESS);
            task.setProgressPercentage(75);
            taskRepository.saveAndFlush(task);
            assignTask(task, employeeUser1);

            String body = executionJson(TaskStatus.COMPLETED, 80);
            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("COMPLETED")))
                    .andExpect(jsonPath("$.progressPercentage", is(100)))
                    .andExpect(jsonPath("$.startedAt", notNullValue()))
                    .andExpect(jsonPath("$.completedAt", notNullValue()));
        }

        @Test
        @DisplayName("18. Reopening from COMPLETED to IN_PROGRESS clears completedAt and preserves startedAt")
        void reopeningFromCompletedClearsCompletedAt() throws Exception {
            Task task = createProjectTask("Reopened Work", alphaProject, TaskStatus.COMPLETED);
            LocalDateTime originalStart = LocalDateTime.now().minusDays(5);
            task.setStartedAt(originalStart);
            task.setCompletedAt(LocalDateTime.now().minusDays(1));
            task.setProgressPercentage(100);
            taskRepository.saveAndFlush(task);

            assignTask(task, employeeUser1);

            String body = executionJson(TaskStatus.IN_PROGRESS, 85);
            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("IN_PROGRESS")))
                    .andExpect(jsonPath("$.progressPercentage", is(85)))
                    .andExpect(jsonPath("$.completedAt", nullValue()));

            Task reloaded = taskRepository.findById(task.getId()).orElseThrow();
            assertThat(reloaded.getStartedAt()).isEqualTo(originalStart);
            assertThat(reloaded.getCompletedAt()).isNull();
        }

        @Test
        @DisplayName("19. Reopening from COMPLETED to TODO clears completedAt")
        void reopeningFromCompletedToTodoClearsCompletedAt() throws Exception {
            Task task = createProjectTask("Reset Work", alphaProject, TaskStatus.COMPLETED);
            task.setStartedAt(LocalDateTime.now().minusDays(3));
            task.setCompletedAt(LocalDateTime.now().minusDays(1));
            task.setProgressPercentage(100);
            taskRepository.saveAndFlush(task);

            assignTask(task, employeeUser1);

            String body = executionJson(TaskStatus.TODO, 0);
            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("TODO")))
                    .andExpect(jsonPath("$.progressPercentage", is(0)))
                    .andExpect(jsonPath("$.completedAt", nullValue()));
        }
    }

    @Nested
    @DisplayName("Project & Assignment Integrity During Task Execution")
    class ProjectAndAssignmentIntegrityTests {

        @Test
        @DisplayName("20. Execution update on project task preserves project association and project status")
        void executionUpdatePreservesProjectAndStatus() throws Exception {
            Task task = createProjectTask("Scoped Task", alphaProject, TaskStatus.TODO);
            assignTask(task, employeeUser1);

            String body = executionJson(TaskStatus.IN_PROGRESS, 50);
            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$.projectName", is("Alpha Project")));

            // Verify project in DB was untouched
            Project projectInDb = projectRepository.findById(alphaProject.getId()).orElseThrow();
            assertThat(projectInDb.getStatus()).isEqualTo(ProjectStatus.ACTIVE);

            // Verify assignment in DB was untouched
            assertThat(taskAssignmentRepository.existsByTaskIdAndEmployeeId(task.getId(), employeeUser1.getId())).isTrue();
        }

        @Test
        @DisplayName("21. Execution update on standalone task works seamlessly")
        void executionUpdateOnStandaloneTaskWorks() throws Exception {
            Task task = createStandaloneTask("Standalone Task", TaskStatus.TODO);
            assignTask(task, employeeUser1);

            String body = executionJson(TaskStatus.IN_PROGRESS, 35);
            String token = createToken(employeeUser1);

            mockMvc.perform(put("/api/tasks/" + task.getId() + "/execution")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", nullValue()))
                    .andExpect(jsonPath("$.projectName", nullValue()))
                    .andExpect(jsonPath("$.progressPercentage", is(35)))
                    .andExpect(jsonPath("$.status", is("IN_PROGRESS")));
        }

        @Test
        @DisplayName("22. Moving task between projects preserves execution data")
        void movingTaskBetweenProjectsPreservesExecutionData() throws Exception {
            Task task = createProjectTask("Movable Task", alphaProject, TaskStatus.IN_PROGRESS);
            task.setProgressPercentage(65);
            LocalDateTime started = LocalDateTime.now().minusDays(2);
            task.setStartedAt(started);
            taskRepository.saveAndFlush(task);

            assignTask(task, employeeUser1);

            // Move to betaProject via Manager PUT /api/tasks/{taskId}
            String body = updateTaskJson(
                    task.getTitle(),
                    task.getDescription(),
                    task.getStatus(),
                    task.getPriority(),
                    task.getEstimatedHours(),
                    task.getDueDate(),
                    betaProject.getId()
            );

            String managerToken = createToken(managerUser);

            mockMvc.perform(put("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(betaProject.getId().intValue())))
                    .andExpect(jsonPath("$.progressPercentage", is(65)))
                    .andExpect(jsonPath("$.startedAt", notNullValue()));

            Task reloaded = taskRepository.findById(task.getId()).orElseThrow();
            assertThat(reloaded.getProject().getId()).isEqualTo(betaProject.getId());
            assertThat(reloaded.getProgressPercentage()).isEqualTo(65);
            assertThat(reloaded.getStartedAt()).isEqualTo(started);
        }

        @Test
        @DisplayName("23. Clearing project association preserves execution data")
        void clearingProjectAssociationPreservesExecutionData() throws Exception {
            Task task = createProjectTask("Detachable Task", alphaProject, TaskStatus.IN_PROGRESS);
            task.setProgressPercentage(45);
            LocalDateTime started = LocalDateTime.now().minusDays(1);
            task.setStartedAt(started);
            taskRepository.saveAndFlush(task);

            assignTask(task, employeeUser1);

            // Clear project via Manager PUT /api/tasks/{taskId} with null projectId
            String body = updateTaskJson(
                    task.getTitle(),
                    task.getDescription(),
                    task.getStatus(),
                    task.getPriority(),
                    task.getEstimatedHours(),
                    task.getDueDate(),
                    null
            );

            String managerToken = createToken(managerUser);

            mockMvc.perform(put("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + managerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", nullValue()))
                    .andExpect(jsonPath("$.progressPercentage", is(45)))
                    .andExpect(jsonPath("$.startedAt", notNullValue()));

            Task reloaded = taskRepository.findById(task.getId()).orElseThrow();
            assertThat(reloaded.getProject()).isNull();
            assertThat(reloaded.getProgressPercentage()).isEqualTo(45);
            assertThat(reloaded.getStartedAt()).isEqualTo(started);
        }
    }
}
