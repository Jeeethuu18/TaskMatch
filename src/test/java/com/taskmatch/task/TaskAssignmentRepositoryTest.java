package com.taskmatch.task;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.project.ProjectStatus;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkillRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Persistence;
import jakarta.persistence.PersistenceContext;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class TaskAssignmentRepositoryTest {

    @Autowired
    private TaskAssignmentRepository taskAssignmentRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired(required = false)
    private UserSkillRepository userSkillRepository;

    @Autowired(required = false)
    private UserProfileRepository userProfileRepository;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @BeforeEach
    void setUp() {
        taskAssignmentRepository.deleteAll();
        taskRepository.deleteAll();
        if (userProfileRepository != null) {
            userProfileRepository.deleteAll();
        }
        if (userSkillRepository != null) {
            userSkillRepository.deleteAll();
        }
        userRepository.deleteAll();
    }

    private User createEmployee(String email) {
        User user = new User(email, "hashedPassword123!", Role.EMPLOYEE);
        return userRepository.saveAndFlush(user);
    }

    private Task createTask(String title) {
        Task task = new Task(title, "Description for " + title, TaskStatus.TODO, TaskPriority.MEDIUM);
        return taskRepository.saveAndFlush(task);
    }

    @Test
    @DisplayName("Should persist TaskAssignment successfully and assign generated ID and timestamps")
    void shouldPersistTaskAssignmentSuccessfully() {
        Task task = createTask("Implement Auth");
        User employee = createEmployee("emp.assign@example.com");

        TaskAssignment assignment = new TaskAssignment(task, employee);
        TaskAssignment saved = taskAssignmentRepository.saveAndFlush(assignment);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getTask().getId()).isEqualTo(task.getId());
        assertThat(saved.getEmployee().getId()).isEqualTo(employee.getId());
        assertThat(saved.getAssignedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should retrieve a persisted TaskAssignment by ID")
    void shouldRetrieveTaskAssignmentById() {
        Task task = createTask("Design DB");
        User employee = createEmployee("emp.findbyid@example.com");

        TaskAssignment saved = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employee));
        Optional<TaskAssignment> retrieved = taskAssignmentRepository.findById(saved.getId());

        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getTask().getTitle()).isEqualTo("Design DB");
        assertThat(retrieved.get().getEmployee().getEmail()).isEqualTo("emp.findbyid@example.com");
    }

    @Test
    @DisplayName("Should enforce unique constraint preventing duplicate assignment of same employee to same task")
    void shouldEnforceUniqueConstraintOnDuplicateAssignment() {
        Task task = createTask("Duplicate Task");
        User employee = createEmployee("emp.dupe@example.com");

        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employee));

        assertThatThrownBy(() -> {
            taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employee));
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Should allow same employee to be assigned to multiple distinct tasks")
    void shouldAllowSameEmployeeOnMultipleTasks() {
        Task task1 = createTask("Task Alpha");
        Task task2 = createTask("Task Beta");
        User employee = createEmployee("emp.multi@example.com");

        TaskAssignment a1 = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, employee));
        TaskAssignment a2 = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task2, employee));

        assertThat(a1.getId()).isNotNull();
        assertThat(a2.getId()).isNotNull();
        assertThat(a1.getId()).isNotEqualTo(a2.getId());
    }

    @Test
    @DisplayName("Should allow multiple distinct employees to be assigned to the same task")
    void shouldAllowMultipleEmployeesOnSameTask() {
        Task task = createTask("Shared Task");
        User emp1 = createEmployee("emp1.shared@example.com");
        User emp2 = createEmployee("emp2.shared@example.com");

        TaskAssignment a1 = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp1));
        TaskAssignment a2 = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, emp2));

        assertThat(a1.getId()).isNotNull();
        assertThat(a2.getId()).isNotNull();
        assertThat(a1.getId()).isNotEqualTo(a2.getId());
    }

    @Test
    @DisplayName("Should find assignments by taskId")
    void shouldFindByTaskId() {
        Task task1 = createTask("Task 1");
        Task task2 = createTask("Task 2");
        User emp1 = createEmployee("emp1.bytask@example.com");
        User emp2 = createEmployee("emp2.bytask@example.com");

        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, emp2));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task2, emp1));

        List<TaskAssignment> task1Assignments = taskAssignmentRepository.findByTaskId(task1.getId());
        List<TaskAssignment> task2Assignments = taskAssignmentRepository.findByTaskId(task2.getId());
        List<TaskAssignment> emptyAssignments = taskAssignmentRepository.findByTaskId(99999L);

        assertThat(task1Assignments).hasSize(2);
        assertThat(task2Assignments).hasSize(1);
        assertThat(emptyAssignments).isEmpty();
    }

    @Test
    @DisplayName("Should find assignments by employeeId")
    void shouldFindByEmployeeId() {
        Task task1 = createTask("Task A");
        Task task2 = createTask("Task B");
        User emp1 = createEmployee("emp1.byemp@example.com");
        User emp2 = createEmployee("emp2.byemp@example.com");

        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task2, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, emp2));

        List<TaskAssignment> emp1Assignments = taskAssignmentRepository.findByEmployeeId(emp1.getId());
        List<TaskAssignment> emp2Assignments = taskAssignmentRepository.findByEmployeeId(emp2.getId());
        List<TaskAssignment> emptyAssignments = taskAssignmentRepository.findByEmployeeId(99999L);

        assertThat(emp1Assignments).hasSize(2);
        assertThat(emp2Assignments).hasSize(1);
        assertThat(emptyAssignments).isEmpty();
    }

    @Test
    @DisplayName("Should find assignments by employeeId in collection")
    void shouldFindByEmployeeIdIn() {
        Task task1 = createTask("Bulk Task A");
        Task task2 = createTask("Bulk Task B");
        Task task3 = createTask("Bulk Task C");
        User emp1 = createEmployee("emp1.bulkin@example.com");
        User emp2 = createEmployee("emp2.bulkin@example.com");
        User emp3 = createEmployee("emp3.bulkin@example.com");

        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task2, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task2, emp2));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task3, emp3));

        List<TaskAssignment> results = taskAssignmentRepository.findByEmployeeIdIn(List.of(emp1.getId(), emp2.getId()));
        assertThat(results).hasSize(3);
        assertThat(results).allMatch(a -> a.getEmployee().getId().equals(emp1.getId()) || a.getEmployee().getId().equals(emp2.getId()));

        List<TaskAssignment> empty = taskAssignmentRepository.findByEmployeeIdIn(List.of(99999L));
        assertThat(empty).isEmpty();
    }

    @Test
    @DisplayName("Should find assignments by employeeId in collection with task eagerly fetched")
    void shouldFindByEmployeeIdInWithTask() {
        Task task1 = createTask("Fetch Task A");
        task1.setEstimatedHours(8);
        task1.setStatus(TaskStatus.IN_PROGRESS);
        task1 = taskRepository.saveAndFlush(task1);

        Task task2 = createTask("Fetch Task B");
        task2.setEstimatedHours(12);
        task2.setStatus(TaskStatus.TODO);
        task2 = taskRepository.saveAndFlush(task2);

        User emp1 = createEmployee("emp1.fetchin@example.com");
        User emp2 = createEmployee("emp2.fetchin@example.com");

        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task2, emp2));

        List<TaskAssignment> results = taskAssignmentRepository.findByEmployeeIdInWithTask(List.of(emp1.getId(), emp2.getId()));
        assertThat(results).hasSize(2);
        for (TaskAssignment ta : results) {
            assertThat(ta.getTask()).isNotNull();
            assertThat(ta.getTask().getTitle()).isNotNull();
            assertThat(ta.getTask().getStatus()).isIn(TaskStatus.TODO, TaskStatus.IN_PROGRESS);
            assertThat(ta.getTask().getEstimatedHours()).isNotNull();
        }
    }

    @Test
    @DisplayName("Should find assignment by taskId and employeeId")
    void shouldFindByTaskIdAndEmployeeId() {
        Task task = createTask("Specific Task");
        User employee = createEmployee("emp.specific@example.com");

        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employee));

        Optional<TaskAssignment> match = taskAssignmentRepository.findByTaskIdAndEmployeeId(task.getId(), employee.getId());
        Optional<TaskAssignment> noMatch = taskAssignmentRepository.findByTaskIdAndEmployeeId(task.getId(), 99999L);

        assertThat(match).isPresent();
        assertThat(noMatch).isEmpty();
    }

    @Test
    @DisplayName("Should check existence by taskId and employeeId")
    void shouldCheckExistsByTaskIdAndEmployeeId() {
        Task task = createTask("Exists Task");
        User employee = createEmployee("emp.exists@example.com");

        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employee));

        boolean exists = taskAssignmentRepository.existsByTaskIdAndEmployeeId(task.getId(), employee.getId());
        boolean notExists = taskAssignmentRepository.existsByTaskIdAndEmployeeId(task.getId(), 99999L);

        assertThat(exists).isTrue();
        assertThat(notExists).isFalse();
    }

    @Test
    @DisplayName("Should refresh updatedAt on update while assignedAt remains intact without tight timing")
    void shouldRefreshUpdatedAtWhileKeepingAssignedAtIntact() throws InterruptedException {
        Task task1 = createTask("Time Task 1");
        Task task2 = createTask("Time Task 2");
        User employee = createEmployee("emp.time@example.com");

        TaskAssignment saved = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, employee));

        LocalDateTime initialAssignedAt = saved.getAssignedAt();
        LocalDateTime initialUpdatedAt = saved.getUpdatedAt();

        assertThat(initialAssignedAt).isNotNull();
        assertThat(initialUpdatedAt).isNotNull();

        // 50ms pause ensures clean temporal separation across diverse database clocks
        Thread.sleep(50);

        saved.setTask(task2);
        TaskAssignment updated = taskAssignmentRepository.saveAndFlush(saved);

        assertThat(updated.getAssignedAt()).isEqualTo(initialAssignedAt);
        assertThat(updated.getUpdatedAt()).isAfter(initialUpdatedAt);
    }

    @Test
    @DisplayName("Should satisfy JPA-safe equals and hashCode contract")
    void shouldSatisfyEqualsAndHashCodeSafely() {
        Task task1 = createTask("Equals Task 1");
        Task task2 = createTask("Equals Task 2");
        User employee = createEmployee("emp.equals@example.com");

        TaskAssignment a1 = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, employee));
        TaskAssignment a2 = taskAssignmentRepository.findById(a1.getId()).orElseThrow();
        TaskAssignment a3 = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task2, employee));

        // Same ID equality
        assertThat(a1).isEqualTo(a2);
        assertThat(a1.hashCode()).isEqualTo(a2.hashCode());

        // Different ID inequality
        assertThat(a1).isNotEqualTo(a3);

        // Null and different type inequality
        assertThat(a1).isNotEqualTo(null);
        assertThat(a1).isNotEqualTo("some string");

        // Transient entity (null ID)
        TaskAssignment transientAssignment = new TaskAssignment(task1, employee);
        assertThat(transientAssignment).isNotEqualTo(a1);
        assertThat(a1).isNotEqualTo(transientAssignment);
    }

    @Test
    @DisplayName("Should provide safe toString without recursing or dumping sensitive data")
    void shouldProvideSafeToString() {
        Task task = createTask("ToString Task");
        User employee = createEmployee("emp.tostring@example.com");

        TaskAssignment assignment = taskAssignmentRepository.saveAndFlush(new TaskAssignment(task, employee));

        String str = assignment.toString();

        assertThat(str).contains("TaskAssignment{");
        assertThat(str).contains("id=" + assignment.getId());
        assertThat(str).contains("taskId=" + task.getId());
        assertThat(str).contains("employeeId=" + employee.getId());
        assertThat(str).contains("assignedAt=" + assignment.getAssignedAt());
        assertThat(str).contains("updatedAt=" + assignment.getUpdatedAt());
        assertThat(str).doesNotContain("password");
    }

    @Test
    @DisplayName("Should validate null task and employee via Bean Validation")
    void shouldValidateNullTaskAndEmployee() {
        Task task = createTask("Validation Task");
        User employee = createEmployee("emp.val@example.com");

        TaskAssignment nullTask = new TaskAssignment(null, employee);
        Set<ConstraintViolation<TaskAssignment>> taskViolations = validator.validate(nullTask);
        assertThat(taskViolations).anyMatch(v -> v.getPropertyPath().toString().equals("task"));

        TaskAssignment nullEmployee = new TaskAssignment(task, null);
        Set<ConstraintViolation<TaskAssignment>> empViolations = validator.validate(nullEmployee);
        assertThat(empViolations).anyMatch(v -> v.getPropertyPath().toString().equals("employee"));

        TaskAssignment valid = new TaskAssignment(task, employee);
        Set<ConstraintViolation<TaskAssignment>> validViolations = validator.validate(valid);
        assertThat(validViolations).isEmpty();
    }

    @Test
    @DisplayName("Should find assignments with employee and task for multiple task IDs")
    void shouldFindByTaskIdInWithEmployeeAndTask() {
        Task task1 = createTask("Task 1");
        Task task2 = createTask("Task 2");
        User emp1 = createEmployee("emp1.batch@example.com");
        User emp2 = createEmployee("emp2.batch@example.com");

        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task1, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(task2, emp2));

        List<TaskAssignment> results = taskAssignmentRepository.findByTaskIdInWithEmployeeAndTask(
                List.of(task1.getId(), task2.getId())
        );

        assertThat(results).hasSize(2);
        assertThat(results).allMatch(ta -> ta.getEmployee() != null && ta.getTask() != null);
    }

    @Test
    @DisplayName("Should find assignments by employeeId with task and project eagerly fetched while preserving standalone tasks")
    void shouldFindByEmployeeIdWithTaskAndProject() {
        User manager = userRepository.saveAndFlush(new User("mgr.repo@example.com", "hashedPassword123!", Role.MANAGER));
        User emp1 = createEmployee("emp1.fetchproj@example.com");
        User emp2 = createEmployee("emp2.fetchproj@example.com");

        Project project = projectRepository.saveAndFlush(new Project(
                "Repo Core Project", "Desc", manager, ProjectStatus.ACTIVE,
                java.time.LocalDate.now(), java.time.LocalDate.now().plusMonths(2)
        ));

        Task projectTask = new Task("Project Scoped Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 8, null, project);
        projectTask = taskRepository.saveAndFlush(projectTask);

        Task standaloneTask = createTask("Standalone Repo Task");
        Task otherEmpTask = createTask("Other Employee Task");

        taskAssignmentRepository.saveAndFlush(new TaskAssignment(projectTask, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(standaloneTask, emp1));
        taskAssignmentRepository.saveAndFlush(new TaskAssignment(otherEmpTask, emp2));

        entityManager.flush();
        entityManager.clear();

        List<TaskAssignment> results = taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(emp1.getId());
        entityManager.clear();

        assertThat(results).hasSize(2);
        for (TaskAssignment ta : results) {
            assertThat(Persistence.getPersistenceUtil().isLoaded(ta.getTask())).isTrue();
            if ("Project Scoped Task".equals(ta.getTask().getTitle())) {
                assertThat(Persistence.getPersistenceUtil().isLoaded(ta.getTask().getProject())).isTrue();
                assertThat(ta.getTask().getProject().getName()).isEqualTo("Repo Core Project");
            } else {
                assertThat(ta.getTask().getTitle()).isEqualTo("Standalone Repo Task");
                assertThat(ta.getTask().getProject()).isNull();
            }
        }
    }
}
