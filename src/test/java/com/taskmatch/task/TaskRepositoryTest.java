package com.taskmatch.task;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.project.ProjectStatus;
import com.taskmatch.repository.UserRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class TaskRepositoryTest {

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Should persist Task successfully and assign generated ID and timestamps")
    void shouldPersistTaskSuccessfully() {
        Task task = new Task(
                "Build Authentication Flow",
                "Implement login, registration, and JWT issuance.",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                16,
                LocalDate.of(2026, 10, 15)
        );

        Task saved = taskRepository.saveAndFlush(task);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getTitle()).isEqualTo("Build Authentication Flow");
        assertThat(saved.getDescription()).isEqualTo("Implement login, registration, and JWT issuance.");
        assertThat(saved.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(saved.getPriority()).isEqualTo(TaskPriority.HIGH);
        assertThat(saved.getEstimatedHours()).isEqualTo(16);
        assertThat(saved.getDueDate()).isEqualTo(LocalDate.of(2026, 10, 15));
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should retrieve a persisted task by ID")
    void shouldRetrieveTaskById() {
        Task task = new Task(
                "Design Database Schema",
                "Draft ER diagrams and constraints.",
                TaskStatus.IN_PROGRESS,
                TaskPriority.MEDIUM
        );
        Task saved = taskRepository.saveAndFlush(task);

        Optional<Task> retrieved = taskRepository.findById(saved.getId());

        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getTitle()).isEqualTo("Design Database Schema");
        assertThat(retrieved.get().getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(retrieved.get().getPriority()).isEqualTo(TaskPriority.MEDIUM);
    }

    @Test
    @DisplayName("Should persist task with optional nullable fields (null description, estimatedHours, dueDate)")
    void shouldPersistTaskWithNullableFields() {
        Task task = new Task(
                "Refactor Legacy Code",
                null,
                TaskStatus.TODO,
                TaskPriority.LOW,
                null,
                null
        );

        Task saved = taskRepository.saveAndFlush(task);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getDescription()).isNull();
        assertThat(saved.getEstimatedHours()).isNull();
        assertThat(saved.getDueDate()).isNull();

        Optional<Task> retrieved = taskRepository.findById(saved.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getDescription()).isNull();
        assertThat(retrieved.get().getEstimatedHours()).isNull();
        assertThat(retrieved.get().getDueDate()).isNull();
    }

    @Test
    @DisplayName("Should persist all TaskStatus enum values correctly as STRING")
    void shouldPersistAllTaskStatusValues() {
        for (TaskStatus status : TaskStatus.values()) {
            Task task = new Task("Task for " + status, "Description", status, TaskPriority.MEDIUM);
            Task saved = taskRepository.saveAndFlush(task);

            Optional<Task> retrieved = taskRepository.findById(saved.getId());
            assertThat(retrieved).isPresent();
            assertThat(retrieved.get().getStatus()).isEqualTo(status);
        }
    }

    @Test
    @DisplayName("Should persist all TaskPriority enum values correctly as STRING")
    void shouldPersistAllTaskPriorityValues() {
        for (TaskPriority priority : TaskPriority.values()) {
            Task task = new Task("Task for " + priority, "Description", TaskStatus.TODO, priority);
            Task saved = taskRepository.saveAndFlush(task);

            Optional<Task> retrieved = taskRepository.findById(saved.getId());
            assertThat(retrieved).isPresent();
            assertThat(retrieved.get().getPriority()).isEqualTo(priority);
        }
    }

    @Test
    @DisplayName("Should persist estimatedHours and dueDate accurately")
    void shouldPersistEstimatedHoursAndDueDate() {
        LocalDate deadline = LocalDate.now().plusDays(14);
        Task task = new Task("Sprint Planning", "Quarterly goals", TaskStatus.TODO, TaskPriority.CRITICAL, 0, deadline);

        Task saved = taskRepository.saveAndFlush(task);

        Optional<Task> retrieved = taskRepository.findById(saved.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getEstimatedHours()).isEqualTo(0);
        assertThat(retrieved.get().getDueDate()).isEqualTo(deadline);
    }

    @Test
    @DisplayName("Should populate createdAt and updatedAt automatically upon insertion")
    void shouldPopulateTimestampsOnCreate() {
        Task task = new Task("Timestamp Test", "Testing PrePersist", TaskStatus.TODO, TaskPriority.LOW);
        Task saved = taskRepository.saveAndFlush(task);

        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getCreatedAt()).isBeforeOrEqualTo(LocalDateTime.now());
        assertThat(saved.getUpdatedAt()).isBeforeOrEqualTo(LocalDateTime.now());
    }

    @Test
    @DisplayName("Should update updatedAt on modification while createdAt remains unchanged without tight timing")
    void shouldUpdateTaskAndRefreshUpdatedAtWhileKeepingCreatedAtIntact() throws InterruptedException {
        Task task = new Task(
                "Initial Title",
                "Initial Description",
                TaskStatus.TODO,
                TaskPriority.LOW,
                4,
                LocalDate.now().plusDays(5)
        );
        Task saved = taskRepository.saveAndFlush(task);

        LocalDateTime initialCreatedAt = saved.getCreatedAt();
        LocalDateTime initialUpdatedAt = saved.getUpdatedAt();

        assertThat(initialCreatedAt).isNotNull();
        assertThat(initialUpdatedAt).isNotNull();

        // 50ms pause ensures clean temporal separation across diverse operating systems and database clock resolutions
        Thread.sleep(50);

        saved.setTitle("Updated Title");
        saved.setStatus(TaskStatus.IN_PROGRESS);
        saved.setPriority(TaskPriority.HIGH);
        Task updated = taskRepository.saveAndFlush(saved);

        assertThat(updated.getTitle()).isEqualTo("Updated Title");
        assertThat(updated.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(updated.getPriority()).isEqualTo(TaskPriority.HIGH);
        assertThat(updated.getCreatedAt()).isEqualTo(initialCreatedAt);
        assertThat(updated.getUpdatedAt()).isAfter(initialUpdatedAt);
    }

    @Test
    @DisplayName("Should filter tasks by status using findByStatus")
    void shouldFindByStatus() {
        taskRepository.saveAndFlush(new Task("Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.LOW));
        taskRepository.saveAndFlush(new Task("Task 2", "Desc 2", TaskStatus.TODO, TaskPriority.MEDIUM));
        taskRepository.saveAndFlush(new Task("Task 3", "Desc 3", TaskStatus.IN_PROGRESS, TaskPriority.HIGH));
        taskRepository.saveAndFlush(new Task("Task 4", "Desc 4", TaskStatus.COMPLETED, TaskPriority.CRITICAL));

        List<Task> todoTasks = taskRepository.findByStatus(TaskStatus.TODO);
        List<Task> inProgressTasks = taskRepository.findByStatus(TaskStatus.IN_PROGRESS);
        List<Task> completedTasks = taskRepository.findByStatus(TaskStatus.COMPLETED);
        List<Task> cancelledTasks = taskRepository.findByStatus(TaskStatus.CANCELLED);

        assertThat(todoTasks).hasSize(2);
        assertThat(todoTasks).allMatch(t -> t.getStatus() == TaskStatus.TODO);
        assertThat(inProgressTasks).hasSize(1);
        assertThat(completedTasks).hasSize(1);
        assertThat(cancelledTasks).isEmpty();
    }

    @Test
    @DisplayName("Should filter tasks by priority using findByPriority")
    void shouldFindByPriority() {
        taskRepository.saveAndFlush(new Task("Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.CRITICAL));
        taskRepository.saveAndFlush(new Task("Task 2", "Desc 2", TaskStatus.IN_PROGRESS, TaskPriority.CRITICAL));
        taskRepository.saveAndFlush(new Task("Task 3", "Desc 3", TaskStatus.TODO, TaskPriority.HIGH));
        taskRepository.saveAndFlush(new Task("Task 4", "Desc 4", TaskStatus.COMPLETED, TaskPriority.LOW));

        List<Task> criticalTasks = taskRepository.findByPriority(TaskPriority.CRITICAL);
        List<Task> highTasks = taskRepository.findByPriority(TaskPriority.HIGH);
        List<Task> mediumTasks = taskRepository.findByPriority(TaskPriority.MEDIUM);
        List<Task> lowTasks = taskRepository.findByPriority(TaskPriority.LOW);

        assertThat(criticalTasks).hasSize(2);
        assertThat(criticalTasks).allMatch(t -> t.getPriority() == TaskPriority.CRITICAL);
        assertThat(highTasks).hasSize(1);
        assertThat(mediumTasks).isEmpty();
        assertThat(lowTasks).hasSize(1);
    }

    @Test
    @DisplayName("Should return empty list when no tasks match status or priority query")
    void shouldReturnEmptyResultsWhenNoTasksMatch() {
        List<Task> emptyStatusResults = taskRepository.findByStatus(TaskStatus.COMPLETED);
        List<Task> emptyPriorityResults = taskRepository.findByPriority(TaskPriority.CRITICAL);

        assertThat(emptyStatusResults).isEmpty();
        assertThat(emptyPriorityResults).isEmpty();
    }

    @Test
    @DisplayName("Should satisfy JPA-safe equals and hashCode contracts")
    void shouldSatisfyEqualsAndHashCodeSafely() {
        Task task1 = taskRepository.saveAndFlush(new Task("Task A", "Desc", TaskStatus.TODO, TaskPriority.LOW));
        Task task2 = taskRepository.findById(task1.getId()).orElseThrow();
        Task task3 = taskRepository.saveAndFlush(new Task("Task B", "Desc", TaskStatus.TODO, TaskPriority.HIGH));

        // Identity equality
        assertThat(task1).isEqualTo(task1);

        // Same ID equality
        assertThat(task1).isEqualTo(task2);
        assertThat(task1.hashCode()).isEqualTo(task2.hashCode());

        // Different ID inequality
        assertThat(task1).isNotEqualTo(task3);

        // Null and different type inequality
        assertThat(task1).isNotEqualTo(null);
        assertThat(task1).isNotEqualTo("some string");

        // Transient entity (null ID)
        Task transientTask = new Task("Transient", "Desc", TaskStatus.TODO, TaskPriority.LOW);
        assertThat(transientTask).isNotEqualTo(task1);
        assertThat(task1).isNotEqualTo(transientTask);
    }

    @Test
    @DisplayName("Should provide safe toString without recursive references or sensitive leakage")
    void shouldProvideSafeToString() {
        Task task = taskRepository.saveAndFlush(new Task(
                "Verify toString",
                "Detailed description that should be excluded from brief toString",
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH,
                8,
                LocalDate.of(2026, 12, 1)
        ));

        String str = task.toString();

        assertThat(str).contains("Task{");
        assertThat(str).contains("id=" + task.getId());
        assertThat(str).contains("title='Verify toString'");
        assertThat(str).contains("status=IN_PROGRESS");
        assertThat(str).contains("priority=HIGH");
        assertThat(str).contains("estimatedHours=8");
        assertThat(str).contains("dueDate=2026-12-01");
        assertThat(str).contains("createdAt=" + task.getCreatedAt());
        assertThat(str).contains("updatedAt=" + task.getUpdatedAt());
    }

    @Test
    @DisplayName("Should validate title constraints (null, blank, whitespace, over 150 chars) via Bean Validation")
    void shouldValidateTitleConstraints() {
        // Null title
        Task nullTitle = new Task(null, "Desc", TaskStatus.TODO, TaskPriority.MEDIUM);
        Set<ConstraintViolation<Task>> nullViolations = validator.validate(nullTitle);
        assertThat(nullViolations).anyMatch(v -> v.getPropertyPath().toString().equals("title"));

        // Blank title (empty string)
        Task emptyTitle = new Task("", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM);
        Set<ConstraintViolation<Task>> emptyViolations = validator.validate(emptyTitle);
        assertThat(emptyViolations).anyMatch(v -> v.getPropertyPath().toString().equals("title"));

        // Blank title (whitespace only)
        Task whitespaceTitle = new Task("   ", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM);
        Set<ConstraintViolation<Task>> wsViolations = validator.validate(whitespaceTitle);
        assertThat(wsViolations).anyMatch(v -> v.getPropertyPath().toString().equals("title"));

        // Over-length title (> 150 characters)
        Task overLengthTitle = new Task("T".repeat(151), "Desc", TaskStatus.TODO, TaskPriority.MEDIUM);
        Set<ConstraintViolation<Task>> overLengthViolations = validator.validate(overLengthTitle);
        assertThat(overLengthViolations).anyMatch(v -> v.getPropertyPath().toString().equals("title"));

        // Exactly 150 characters is valid
        Task maxLengthTitle = new Task("T".repeat(150), "Desc", TaskStatus.TODO, TaskPriority.MEDIUM);
        Set<ConstraintViolation<Task>> maxLengthViolations = validator.validate(maxLengthTitle);
        assertThat(maxLengthViolations).noneMatch(v -> v.getPropertyPath().toString().equals("title"));
    }

    @Test
    @DisplayName("Should validate status and priority constraints via Bean Validation")
    void shouldValidateStatusAndPriorityConstraints() {
        // Null status
        Task nullStatus = new Task("Valid Title", "Desc", null, TaskPriority.MEDIUM);
        Set<ConstraintViolation<Task>> statusViolations = validator.validate(nullStatus);
        assertThat(statusViolations).anyMatch(v -> v.getPropertyPath().toString().equals("status"));

        // Null priority
        Task nullPriority = new Task("Valid Title", "Desc", TaskStatus.TODO, null);
        Set<ConstraintViolation<Task>> priorityViolations = validator.validate(nullPriority);
        assertThat(priorityViolations).anyMatch(v -> v.getPropertyPath().toString().equals("priority"));
    }

    @Test
    @DisplayName("Should validate estimatedHours non-negative constraint via Bean Validation")
    void shouldValidateEstimatedHoursConstraint() {
        // Negative estimated hours (-1)
        Task negativeHours = new Task("Valid Title", "Desc", TaskStatus.TODO, TaskPriority.LOW, -1, LocalDate.now());
        Set<ConstraintViolation<Task>> negativeViolations = validator.validate(negativeHours);
        assertThat(negativeViolations).anyMatch(v -> v.getPropertyPath().toString().equals("estimatedHours"));

        // Negative estimated hours (-10)
        Task largeNegativeHours = new Task("Valid Title", "Desc", TaskStatus.TODO, TaskPriority.LOW, -10, LocalDate.now());
        Set<ConstraintViolation<Task>> largeNegViolations = validator.validate(largeNegativeHours);
        assertThat(largeNegViolations).anyMatch(v -> v.getPropertyPath().toString().equals("estimatedHours"));

        // Zero estimated hours is valid
        Task zeroHours = new Task("Valid Title", "Desc", TaskStatus.TODO, TaskPriority.LOW, 0, LocalDate.now());
        Set<ConstraintViolation<Task>> zeroViolations = validator.validate(zeroHours);
        assertThat(zeroViolations).noneMatch(v -> v.getPropertyPath().toString().equals("estimatedHours"));

        // Positive estimated hours is valid
        Task positiveHours = new Task("Valid Title", "Desc", TaskStatus.TODO, TaskPriority.LOW, 40, LocalDate.now());
        Set<ConstraintViolation<Task>> posViolations = validator.validate(positiveHours);
        assertThat(posViolations).noneMatch(v -> v.getPropertyPath().toString().equals("estimatedHours"));

        // Null estimated hours is valid (optional field)
        Task nullHours = new Task("Valid Title", "Desc", TaskStatus.TODO, TaskPriority.LOW, null, LocalDate.now());
        Set<ConstraintViolation<Task>> nullViolations = validator.validate(nullHours);
        assertThat(nullViolations).noneMatch(v -> v.getPropertyPath().toString().equals("estimatedHours"));
    }

    @Test
    @DisplayName("Should produce no constraint violations for a completely valid task")
    void shouldValidateCompletelyValidTask() {
        Task validTask = new Task(
                "Integrate Payment Gateway",
                "Connect Stripe webhook and checkout sessions",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                24,
                LocalDate.now().plusWeeks(2)
        );

        Set<ConstraintViolation<Task>> violations = validator.validate(validTask);

        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("findByStatusAndPriority should return matching tasks")
    void shouldFindTasksByStatusAndPriority() {
        Task t1 = taskRepository.saveAndFlush(new Task("Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.HIGH));
        Task t2 = taskRepository.saveAndFlush(new Task("Task 2", "Desc 2", TaskStatus.TODO, TaskPriority.LOW));
        Task t3 = taskRepository.saveAndFlush(new Task("Task 3", "Desc 3", TaskStatus.IN_PROGRESS, TaskPriority.HIGH));

        List<Task> results = taskRepository.findByStatusAndPriority(TaskStatus.TODO, TaskPriority.HIGH);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getId()).isEqualTo(t1.getId());
    }

    @Test
    @DisplayName("findByStatusAndPriority should return empty list when no tasks match")
    void shouldReturnEmptyWhenNoTasksMatchStatusAndPriority() {
        taskRepository.saveAndFlush(new Task("Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.HIGH));

        List<Task> results = taskRepository.findByStatusAndPriority(TaskStatus.CANCELLED, TaskPriority.CRITICAL);

        assertThat(results).isEmpty();
    }

    @Test
    @DisplayName("findUnassignedTasks should return all tasks when none are assigned")
    void shouldReturnAllTasksWhenNoneAssigned() {
        taskRepository.saveAndFlush(new Task("Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.HIGH));
        taskRepository.saveAndFlush(new Task("Task 2", "Desc 2", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM));

        List<Task> unassigned = taskRepository.findUnassignedTasks();

        assertThat(unassigned).hasSize(2);
    }

    @Test
    @DisplayName("findUnassignedTasks should return only unassigned tasks when some are assigned")
    void shouldReturnOnlyUnassignedTasksWhenSomeAreAssigned() {
        Task t1 = taskRepository.saveAndFlush(new Task("Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.HIGH));
        Task t2 = taskRepository.saveAndFlush(new Task("Task 2", "Desc 2", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM));
        Task t3 = taskRepository.saveAndFlush(new Task("Task 3", "Desc 3", TaskStatus.TODO, TaskPriority.LOW));

        User employee = userRepository.saveAndFlush(new User("emp.repo@example.com", "hash", Role.EMPLOYEE));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, employee));

        List<Task> unassigned = taskRepository.findUnassignedTasks();

        assertThat(unassigned).hasSize(2);
        assertThat(unassigned).extracting(Task::getId).containsExactlyInAnyOrder(t2.getId(), t3.getId());
    }

    @Test
    @DisplayName("findUnassignedTasks should return empty list when all tasks are assigned")
    void shouldReturnEmptyWhenAllTasksAreAssigned() {
        Task t1 = taskRepository.saveAndFlush(new Task("Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.HIGH));
        User employee = userRepository.saveAndFlush(new User("emp.all@example.com", "hash", Role.EMPLOYEE));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(t1, employee));

        List<Task> unassigned = taskRepository.findUnassignedTasks();

        assertThat(unassigned).isEmpty();
    }

    @Test
    @DisplayName("findOverdueTasks should return only active tasks with past due dates")
    void shouldFindOverdueTasksSuccessfully() {
        LocalDate today = LocalDate.now();

        Task t1 = taskRepository.saveAndFlush(new Task("Overdue 1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 5, today.minusDays(1)));
        Task t2 = taskRepository.saveAndFlush(new Task("Overdue 2", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 4, today.minusDays(2)));
        taskRepository.saveAndFlush(new Task("Today", "Desc", TaskStatus.TODO, TaskPriority.LOW, 3, today));
        taskRepository.saveAndFlush(new Task("Future", "Desc", TaskStatus.TODO, TaskPriority.LOW, 3, today.plusDays(1)));
        taskRepository.saveAndFlush(new Task("No Due Date", "Desc", TaskStatus.TODO, TaskPriority.LOW, 3, null));
        taskRepository.saveAndFlush(new Task("Completed Past", "Desc", TaskStatus.COMPLETED, TaskPriority.HIGH, 5, today.minusDays(3)));
        taskRepository.saveAndFlush(new Task("Cancelled Past", "Desc", TaskStatus.CANCELLED, TaskPriority.HIGH, 5, today.minusDays(3)));

        List<Task> overdue = taskRepository.findOverdueTasks(today);

        assertThat(overdue).hasSize(2);
        assertThat(overdue).extracting(Task::getId).containsExactlyInAnyOrder(t1.getId(), t2.getId());
    }

    @Test
    @DisplayName("findOverdueTasksByPriority should return active overdue tasks matching priority")
    void shouldFindOverdueTasksByPrioritySuccessfully() {
        LocalDate today = LocalDate.now();

        Task tHigh = taskRepository.saveAndFlush(new Task("Overdue High", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 5, today.minusDays(1)));
        taskRepository.saveAndFlush(new Task("Overdue Low", "Desc", TaskStatus.TODO, TaskPriority.LOW, 5, today.minusDays(1)));

        List<Task> overdueHigh = taskRepository.findOverdueTasksByPriority(today, TaskPriority.HIGH);

        assertThat(overdueHigh).hasSize(1);
        assertThat(overdueHigh.get(0).getId()).isEqualTo(tHigh.getId());
    }

    @Test
    @DisplayName("findTasksDueBetween should return active tasks within date window")
    void shouldFindTasksDueBetweenSuccessfully() {
        LocalDate today = LocalDate.now();

        Task tToday = taskRepository.saveAndFlush(new Task("Due Today", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 4, today));
        Task tMid = taskRepository.saveAndFlush(new Task("Due in 3 days", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 6, today.plusDays(3)));
        Task tEnd = taskRepository.saveAndFlush(new Task("Due in 7 days", "Desc", TaskStatus.TODO, TaskPriority.LOW, 2, today.plusDays(7)));
        taskRepository.saveAndFlush(new Task("Due in 8 days", "Desc", TaskStatus.TODO, TaskPriority.LOW, 2, today.plusDays(8)));
        taskRepository.saveAndFlush(new Task("Overdue", "Desc", TaskStatus.TODO, TaskPriority.LOW, 2, today.minusDays(1)));
        taskRepository.saveAndFlush(new Task("Completed in window", "Desc", TaskStatus.COMPLETED, TaskPriority.LOW, 2, today.plusDays(2)));

        List<Task> dueSoon = taskRepository.findTasksDueBetween(today, today.plusDays(7));

        assertThat(dueSoon).hasSize(3);
        assertThat(dueSoon).extracting(Task::getId).containsExactlyInAnyOrder(tToday.getId(), tMid.getId(), tEnd.getId());
    }

    @Test
    @DisplayName("findOverdueTasks should return empty list when no tasks are overdue")
    void shouldReturnEmptyWhenNoTasksAreOverdue() {
        LocalDate today = LocalDate.now();
        taskRepository.saveAndFlush(new Task("Future", "Desc", TaskStatus.TODO, TaskPriority.LOW, 3, today.plusDays(5)));

        List<Task> overdue = taskRepository.findOverdueTasks(today);

        assertThat(overdue).isEmpty();
    }

    @Nested
    @DisplayName("Stage 7.2 Project ↔ Task Repository Integration Tests")
    class ProjectTaskRepositoryTests {

        private User manager;
        private Project projectAlpha;
        private Project projectBeta;

        @BeforeEach
        void setUpProjectTestData() {
            manager = userRepository.saveAndFlush(new User("pm.repo@example.com", "hash", Role.MANAGER));
            projectAlpha = projectRepository.saveAndFlush(new Project(
                    "Alpha Project",
                    "Alpha Description",
                    manager,
                    ProjectStatus.ACTIVE,
                    LocalDate.now(),
                    LocalDate.now().plusMonths(3)
            ));
            projectBeta = projectRepository.saveAndFlush(new Project(
                    "Beta Project",
                    "Beta Description",
                    manager,
                    ProjectStatus.PLANNING,
                    LocalDate.now().plusDays(7),
                    LocalDate.now().plusMonths(6)
            ));
        }

        @Test
        @DisplayName("1. Standalone task persists with null project")
        void shouldPersistStandaloneTaskWithNullProject() {
            Task standalone = new Task("Standalone Task", "No project", TaskStatus.TODO, TaskPriority.LOW);
            Task saved = taskRepository.saveAndFlush(standalone);

            assertThat(saved.getId()).isNotNull();
            assertThat(saved.getProject()).isNull();

            Optional<Task> retrieved = taskRepository.findById(saved.getId());
            assertThat(retrieved).isPresent();
            assertThat(retrieved.get().getProject()).isNull();
        }

        @Test
        @DisplayName("2. Task persists with valid project and foreign key integrity")
        void shouldPersistTaskWithValidProject() {
            Task task = new Task("Project Task", "Linked to Alpha", TaskStatus.TODO, TaskPriority.HIGH, 12, LocalDate.now().plusDays(10), projectAlpha);
            Task saved = taskRepository.saveAndFlush(task);

            assertThat(saved.getId()).isNotNull();
            assertThat(saved.getProject()).isNotNull();
            assertThat(saved.getProject().getId()).isEqualTo(projectAlpha.getId());
        }

        @Test
        @DisplayName("3. Foreign key violation rejected when project ID does not exist")
        void shouldRejectPersistingTaskWithNonExistentProjectFk() {
            Project nonexistentProject = new Project("Nonexistent", "Desc", manager);
            nonexistentProject.setId(999999L);

            Task invalidTask = new Task("Invalid FK Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 4, null, nonexistentProject);

            assertThatThrownBy(() -> taskRepository.saveAndFlush(invalidTask))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        @DisplayName("4. Retrieved task correctly accesses associated project attributes")
        void shouldRetrieveTaskWithProjectCorrectly() {
            Task task = new Task("Feature Auth", "Auth module", TaskStatus.IN_PROGRESS, TaskPriority.CRITICAL, 20, LocalDate.now().plusDays(5), projectAlpha);
            Task saved = taskRepository.saveAndFlush(task);

            Optional<Task> retrieved = taskRepository.findById(saved.getId());
            assertThat(retrieved).isPresent();
            assertThat(retrieved.get().getProject()).isNotNull();
            assertThat(retrieved.get().getProject().getId()).isEqualTo(projectAlpha.getId());
            assertThat(retrieved.get().getProject().getName()).isEqualTo("Alpha Project");
            assertThat(retrieved.get().getProject().getStatus()).isEqualTo(ProjectStatus.ACTIVE);
        }

        @Test
        @DisplayName("5. findByProjectId returns only matching tasks for the project")
        void shouldFindTasksByProjectId() {
            Task t1 = taskRepository.saveAndFlush(new Task("Alpha 1", "Desc", TaskStatus.TODO, TaskPriority.LOW, 4, null, projectAlpha));
            Task t2 = taskRepository.saveAndFlush(new Task("Alpha 2", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 8, null, projectAlpha));
            Task tBeta = taskRepository.saveAndFlush(new Task("Beta 1", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 6, null, projectBeta));
            Task standalone = taskRepository.saveAndFlush(new Task("Standalone", "Desc", TaskStatus.TODO, TaskPriority.LOW));

            List<Task> alphaTasks = taskRepository.findByProjectId(projectAlpha.getId());

            assertThat(alphaTasks).hasSize(2);
            assertThat(alphaTasks).extracting(Task::getId).containsExactlyInAnyOrder(t1.getId(), t2.getId());
        }

        @Test
        @DisplayName("6. findByProjectId excludes other projects and standalone tasks")
        void shouldExcludeOtherProjectsAndStandaloneTasks() {
            taskRepository.saveAndFlush(new Task("Alpha 1", "Desc", TaskStatus.TODO, TaskPriority.LOW, 4, null, projectAlpha));
            Task tBeta = taskRepository.saveAndFlush(new Task("Beta 1", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 6, null, projectBeta));
            taskRepository.saveAndFlush(new Task("Standalone", "Desc", TaskStatus.TODO, TaskPriority.LOW));

            List<Task> betaTasks = taskRepository.findByProjectId(projectBeta.getId());

            assertThat(betaTasks).hasSize(1);
            assertThat(betaTasks.get(0).getId()).isEqualTo(tBeta.getId());
            assertThat(betaTasks.get(0).getTitle()).isEqualTo("Beta 1");
        }

        @Test
        @DisplayName("7. findByProjectIdAndStatus filters correctly by project and status")
        void shouldFilterByProjectIdAndStatusCorrectly() {
            Task tTodo = taskRepository.saveAndFlush(new Task("Todo Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 2, null, projectAlpha));
            Task tInProgress = taskRepository.saveAndFlush(new Task("In Progress Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 4, null, projectAlpha));
            Task tCompleted = taskRepository.saveAndFlush(new Task("Completed Task", "Desc", TaskStatus.COMPLETED, TaskPriority.MEDIUM, 6, null, projectAlpha));
            // Beta task with TODO
            taskRepository.saveAndFlush(new Task("Beta Todo", "Desc", TaskStatus.TODO, TaskPriority.LOW, 2, null, projectBeta));

            List<Task> alphaTodo = taskRepository.findByProjectIdAndStatus(projectAlpha.getId(), TaskStatus.TODO);
            assertThat(alphaTodo).hasSize(1);
            assertThat(alphaTodo.get(0).getId()).isEqualTo(tTodo.getId());

            List<Task> alphaCancelled = taskRepository.findByProjectIdAndStatus(projectAlpha.getId(), TaskStatus.CANCELLED);
            assertThat(alphaCancelled).isEmpty();
        }

        @Test
        @DisplayName("8. findByProjectIdWithProject safely loads project via JOIN FETCH")
        void shouldSafelyLoadProjectUsingJoinFetch() {
            taskRepository.saveAndFlush(new Task("Alpha Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.HIGH, 8, LocalDate.now().plusDays(3), projectAlpha));
            taskRepository.saveAndFlush(new Task("Alpha Task 2", "Desc 2", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 4, LocalDate.now().plusDays(5), projectAlpha));

            List<Task> results = taskRepository.findByProjectIdWithProject(projectAlpha.getId());

            assertThat(results).hasSize(2);
            for (Task t : results) {
                assertThat(t.getProject()).isNotNull();
                assertThat(t.getProject().getId()).isEqualTo(projectAlpha.getId());
                assertThat(t.getProject().getName()).isEqualTo("Alpha Project");
                assertThat(t.getProject().getDescription()).isEqualTo("Alpha Description");
            }
        }

        @Test
        @DisplayName("9. Multiple tasks can belong to the same project")
        void shouldAllowMultipleTasksBelongingToSameProject() {
            for (int i = 1; i <= 5; i++) {
                taskRepository.saveAndFlush(new Task("Task #" + i, "Description " + i, TaskStatus.TODO, TaskPriority.MEDIUM, i * 2, null, projectAlpha));
            }

            List<Task> alphaTasks = taskRepository.findByProjectId(projectAlpha.getId());
            assertThat(alphaTasks).hasSize(5);
        }

        @Test
        @DisplayName("10. One task belongs to at most one project; project can be reassigned")
        void shouldEnsureOneTaskBelongsToAtMostOneProject() {
            Task task = taskRepository.saveAndFlush(new Task("Single Project Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 3, null, projectAlpha));

            assertThat(task.getProject().getId()).isEqualTo(projectAlpha.getId());

            // Reassign to projectBeta
            task.setProject(projectBeta);
            Task reassigned = taskRepository.saveAndFlush(task);

            assertThat(reassigned.getProject().getId()).isEqualTo(projectBeta.getId());
            assertThat(taskRepository.findByProjectId(projectAlpha.getId())).isEmpty();
            assertThat(taskRepository.findByProjectId(projectBeta.getId())).hasSize(1);
        }

        @Test
        @DisplayName("11. Project association can be cleared by setting null")
        void shouldClearProjectAssociationBySettingNull() {
            Task task = taskRepository.saveAndFlush(new Task("Task to Detach", "Desc", TaskStatus.TODO, TaskPriority.LOW, 3, null, projectAlpha));
            assertThat(task.getProject()).isNotNull();

            task.setProject(null);
            Task detached = taskRepository.saveAndFlush(task);

            assertThat(detached.getProject()).isNull();
            assertThat(taskRepository.findByProjectId(projectAlpha.getId())).isEmpty();
        }

        @Test
        @DisplayName("12. Verify idx_tasks_project_id index annotation on Task entity")
        void shouldVerifyProjectIdIndexAnnotationOnTaskEntity() {
            jakarta.persistence.Table tableAnnotation = Task.class.getAnnotation(jakarta.persistence.Table.class);
            assertThat(tableAnnotation).isNotNull();

            jakarta.persistence.Index[] indexes = tableAnnotation.indexes();
            assertThat(indexes).isNotEmpty();

            boolean hasProjectIndex = false;
            for (jakarta.persistence.Index index : indexes) {
                if ("idx_tasks_project_id".equals(index.name()) && "project_id".equals(index.columnList())) {
                    hasProjectIndex = true;
                    break;
                }
            }
            assertThat(hasProjectIndex).isTrue();
        }

        @Test
        @DisplayName("13. existsByProjectId returns true when tasks exist, false otherwise")
        void shouldCheckExistenceByProjectId() {
            assertThat(taskRepository.existsByProjectId(projectAlpha.getId())).isFalse();

            taskRepository.saveAndFlush(new Task("P1 Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 2, null, projectAlpha));

            assertThat(taskRepository.existsByProjectId(projectAlpha.getId())).isTrue();
            assertThat(taskRepository.existsByProjectId(projectBeta.getId())).isFalse();
        }
    }

    @Nested
    @DisplayName("Stage 7.3 Task Execution and Progress Tracking Persistence Tests")
    class TaskExecutionPersistenceTests {

        @Test
        @DisplayName("1. Persisting Task defaults progressPercentage to 0 if null")
        void shouldDefaultProgressPercentageToZero() {
            Task task = new Task("Task A", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 4, null);
            Task saved = taskRepository.saveAndFlush(task);

            assertThat(saved.getProgressPercentage()).isEqualTo(0);
            assertThat(saved.getStartedAt()).isNull();
            assertThat(saved.getCompletedAt()).isNull();
        }

        @Test
        @DisplayName("2. Persisting Task with explicit progressPercentage, startedAt, and completedAt")
        void shouldPersistExecutionFieldsSuccessfully() {
            Task task = new Task("Task B", "Desc", TaskStatus.COMPLETED, TaskPriority.HIGH, 8, null);
            LocalDateTime now = LocalDateTime.now();
            task.setProgressPercentage(100);
            task.setStartedAt(now.minusHours(4));
            task.setCompletedAt(now);

            Task saved = taskRepository.saveAndFlush(task);

            assertThat(saved.getProgressPercentage()).isEqualTo(100);
            assertThat(saved.getStartedAt()).isNotNull();
            assertThat(saved.getCompletedAt()).isNotNull();
        }

        @Test
        @DisplayName("3. Bean validation rejects progressPercentage < 0")
        void shouldRejectNegativeProgressPercentage() {
            Task task = new Task("Invalid Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 2, null);
            task.setProgressPercentage(-5);

            Set<ConstraintViolation<Task>> violations = validator.validate(task);
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("progressPercentage"));
        }

        @Test
        @DisplayName("4. Bean validation rejects progressPercentage > 100")
        void shouldRejectProgressPercentageOver100() {
            Task task = new Task("Invalid Task", "Desc", TaskStatus.TODO, TaskPriority.LOW, 2, null);
            task.setProgressPercentage(101);

            Set<ConstraintViolation<Task>> violations = validator.validate(task);
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("progressPercentage"));
        }
    }
}
