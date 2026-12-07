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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectOperationalViewIntegrationTest {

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
    private User unrelatedEmployee;
    private User candidateUser;

    private Project alphaProject;
    private Project betaProject;
    private Project emptyProject;

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        managerUser = createUser("manager.view@example.com", Role.MANAGER);
        hrUser = createUser("hr.view@example.com", Role.HR);
        adminUser = createUser("admin.view@example.com", Role.ADMIN);
        employeeUser1 = createUser("employee1.view@example.com", Role.EMPLOYEE);
        employeeUser2 = createUser("employee2.view@example.com", Role.EMPLOYEE);
        unrelatedEmployee = createUser("unrelated.emp@example.com", Role.EMPLOYEE);
        candidateUser = createUser("candidate.view@example.com", Role.CANDIDATE);

        alphaProject = projectRepository.saveAndFlush(
                new Project("Alpha Project", "Alpha Description", managerUser, ProjectStatus.ACTIVE, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30))
        );
        betaProject = projectRepository.saveAndFlush(
                new Project("Beta Project", "Beta Description", managerUser, ProjectStatus.ACTIVE, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 8, 31))
        );
        emptyProject = projectRepository.saveAndFlush(
                new Project("Empty Project", "No members or tasks", managerUser, ProjectStatus.PLANNING, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 9, 30))
        );

        // Alpha memberships
        projectMembershipRepository.saveAndFlush(
                new ProjectMembership(alphaProject, employeeUser1, ProjectMembershipRole.LEAD)
        );
        projectMembershipRepository.saveAndFlush(
                new ProjectMembership(alphaProject, employeeUser2, ProjectMembershipRole.MEMBER)
        );

        // Beta membership
        projectMembershipRepository.saveAndFlush(
                new ProjectMembership(betaProject, employeeUser2, ProjectMembershipRole.MEMBER)
        );
    }

    private User createUser(String email, Role role) {
        User user = new User(email, passwordEncoder.encode("Password123!"), role);
        return userRepository.saveAndFlush(user);
    }

    private String createToken(User user) {
        return jwtService.generateToken(user);
    }

    private Task createProjectTask(String title, Project project, TaskStatus status, Integer progress) {
        Task task = new Task(title, "Description for " + title, status, TaskPriority.HIGH, 10, LocalDate.of(2026, 5, 15), project);
        task.setProgressPercentage(progress);
        if (status == TaskStatus.IN_PROGRESS || status == TaskStatus.COMPLETED) {
            task.setStartedAt(LocalDateTime.of(2026, 3, 1, 9, 0));
        }
        if (status == TaskStatus.COMPLETED) {
            task.setCompletedAt(LocalDateTime.of(2026, 3, 10, 17, 0));
        }
        return taskRepository.saveAndFlush(task);
    }

    private Task createStandaloneTask(String title) {
        Task task = new Task(title, "Description for " + title, TaskStatus.TODO, TaskPriority.LOW, 5, LocalDate.of(2026, 6, 1));
        return taskRepository.saveAndFlush(task);
    }

    private TaskAssignment assign(Task task, User employee) {
        TaskAssignment assignment = new TaskAssignment(task, employee);
        return taskAssignmentRepository.saveAndFlush(assignment);
    }

    @Nested
    @DisplayName("Basic Behavior & Structure Tests")
    class BasicBehaviorTests {

        @Test
        @DisplayName("1. Existing project overview returns 200 OK with accurate project metadata")
        void existingProjectReturns200WithAccurateMetadata() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$.projectName", is("Alpha Project")))
                    .andExpect(jsonPath("$.description", is("Alpha Description")))
                    .andExpect(jsonPath("$.status", is("ACTIVE")))
                    .andExpect(jsonPath("$.managerId", is(managerUser.getId().intValue())))
                    .andExpect(jsonPath("$.managerEmail", is(managerUser.getEmail())))
                    .andExpect(jsonPath("$.startDate", is("2026-01-01")))
                    .andExpect(jsonPath("$.targetEndDate", is("2026-06-30")));
        }

        @Test
        @DisplayName("2. Nonexistent project returns 404 Not Found")
        void nonexistentProjectReturns404() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/9999/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("Project not found with ID: 9999"));
        }

        @Test
        @DisplayName("3. Empty project returns 200 OK with empty arrays for members and tasks")
        void emptyProjectReturns200WithEmptyArrays() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + emptyProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(emptyProject.getId().intValue())))
                    .andExpect(jsonPath("$.members", is(empty())))
                    .andExpect(jsonPath("$.tasks", is(empty())));
        }

        @Test
        @DisplayName("4. Overview returns both primary and alias identifiers (projectId and id, projectName and name)")
        void overviewProvidesAliases() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$.id", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$.projectName", is("Alpha Project")))
                    .andExpect(jsonPath("$.name", is("Alpha Project")));
        }
    }

    @Nested
    @DisplayName("Workforce & Membership Tests")
    class WorkforceMembershipTests {

        @Test
        @DisplayName("5. All active project members are accurately represented")
        void allProjectMembersRepresented() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.members", hasSize(2)))
                    .andExpect(jsonPath("$.members[*].employeeEmail", hasItem("employee1.view@example.com")))
                    .andExpect(jsonPath("$.members[*].employeeEmail", hasItem("employee2.view@example.com")))
                    .andExpect(jsonPath("$.members[*].role", hasItem("LEAD")))
                    .andExpect(jsonPath("$.members[*].role", hasItem("MEMBER")));
        }

        @Test
        @DisplayName("6. Unrelated employees not in project are excluded from members")
        void unrelatedEmployeesExcludedFromMembers() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.members[*].employeeEmail", org.hamcrest.Matchers.not(hasItem("unrelated.emp@example.com"))));
        }

        @Test
        @DisplayName("7. Membership information contains joined date and does NOT leak password")
        void membershipInformationDoesNotLeakPasswords() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.members[0].joinedAt", notNullValue()))
                    .andExpect(jsonPath("$.members[0].password").doesNotExist())
                    .andExpect(jsonPath("$.members[0].passwordHash").doesNotExist());
        }
    }

    @Nested
    @DisplayName("Task Information & Execution State Tests")
    class TaskInformationTests {

        @Test
        @DisplayName("8. All project tasks are represented with execution metadata")
        void allProjectTasksRepresentedWithExecutionMetadata() throws Exception {
            Task task1 = createProjectTask("Design Task", alphaProject, TaskStatus.IN_PROGRESS, 60);
            Task task2 = createProjectTask("Testing Task", alphaProject, TaskStatus.COMPLETED, 100);

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tasks", hasSize(2)))
                    .andExpect(jsonPath("$.tasks[?(@.title == 'Design Task')].status").value("IN_PROGRESS"))
                    .andExpect(jsonPath("$.tasks[?(@.title == 'Design Task')].progressPercentage").value(60))
                    .andExpect(jsonPath("$.tasks[?(@.title == 'Design Task')].startedAt", notNullValue()))
                    .andExpect(jsonPath("$.tasks[?(@.title == 'Design Task')].completedAt", hasItem(nullValue())))
                    .andExpect(jsonPath("$.tasks[?(@.title == 'Testing Task')].status").value("COMPLETED"))
                    .andExpect(jsonPath("$.tasks[?(@.title == 'Testing Task')].progressPercentage").value(100))
                    .andExpect(jsonPath("$.tasks[?(@.title == 'Testing Task')].startedAt", notNullValue()))
                    .andExpect(jsonPath("$.tasks[?(@.title == 'Testing Task')].completedAt", notNullValue()));
        }

        @Test
        @DisplayName("9. Standalone tasks are excluded from project overview")
        void standaloneTasksExcludedFromOverview() throws Exception {
            createProjectTask("Project Task", alphaProject, TaskStatus.TODO, 0);
            createStandaloneTask("Standalone Task");

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tasks", hasSize(1)))
                    .andExpect(jsonPath("$.tasks[0].title", is("Project Task")));
        }

        @Test
        @DisplayName("10. Tasks belonging to another project are excluded")
        void tasksFromAnotherProjectExcluded() throws Exception {
            createProjectTask("Alpha Task", alphaProject, TaskStatus.TODO, 0);
            createProjectTask("Beta Task", betaProject, TaskStatus.TODO, 0);

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tasks", hasSize(1)))
                    .andExpect(jsonPath("$.tasks[0].title", is("Alpha Task")));
        }
    }

    @Nested
    @DisplayName("Assignment Representation & Isolation Tests")
    class AssignmentRepresentationTests {

        @Test
        @DisplayName("14. Task assignments are represented with assigned employee IDs and details")
        void taskAssignmentsRepresentedCorrectly() throws Exception {
            Task task = createProjectTask("Alpha Task", alphaProject, TaskStatus.IN_PROGRESS, 50);
            assign(task, employeeUser1);

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tasks[0].assignedEmployeeIds", hasSize(1)))
                    .andExpect(jsonPath("$.tasks[0].assignedEmployeeIds[0]", is(employeeUser1.getId().intValue())))
                    .andExpect(jsonPath("$.tasks[0].assignments", hasSize(1)))
                    .andExpect(jsonPath("$.tasks[0].assignments[0].employeeId", is(employeeUser1.getId().intValue())))
                    .andExpect(jsonPath("$.tasks[0].assignments[0].employeeEmail", is(employeeUser1.getEmail())))
                    .andExpect(jsonPath("$.tasks[0].assignments[0].assignedAt", notNullValue()));
        }

        @Test
        @DisplayName("15. Assignments from another project tasks are excluded")
        void assignmentsFromAnotherProjectExcluded() throws Exception {
            Task alphaTask = createProjectTask("Alpha Task", alphaProject, TaskStatus.TODO, 0);
            Task betaTask = createProjectTask("Beta Task", betaProject, TaskStatus.TODO, 0);

            assign(alphaTask, employeeUser1);
            assign(betaTask, employeeUser2);

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tasks", hasSize(1)))
                    .andExpect(jsonPath("$.tasks[0].assignedEmployeeIds", contains(employeeUser1.getId().intValue())));
        }

        @Test
        @DisplayName("16. Unassigned project tasks have empty assignments array")
        void unassignedProjectTaskHasEmptyAssignments() throws Exception {
            createProjectTask("Unassigned Task", alphaProject, TaskStatus.TODO, 0);

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tasks[0].assignedEmployeeIds", is(empty())))
                    .andExpect(jsonPath("$.tasks[0].assignments", is(empty())));
        }
    }

    @Nested
    @DisplayName("Lifecycle State Views")
    class LifecycleStateTests {

        @Test
        @DisplayName("17. PLANNING project view")
        void planningProjectView() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + emptyProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("PLANNING")));
        }

        @Test
        @DisplayName("18. ACTIVE project view")
        void activeProjectView() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("ACTIVE")));
        }

        @Test
        @DisplayName("19. ON_HOLD project view")
        void onHoldProjectView() throws Exception {
            alphaProject.setStatus(ProjectStatus.ON_HOLD);
            projectRepository.saveAndFlush(alphaProject);

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("ON_HOLD")));
        }

        @Test
        @DisplayName("20. COMPLETED project view is viewable and read-only")
        void completedProjectView() throws Exception {
            alphaProject.setStatus(ProjectStatus.COMPLETED);
            projectRepository.saveAndFlush(alphaProject);

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("COMPLETED")));
        }

        @Test
        @DisplayName("21. CANCELLED project view is viewable and read-only")
        void cancelledProjectView() throws Exception {
            alphaProject.setStatus(ProjectStatus.CANCELLED);
            projectRepository.saveAndFlush(alphaProject);

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("CANCELLED")));
        }
    }

    @Nested
    @DisplayName("Authorization & RBAC Matrix Tests")
    class AuthorizationTests {

        @Test
        @DisplayName("22. HR user is forbidden from accessing project overview (403 Forbidden)")
        void hrForbidden() throws Exception {
            String token = createToken(hrUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("23. MANAGER user is allowed to access project overview (200 OK)")
        void managerAllowed() throws Exception {
            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())));
        }

        @Test
        @DisplayName("24. ADMIN user is allowed to access project overview (200 OK)")
        void adminAllowed() throws Exception {
            String token = createToken(adminUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())));
        }

        @Test
        @DisplayName("25. EMPLOYEE user receives 403 Forbidden")
        void employeeForbidden() throws Exception {
            String token = createToken(employeeUser1);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("26. CANDIDATE user receives 403 Forbidden")
        void candidateForbidden() throws Exception {
            String token = createToken(candidateUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("27. Unauthenticated request receives 401 Unauthorized")
        void unauthenticatedReturns401() throws Exception {
            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Integrity & Non-Mutation Tests")
    class IntegrityTests {

        @Test
        @DisplayName("28. Project A never exposes Project B members, tasks, or assignments")
        void projectAIsoaltionFromProjectB() throws Exception {
            Task aTask = createProjectTask("A Task", alphaProject, TaskStatus.TODO, 0);
            Task bTask = createProjectTask("B Task", betaProject, TaskStatus.TODO, 0);
            assign(aTask, employeeUser1);
            assign(bTask, employeeUser2);

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.projectId", is(alphaProject.getId().intValue())))
                    .andExpect(jsonPath("$.tasks", hasSize(1)))
                    .andExpect(jsonPath("$.tasks[0].title", is("A Task")))
                    .andExpect(jsonPath("$.tasks[0].assignedEmployeeIds", contains(employeeUser1.getId().intValue())));
        }

        @Test
        @DisplayName("29. No database mutation occurs while retrieving project overview")
        void noDatabaseMutationOccurs() throws Exception {
            createProjectTask("Static Task", alphaProject, TaskStatus.TODO, 0);

            long initialProjectCount = projectRepository.count();
            long initialMembershipCount = projectMembershipRepository.count();
            long initialTaskCount = taskRepository.count();
            long initialAssignmentCount = taskAssignmentRepository.count();

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());

            assertThat(projectRepository.count()).isEqualTo(initialProjectCount);
            assertThat(projectMembershipRepository.count()).isEqualTo(initialMembershipCount);
            assertThat(taskRepository.count()).isEqualTo(initialTaskCount);
            assertThat(taskAssignmentRepository.count()).isEqualTo(initialAssignmentCount);
        }

        @Test
        @DisplayName("30. Works safely under spring.jpa.open-in-view=false without LazyInitializationException")
        void worksSafelyWithOpenInViewFalse() throws Exception {
            Task task = createProjectTask("Complex Task", alphaProject, TaskStatus.IN_PROGRESS, 70);
            assign(task, employeeUser1);

            String token = createToken(managerUser);

            mockMvc.perform(get("/api/projects/" + alphaProject.getId() + "/overview")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.members", hasSize(2)))
                    .andExpect(jsonPath("$.tasks", hasSize(1)))
                    .andExpect(jsonPath("$.tasks[0].assignments", hasSize(1)))
                    .andExpect(jsonPath("$.tasks[0].assignments[0].employeeEmail", is(employeeUser1.getEmail())));
        }
    }

    private static org.hamcrest.Matcher<Iterable<? extends Integer>> contains(Integer value) {
        return org.hamcrest.Matchers.contains(value);
    }
}
