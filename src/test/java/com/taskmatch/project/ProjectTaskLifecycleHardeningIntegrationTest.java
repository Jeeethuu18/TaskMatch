package com.taskmatch.project;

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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectTaskLifecycleHardeningIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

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

    private User managerUser;
    private User hrUser;
    private User adminUser;
    private User employeeUser1;
    private User employeeUser2;
    private User candidateUser;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        managerUser = createUser("mgr.hard@example.com", Role.MANAGER);
        hrUser = createUser("hr.hard@example.com", Role.HR);
        adminUser = createUser("admin.hard@example.com", Role.ADMIN);
        employeeUser1 = createUser("emp1.hard@example.com", Role.EMPLOYEE);
        employeeUser2 = createUser("emp2.hard@example.com", Role.EMPLOYEE);
        candidateUser = createUser("cand.hard@example.com", Role.CANDIDATE);
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private String createToken(User user) {
        return jwtService.generateToken(user);
    }

    private Project createProject(String name, User manager, ProjectStatus status) {
        Project project = new Project(name, "Description for " + name, manager, status, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
        return projectRepository.saveAndFlush(project);
    }

    private ProjectMembership addMember(Project project, User employee, ProjectMembershipRole role) {
        ProjectMembership pm = new ProjectMembership(project, employee, role);
        return projectMembershipRepository.saveAndFlush(pm);
    }

    private Task createTask(String title, Project project, TaskStatus status, TaskPriority priority) {
        Task task = new Task(title, "Description for " + title, status, priority, 8, LocalDate.of(2026, 6, 30), project);
        return taskRepository.saveAndFlush(task);
    }

    // ==========================================
    // 1. PROJECT / TASK LIFECYCLE TESTS (1-8)
    // ==========================================
    @Nested
    @DisplayName("1. Project / Task Lifecycle Tests")
    class ProjectTaskLifecycleTests {

        @Test
        @DisplayName("1. Create Project via POST /api/projects")
        void createProjectSuccessfully() throws Exception {
            String token = createToken(managerUser);
            String body = String.format("""
                    {
                        "name": "Integration Project",
                        "description": "Integration testing project",
                        "managerId": %d,
                        "startDate": "2026-02-01",
                        "targetEndDate": "2026-11-30"
                    }
                    """, managerUser.getId());

            mockMvc.perform(post("/api/projects")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.name", is("Integration Project")))
                    .andExpect(jsonPath("$.status", is("PLANNING")))
                    .andExpect(jsonPath("$.managerId", is(managerUser.getId().intValue())));
        }

        @Test
        @DisplayName("2. Create Project Task via POST /api/projects/{projectId}/tasks")
        void createProjectTaskSuccessfully() throws Exception {
            Project project = createProject("Task Holder", managerUser, ProjectStatus.PLANNING);
            String token = createToken(managerUser);
            String body = """
                    {
                        "title": "Design Database Schema",
                        "description": "Initial relational design",
                        "status": "TODO",
                        "priority": "HIGH",
                        "estimatedHours": 12,
                        "dueDate": "2026-05-15"
                    }
                    """;

            mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.title", is("Design Database Schema")))
                    .andExpect(jsonPath("$.status", is("TODO")))
                    .andExpect(jsonPath("$.priority", is("HIGH")))
                    .andExpect(jsonPath("$.projectId", is(project.getId().intValue())))
                    .andExpect(jsonPath("$.projectName", is("Task Holder")));
        }

        @Test
        @DisplayName("3. Retrieve Project Tasks via GET /api/projects/{projectId}/tasks")
        void retrieveProjectTasksSuccessfully() throws Exception {
            Project project = createProject("Retrieve Project", managerUser, ProjectStatus.ACTIVE);
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project, employeeUser1, ProjectMembershipRole.MEMBER));
            createTask("Task A", project, TaskStatus.TODO, TaskPriority.LOW);
            createTask("Task B", project, TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM);

            String token = createToken(employeeUser1);

            mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].projectId", is(project.getId().intValue())))
                    .andExpect(jsonPath("$[1].projectId", is(project.getId().intValue())));
        }

        @Test
        @DisplayName("4. Filter Project Tasks by Status via GET /api/projects/{projectId}/tasks?status={status}")
        void filterProjectTasksByStatus() throws Exception {
            Project project = createProject("Filter Project", managerUser, ProjectStatus.ACTIVE);
            createTask("Task 1", project, TaskStatus.TODO, TaskPriority.LOW);
            createTask("Task 2", project, TaskStatus.COMPLETED, TaskPriority.HIGH);
            createTask("Task 3", project, TaskStatus.TODO, TaskPriority.MEDIUM);

            String token = createToken(adminUser);

            mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks?status=TODO")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].status", is("TODO")))
                    .andExpect(jsonPath("$[1].status", is("TODO")));

            mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks?status=COMPLETED")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].status", is("COMPLETED")));
        }

        @Test
        @DisplayName("5. Update Project Task via PUT /api/tasks/{taskId}")
        void updateProjectTaskSuccessfully() throws Exception {
            Project project = createProject("Update Proj", managerUser, ProjectStatus.ACTIVE);
            Task task = createTask("Initial Title", project, TaskStatus.TODO, TaskPriority.LOW);

            String token = createToken(managerUser);
            String body = String.format("""
                    {
                        "title": "Updated Title",
                        "description": "Updated Description",
                        "status": "IN_PROGRESS",
                        "priority": "HIGH",
                        "estimatedHours": 16,
                        "dueDate": "2026-07-20",
                        "projectId": %d
                    }
                    """, project.getId());

            mockMvc.perform(put("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title", is("Updated Title")))
                    .andExpect(jsonPath("$.status", is("IN_PROGRESS")))
                    .andExpect(jsonPath("$.priority", is("HIGH")))
                    .andExpect(jsonPath("$.estimatedHours", is(16)))
                    .andExpect(jsonPath("$.projectId", is(project.getId().intValue())));
        }

        @Test
        @DisplayName("6. Move Task to another Project when assignees are members of target project")
        void moveTaskToAnotherProjectSuccess() throws Exception {
            Project projectA = createProject("Project A", managerUser, ProjectStatus.ACTIVE);
            Project projectB = createProject("Project B", managerUser, ProjectStatus.ACTIVE);

            // Employee is member of both Project A and Project B
            addMember(projectA, employeeUser1, ProjectMembershipRole.MEMBER);
            addMember(projectB, employeeUser1, ProjectMembershipRole.MEMBER);

            Task task = createTask("Movable Task", projectA, TaskStatus.TODO, TaskPriority.MEDIUM);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employeeUser1));

            String token = createToken(managerUser);
            String body = String.format("""
                    {
                        "title": "Movable Task",
                        "description": "Moving to Project B",
                        "status": "TODO",
                        "priority": "MEDIUM",
                        "estimatedHours": 8,
                        "projectId": %d
                    }
                    """, projectB.getId());

            mockMvc.perform(put("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(projectB.getId().intValue())))
                    .andExpect(jsonPath("$.projectName", is("Project B")));

            Task reloaded = taskRepository.findById(task.getId()).orElseThrow();
            assertThat(reloaded.getProject().getId()).isEqualTo(projectB.getId());
        }

        @Test
        @DisplayName("7. Clear Project Association from Task via PUT /api/tasks/{taskId} with null projectId")
        void clearProjectAssociationSuccessfully() throws Exception {
            Project project = createProject("Detach Proj", managerUser, ProjectStatus.ACTIVE);
            addMember(project, employeeUser1, ProjectMembershipRole.MEMBER);
            Task task = createTask("To Be Detached", project, TaskStatus.TODO, TaskPriority.LOW);
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employeeUser1));

            String token = createToken(managerUser);
            String body = """
                    {
                        "title": "Now Standalone",
                        "description": "Detached from project",
                        "status": "TODO",
                        "priority": "LOW",
                        "estimatedHours": 8,
                        "projectId": null
                    }
                    """;

            mockMvc.perform(put("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId").doesNotExist())
                    .andExpect(jsonPath("$.projectName").doesNotExist());

            Task reloaded = taskRepository.findById(task.getId()).orElseThrow();
            assertThat(reloaded.getProject()).isNull();
            // Existing assignments remain intact
            assertThat(taskAssignmentRepository.findByTaskId(task.getId())).hasSize(1);
        }

        @Test
        @DisplayName("8. Delete Task without assignments leaves Project completely intact")
        void deleteTaskWithoutAssignmentsLeavesProjectIntact() throws Exception {
            Project project = createProject("Persistent Project", managerUser, ProjectStatus.ACTIVE);
            Task task1 = createTask("Task To Delete", project, TaskStatus.TODO, TaskPriority.LOW);
            Task task2 = createTask("Task To Keep", project, TaskStatus.TODO, TaskPriority.HIGH);

            String token = createToken(managerUser);

            mockMvc.perform(delete("/api/tasks/" + task1.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNoContent());

            assertThat(taskRepository.findById(task1.getId())).isEmpty();
            assertThat(taskRepository.findById(task2.getId())).isPresent();
            assertThat(projectRepository.findById(project.getId())).isPresent();
        }
    }

    // ==========================================
    // 2. ASSIGNMENT LIFECYCLE TESTS (9-14)
    // ==========================================
    @Nested
    @DisplayName("2. Assignment Lifecycle Tests")
    class AssignmentLifecycleTests {

        @Test
        @DisplayName("9-11. Add member, assign to project task, and reject non-member assignment")
        void addMemberAssignAndRejectNonMember() throws Exception {
            Project project = createProject("Assignment Proj", managerUser, ProjectStatus.ACTIVE);
            Task task = createTask("Task 1", project, TaskStatus.TODO, TaskPriority.HIGH);

            String mgrToken = createToken(managerUser);

            // 9. Add Employee 1 to project
            String memberBody = String.format("""
                    {
                        "employeeId": %d,
                        "membershipRole": "MEMBER"
                    }
                    """, employeeUser1.getId());

            mockMvc.perform(post("/api/projects/" + project.getId() + "/members")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(memberBody))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.employeeId", is(employeeUser1.getId().intValue())));

            // 10. Assign Employee 1 to project task -> 201 Created
            String assignBody = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, task.getId(), employeeUser1.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(assignBody))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.taskId", is(task.getId().intValue())))
                    .andExpect(jsonPath("$.employeeId", is(employeeUser1.getId().intValue())));

            // 11. Reject non-member Employee 2 -> 400 Bad Request
            String nonMemberBody = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, task.getId(), employeeUser2.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(nonMemberBody))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Employee must be a member of project: " + project.getId() + " to be assigned to this task")));
        }

        @Test
        @DisplayName("12-14. Remove project membership, verify existing assignment preserved, reject new assignment")
        void removeMembershipPreservesExistingAssignmentAndRejectsNew() throws Exception {
            Project project = createProject("Removal Proj", managerUser, ProjectStatus.ACTIVE);
            ProjectMembership pm = addMember(project, employeeUser1, ProjectMembershipRole.MEMBER);
            Task task1 = createTask("Assigned Task", project, TaskStatus.TODO, TaskPriority.HIGH);
            Task task2 = createTask("Future Task", project, TaskStatus.TODO, TaskPriority.LOW);

            TaskAssignment assignment = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, employeeUser1));

            String mgrToken = createToken(managerUser);

            // 12. Remove project membership
            mockMvc.perform(delete("/api/projects/" + project.getId() + "/members/" + pm.getId())
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isNoContent());

            assertThat(projectMembershipRepository.findById(pm.getId())).isEmpty();

            // 13. Verify existing task assignment remains intact
            assertThat(taskAssignmentRepository.findById(assignment.getId())).isPresent();
            assertThat(taskAssignmentRepository.findByTaskId(task1.getId())).hasSize(1);

            // 14. Reject new assignment for Employee 1 to another task in this project
            String newAssignBody = String.format("""
                    {
                        "taskId": %d,
                        "employeeId": %d
                    }
                    """, task2.getId(), employeeUser1.getId());

            mockMvc.perform(post("/api/task-assignments")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(newAssignBody))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", is("Employee must be a member of project: " + project.getId() + " to be assigned to this task")));
        }
    }

    // ==========================================
    // 3. PROJECT LIFECYCLE TESTS (15-21)
    // ==========================================
    @Nested
    @DisplayName("3. Project Lifecycle Tests")
    class ProjectLifecycleTests {

        @Test
        @DisplayName("15-17. Project status transitions do not mutate task status or assignments")
        void projectStatusTransitionsPreserveTasksAndAssignments() throws Exception {
            Project project = createProject("Transition Proj", managerUser, ProjectStatus.PLANNING);
            addMember(project, employeeUser1, ProjectMembershipRole.MEMBER);
            Task task = createTask("Stable Task", project, TaskStatus.TODO, TaskPriority.HIGH);
            TaskAssignment assignment = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employeeUser1));

            String token = createToken(managerUser);

            // PLANNING -> ACTIVE
            mockMvc.perform(put("/api/projects/" + project.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"ACTIVE\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("ACTIVE")));

            Task reloaded1 = taskRepository.findById(task.getId()).orElseThrow();
            assertThat(reloaded1.getStatus()).isEqualTo(TaskStatus.TODO);
            assertThat(taskAssignmentRepository.findById(assignment.getId())).isPresent();

            // ACTIVE -> ON_HOLD
            mockMvc.perform(put("/api/projects/" + project.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"ON_HOLD\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("ON_HOLD")));

            Task reloaded2 = taskRepository.findById(task.getId()).orElseThrow();
            assertThat(reloaded2.getStatus()).isEqualTo(TaskStatus.TODO);
            assertThat(taskAssignmentRepository.findById(assignment.getId())).isPresent();

            // ON_HOLD -> CANCELLED
            mockMvc.perform(put("/api/projects/" + project.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"CANCELLED\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("CANCELLED")));

            Task reloaded3 = taskRepository.findById(task.getId()).orElseThrow();
            assertThat(reloaded3.getStatus()).isEqualTo(TaskStatus.TODO);
            assertThat(taskAssignmentRepository.findById(assignment.getId())).isPresent();
        }

        @Test
        @DisplayName("18-19. Attempted project deletion with tasks returns 409 and does not corrupt data")
        void attemptProjectDeletionWithTasksReturns409AndPreservesData() throws Exception {
            Project project = createProject("Non-deletable Proj", managerUser, ProjectStatus.ACTIVE);
            ProjectMembership pm = addMember(project, employeeUser1, ProjectMembershipRole.MEMBER);
            Task task = createTask("Associated Task", project, TaskStatus.TODO, TaskPriority.MEDIUM);
            TaskAssignment assignment = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employeeUser1));

            String token = createToken(managerUser);

            mockMvc.perform(delete("/api/projects/" + project.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error", is("Cannot delete project with associated tasks")));

            // Verify project, task, membership, and assignment remain completely intact
            assertThat(projectRepository.findById(project.getId())).isPresent();
            assertThat(taskRepository.findById(task.getId())).isPresent();
            assertThat(projectMembershipRepository.findById(pm.getId())).isPresent();
            assertThat(taskAssignmentRepository.findById(assignment.getId())).isPresent();
        }

        @Test
        @DisplayName("20-21. Deleting task with active assignments returns 409; unassigning allows clean deletion")
        void deleteTaskWithAssignmentsReturns409AndUnassigningAllowsDelete() throws Exception {
            Project project = createProject("Delete Task Proj", managerUser, ProjectStatus.ACTIVE);
            addMember(project, employeeUser1, ProjectMembershipRole.MEMBER);
            Task task = createTask("Task With Assignee", project, TaskStatus.TODO, TaskPriority.HIGH);
            TaskAssignment assignment = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employeeUser1));

            String token = createToken(managerUser);

            // 20. Attempt to delete task with active assignments -> 409 Conflict
            mockMvc.perform(delete("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error", is("Cannot delete task with active assignments")));

            assertThat(taskRepository.findById(task.getId())).isPresent();
            assertThat(taskAssignmentRepository.findById(assignment.getId())).isPresent();

            // 21. Explicitly unassign employee -> 204 No Content
            mockMvc.perform(delete("/api/task-assignments/task/" + task.getId() + "/employee/" + employeeUser1.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNoContent());

            assertThat(taskAssignmentRepository.findById(assignment.getId())).isEmpty();

            // Now task can be deleted cleanly -> 204 No Content
            mockMvc.perform(delete("/api/tasks/" + task.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNoContent());

            assertThat(taskRepository.findById(task.getId())).isEmpty();
            assertThat(projectRepository.findById(project.getId())).isPresent();
        }
    }

    // ==========================================
    // 4. ISOLATION TESTS (22-25)
    // ==========================================
    @Nested
    @DisplayName("4. Isolation Tests")
    class IsolationTests {

        @Test
        @DisplayName("22. Project A tasks do not appear in Project B results")
        void projectATasksDoNotAppearInProjectB() throws Exception {
            Project projectA = createProject("Project A", managerUser, ProjectStatus.ACTIVE);
            Project projectB = createProject("Project B", managerUser, ProjectStatus.ACTIVE);

            createTask("Task A1", projectA, TaskStatus.TODO, TaskPriority.LOW);
            createTask("Task A2", projectA, TaskStatus.IN_PROGRESS, TaskPriority.HIGH);
            createTask("Task B1", projectB, TaskStatus.TODO, TaskPriority.MEDIUM);

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + projectB.getId() + "/tasks")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].title", is("Task B1")));
        }

        @Test
        @DisplayName("23. Standalone tasks do not appear in project task results")
        void standaloneTasksDoNotAppearInProjectTaskResults() throws Exception {
            Project project = createProject("Project Isolated", managerUser, ProjectStatus.ACTIVE);
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project, employeeUser1, ProjectMembershipRole.MEMBER));
            createTask("Project Task", project, TaskStatus.TODO, TaskPriority.MEDIUM);
            createTask("Standalone Task", null, TaskStatus.TODO, TaskPriority.HIGH);

            String token = createToken(employeeUser1);

            mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].title", is("Project Task")));
        }

        @Test
        @DisplayName("24. Project B operations do not modify Project A tasks")
        void projectBOperationsDoNotModifyProjectATasks() throws Exception {
            Project projectA = createProject("Project A", managerUser, ProjectStatus.ACTIVE);
            Project projectB = createProject("Project B", managerUser, ProjectStatus.ACTIVE);

            Task taskA = createTask("Task A", projectA, TaskStatus.TODO, TaskPriority.LOW);
            Task taskB = createTask("Task B", projectB, TaskStatus.TODO, TaskPriority.LOW);

            String token = createToken(managerUser);

            // Update taskB status
            mockMvc.perform(put("/api/tasks/" + taskB.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"COMPLETED\"}"))
                    .andExpect(status().isOk());

            // Task A remains TODO and belongs to Project A
            Task reloadedA = taskRepository.findById(taskA.getId()).orElseThrow();
            assertThat(reloadedA.getStatus()).isEqualTo(TaskStatus.TODO);
            assertThat(reloadedA.getProject().getId()).isEqualTo(projectA.getId());
        }

        @Test
        @DisplayName("25. Project operations do not modify unrelated standalone tasks")
        void projectOperationsDoNotModifyUnrelatedStandaloneTasks() throws Exception {
            Task standaloneTask = createTask("Standalone Forever", null, TaskStatus.TODO, TaskPriority.CRITICAL);
            Project project = createProject("Volatile Project", managerUser, ProjectStatus.ACTIVE);

            String token = createToken(managerUser);

            // Change project status to CANCELLED
            mockMvc.perform(put("/api/projects/" + project.getId() + "/status")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"CANCELLED\"}"))
                    .andExpect(status().isOk());

            Task reloaded = taskRepository.findById(standaloneTask.getId()).orElseThrow();
            assertThat(reloaded.getStatus()).isEqualTo(TaskStatus.TODO);
            assertThat(reloaded.getPriority()).isEqualTo(TaskPriority.CRITICAL);
            assertThat(reloaded.getProject()).isNull();
        }
    }

    // ==========================================
    // 5. AUTHORIZATION TESTS (26)
    // ==========================================
    @Nested
    @DisplayName("5. Authorization Tests")
    class AuthorizationTests {

        @Test
        @DisplayName("Role RBAC matrix on Project and Project Task endpoints")
        void verifyRoleRbacMatrix() throws Exception {
            Project project = createProject("RBAC Proj", managerUser, ProjectStatus.ACTIVE);

            String adminToken = createToken(adminUser);
            String hrToken = createToken(hrUser);
            String mgrToken = createToken(managerUser);
            String empToken = createToken(employeeUser1);
            String candToken = createToken(candidateUser);

            String taskBody = """
                    {
                        "title": "RBAC Task",
                        "status": "TODO",
                        "priority": "LOW"
                    }
                    """;

            // POST /api/projects/{projectId}/tasks: MANAGER, ADMIN -> 201 Created
            mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(taskBody))
                    .andExpect(status().isCreated());

            mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(taskBody))
                    .andExpect(status().isCreated());

            // POST /api/projects/{projectId}/tasks: HR, EMPLOYEE, CANDIDATE -> 403 Forbidden
            mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + hrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(taskBody))
                    .andExpect(status().isForbidden());

            // POST /api/projects/{projectId}/tasks: EMPLOYEE, CANDIDATE -> 403 Forbidden
            mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + empToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(taskBody))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + candToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(taskBody))
                    .andExpect(status().isForbidden());

            // Unauthenticated POST -> 401 Unauthorized
            mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(taskBody))
                    .andExpect(status().isUnauthorized());

            // GET /api/projects/{projectId}/tasks: enrolled EMPLOYEE and owning MANAGER -> 200 OK; unenrolled EMPLOYEE and CANDIDATE -> 403 Forbidden
            mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + empToken))
                    .andExpect(status().isForbidden());

            projectMembershipRepository.saveAndFlush(new ProjectMembership(project, employeeUser1, ProjectMembershipRole.MEMBER));
            mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + empToken))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + candToken))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks")
                            .header("Authorization", "Bearer " + mgrToken))
                    .andExpect(status().isOk());

            // Unauthenticated GET -> 401 Unauthorized
            mockMvc.perform(get("/api/projects/" + project.getId() + "/tasks"))
                    .andExpect(status().isUnauthorized());
        }
    }
}
