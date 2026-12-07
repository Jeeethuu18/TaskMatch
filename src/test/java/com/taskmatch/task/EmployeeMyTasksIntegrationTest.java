package com.taskmatch.task;

import com.taskmatch.auth.jwt.JwtService;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.project.ProjectStatus;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.dto.EmployeeTaskResponse;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Non-transactional integration test suite verifying GET /api/tasks/my and related employee
 * task lookups under production-faithful spring.jpa.open-in-view=false session boundaries
 * against the isolated disposable PostgreSQL database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class EmployeeMyTasksIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private TaskService taskService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Value("${spring.jpa.open-in-view}")
    private boolean openInView;

    private User manager;
    private User employee1;
    private User employee2;
    private User hrUser;
    private Project alphaProject;
    private Project betaProject;

    @BeforeEach
    void verifyIsolatedDatabaseAndSeedActors() {
        String currentDatabase = jdbcTemplate.queryForObject("SELECT current_database()", String.class);
        assertThat(currentDatabase)
                .as("Integration tests must run against isolated disposable database, never persistent dev DB")
                .isNotNull()
                .isNotEqualTo("taskmatch");
        assertThat(openInView).isFalse();

        manager = createUser("mgr.mytasks@taskmatch.test", Role.MANAGER);
        employee1 = createUser("emp1.mytasks@taskmatch.test", Role.EMPLOYEE);
        employee2 = createUser("emp2.mytasks@taskmatch.test", Role.EMPLOYEE);
        hrUser = createUser("hr.mytasks@taskmatch.test", Role.HR);

        alphaProject = projectRepository.saveAndFlush(new Project(
                "E2E Core Architecture",
                "Alpha project for task isolation verification",
                manager,
                ProjectStatus.ACTIVE,
                LocalDate.now(),
                LocalDate.now().plusMonths(3)
        ));
        betaProject = projectRepository.saveAndFlush(new Project(
                "Observability Pipeline",
                "Beta project for multi-project verification",
                manager,
                ProjectStatus.ACTIVE,
                LocalDate.now(),
                LocalDate.now().plusMonths(4)
        ));
    }

    private User createUser(String email, Role role) {
        return userRepository.saveAndFlush(new User(email, passwordEncoder.encode("Password123!"), role));
    }

    private Task createTask(String title, Project project, TaskStatus status, TaskPriority priority, int hours, LocalDate dueDate) {
        Task task = new Task(title, "Description for " + title, status, priority, hours, dueDate, project);
        return taskRepository.saveAndFlush(task);
    }

    private void assign(Task task, User employee) {
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employee));
    }

    @Test
    @DisplayName("GET /api/tasks/my succeeds with open-in-view=false for project and standalone tasks with full project metadata")
    void getMyTasksReturnsProjectAndStandaloneTasksWithoutLazyException() throws Exception {
        Task projectTask = createTask(
                "E2E Hardening Service",
                alphaProject,
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH,
                10,
                LocalDate.now().plusDays(5)
        );
        projectTask.setProgressPercentage(55);
        projectTask.setStartedAt(LocalDateTime.now().minusHours(4));
        projectTask = taskRepository.saveAndFlush(projectTask);

        Task standaloneTask = createTask(
                "Security Audit Checklist",
                null,
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                4,
                LocalDate.now().plusDays(3)
        );

        assign(projectTask, employee1);
        assign(standaloneTask, employee1);

        String emp1Token = jwtService.generateToken(employee1);

        mockMvc.perform(get("/api/tasks/my")
                        .header("Authorization", "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("E2E Hardening Service", "Security Audit Checklist")))
                .andExpect(jsonPath("$[?(@.title == 'E2E Hardening Service')].projectId", containsInAnyOrder(alphaProject.getId().intValue())))
                .andExpect(jsonPath("$[?(@.title == 'E2E Hardening Service')].projectName", containsInAnyOrder("E2E Core Architecture")))
                .andExpect(jsonPath("$[?(@.title == 'E2E Hardening Service')].progressPercentage", containsInAnyOrder(55)))
                .andExpect(jsonPath("$[?(@.title == 'Security Audit Checklist')].projectId").value(org.hamcrest.Matchers.contains(nullValue())))
                .andExpect(jsonPath("$[?(@.title == 'Security Audit Checklist')].projectName").value(org.hamcrest.Matchers.contains(nullValue())));

        // Also verify direct service retrieval + EmployeeTaskResponse.from mapping outside any open session
        List<Task> fetchedTasks = taskService.getTasksForEmployee(employee1.getId());
        assertThat(fetchedTasks).hasSize(2);
        Task loadedProjectTask = fetchedTasks.stream()
                .filter(t -> "E2E Hardening Service".equals(t.getTitle()))
                .findFirst()
                .orElseThrow();
        assertThat(Persistence.getPersistenceUtil().isLoaded(loadedProjectTask)).isTrue();
        assertThat(Persistence.getPersistenceUtil().isLoaded(loadedProjectTask.getProject())).isTrue();

        EmployeeTaskResponse mapped = EmployeeTaskResponse.from(loadedProjectTask);
        assertThat(mapped.getProjectId()).isEqualTo(alphaProject.getId());
        assertThat(mapped.getProjectName()).isEqualTo("E2E Core Architecture");
    }

    @Test
    @DisplayName("GET /api/tasks/my enforces employee isolation, status filtering, and RBAC without open session")
    void getMyTasksPreservesScopingFilteringAndRbac() throws Exception {
        Task emp1InProgress = createTask("Emp1 Active Task", alphaProject, TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 8, LocalDate.now().plusDays(2));
        Task emp1Todo = createTask("Emp1 Backlog Task", betaProject, TaskStatus.TODO, TaskPriority.LOW, 3, LocalDate.now().plusDays(8));
        Task emp2Task = createTask("Emp2 Private Task", alphaProject, TaskStatus.TODO, TaskPriority.CRITICAL, 6, LocalDate.now().plusDays(1));
        createTask("Unassigned Task", alphaProject, TaskStatus.TODO, TaskPriority.LOW, 2, LocalDate.now().plusDays(4));

        assign(emp1InProgress, employee1);
        assign(emp1Todo, employee1);
        assign(emp2Task, employee2);

        String emp1Token = jwtService.generateToken(employee1);
        String hrToken = jwtService.generateToken(hrUser);

        mockMvc.perform(get("/api/tasks/my")
                        .param("status", "IN_PROGRESS")
                        .header("Authorization", "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(emp1InProgress.getId().intValue())))
                .andExpect(jsonPath("$[0].title", is("Emp1 Active Task")))
                .andExpect(jsonPath("$[0].projectName", is("E2E Core Architecture")));

        mockMvc.perform(get("/api/tasks/my")
                        .header("Authorization", "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Emp1 Active Task", "Emp1 Backlog Task")));

        // RBAC unchanged
        mockMvc.perform(get("/api/tasks/my"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/tasks/my")
                        .header("Authorization", "Bearer " + hrToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/tasks/my executes constant SQL query count across multiple tasks and projects (no N+1)")
    void getMyTasksExecutesConstantQueryCountWithoutNPlusOne() throws Exception {
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);

        String emp1Token = jwtService.generateToken(employee1);

        // Baseline: 1 assigned project task
        Task firstTask = createTask("Task 1", alphaProject, TaskStatus.TODO, TaskPriority.MEDIUM, 4, LocalDate.now().plusDays(3));
        assign(firstTask, employee1);

        stats.clear();
        mockMvc.perform(get("/api/tasks/my")
                        .header("Authorization", "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        long queriesFor1Task = stats.getPrepareStatementCount();

        // Expand to 8 assigned tasks across 4 distinct projects + standalone tasks
        Project gammaProject = projectRepository.saveAndFlush(new Project(
                "Gamma Platform", "Gamma", manager, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(2)));
        Project deltaProject = projectRepository.saveAndFlush(new Project(
                "Delta Security", "Delta", manager, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(2)));

        Project[] projects = {alphaProject, betaProject, gammaProject, deltaProject, null, alphaProject, betaProject};
        for (int i = 0; i < projects.length; i++) {
            Task t = createTask("Task " + (i + 2), projects[i], TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 5, LocalDate.now().plusDays(i + 2));
            assign(t, employee1);
        }

        stats.clear();
        mockMvc.perform(get("/api/tasks/my")
                        .header("Authorization", "Bearer " + emp1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)));
        long queriesFor8Tasks = stats.getPrepareStatementCount();

        assertThat(queriesFor1Task).isBetween(1L, 3L);
        assertThat(queriesFor8Tasks)
                .as("SQL statement count must remain constant as task and project count grows (no N+1)")
                .isEqualTo(queriesFor1Task);
    }
}
