package com.taskmatch.task;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.project.ProjectStatus;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.dto.EmployeeTaskResponse;
import com.taskmatch.task.dto.EmployeeWorkloadResponse;
import com.taskmatch.task.dto.TaskSummaryResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskAssignmentRepository taskAssignmentRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private com.taskmatch.project.ProjectMembershipRepository projectMembershipRepository;

    @InjectMocks
    private TaskService taskService;

    private Task sampleTask;

    @BeforeEach
    void setUp() {
        sampleTask = new Task(
                "Develop Feature X",
                "Implement core business logic for Feature X.",
                TaskStatus.TODO,
                TaskPriority.HIGH,
                10,
                LocalDate.of(2026, 12, 1)
        );
        sampleTask.setId(100L);
        sampleTask.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
        sampleTask.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
    }

    @Nested
    @DisplayName("createTask Tests")
    class CreateTaskTests {

        @Test
        @DisplayName("Should successfully create and persist a new task")
        void shouldCreateTaskSuccessfully() {
            Task inputTask = new Task("New Task", "Description", TaskStatus.TODO, TaskPriority.MEDIUM, 8, LocalDate.now());
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
                Task t = inv.getArgument(0);
                t.setId(1L);
                return t;
            });

            Task created = taskService.createTask(inputTask);

            assertThat(created).isNotNull();
            assertThat(created.getId()).isEqualTo(1L);
            assertThat(created.getTitle()).isEqualTo("New Task");
            assertThat(created.getStatus()).isEqualTo(TaskStatus.TODO);
            assertThat(created.getPriority()).isEqualTo(TaskPriority.MEDIUM);
            verify(taskRepository).save(inputTask);
        }

        @Test
        @DisplayName("Should clear manufactured ID to ensure creation is treated as a new entity")
        void shouldClearManufacturedIdWhenCreatingTask() {
            Task inputWithId = new Task("Manufactured Task", "Desc", TaskStatus.TODO, TaskPriority.LOW);
            inputWithId.setId(9999L);

            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
                Task t = inv.getArgument(0);
                assertThat(t.getId()).isNull();
                t.setId(2L);
                return t;
            });

            Task result = taskService.createTask(inputWithId);

            assertThat(result.getId()).isEqualTo(2L);
            verify(taskRepository).save(inputWithId);
        }

        @Test
        @DisplayName("Should reject null task with IllegalArgumentException")
        void shouldRejectNullTaskForCreateTask() {
            assertThatThrownBy(() -> taskService.createTask(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task must not be null");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject blank or null title for createTask")
        void shouldRejectBlankTitleForCreateTask() {
            Task nullTitle = new Task(null, "Desc", TaskStatus.TODO, TaskPriority.LOW);
            assertThatThrownBy(() -> taskService.createTask(nullTitle))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Title is required");

            Task emptyTitle = new Task("", "Desc", TaskStatus.TODO, TaskPriority.LOW);
            assertThatThrownBy(() -> taskService.createTask(emptyTitle))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Title is required");

            Task whitespaceTitle = new Task("   ", "Desc", TaskStatus.TODO, TaskPriority.LOW);
            assertThatThrownBy(() -> taskService.createTask(whitespaceTitle))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Title is required");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject title exceeding 150 characters for createTask")
        void shouldRejectOverLengthTitleForCreateTask() {
            Task overLength = new Task("A".repeat(151), "Desc", TaskStatus.TODO, TaskPriority.LOW);

            assertThatThrownBy(() -> taskService.createTask(overLength))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Title must not exceed 150 characters");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null status for createTask")
        void shouldRejectNullStatusForCreateTask() {
            Task nullStatus = new Task("Valid Title", "Desc", null, TaskPriority.LOW);

            assertThatThrownBy(() -> taskService.createTask(nullStatus))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Status is required");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null priority for createTask")
        void shouldRejectNullPriorityForCreateTask() {
            Task nullPriority = new Task("Valid Title", "Desc", TaskStatus.TODO, null);

            assertThatThrownBy(() -> taskService.createTask(nullPriority))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Priority is required");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject negative estimated hours for createTask")
        void shouldRejectNegativeEstimatedHoursForCreateTask() {
            Task negativeHours = new Task("Valid Title", "Desc", TaskStatus.TODO, TaskPriority.LOW, -5, null);

            assertThatThrownBy(() -> taskService.createTask(negativeHours))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Estimated hours must be non-negative");

            verify(taskRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("getTask Tests")
    class GetTaskTests {

        @Test
        @DisplayName("Should successfully return existing task by ID")
        void shouldGetTaskByIdSuccessfully() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));

            Task result = taskService.getTask(100L);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(100L);
            assertThat(result.getTitle()).isEqualTo("Develop Feature X");
            verify(taskRepository).findById(100L);
        }

        @Test
        @DisplayName("Should reject null taskId with IllegalArgumentException")
        void shouldRejectNullTaskIdForGetTask() {
            assertThatThrownBy(() -> taskService.getTask(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");

            verify(taskRepository, never()).findById(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when task is not found")
        void shouldThrowResourceNotFoundExceptionWhenTaskNotFound() {
            when(taskRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.getTask(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 999");

            verify(taskRepository).findById(999L);
        }
    }

    @Nested
    @DisplayName("getAllTasks Tests")
    class GetAllTasksTests {

        @Test
        @DisplayName("Should return all tasks from TaskRepository")
        void shouldGetAllTasksSuccessfully() {
            when(taskRepository.findAll()).thenReturn(List.of(sampleTask));

            List<Task> results = taskService.getAllTasks();

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getId()).isEqualTo(100L);
            verify(taskRepository).findAll();
        }
    }

    @Nested
    @DisplayName("getTasksByStatus and getTasksByPriority Tests")
    class GetTasksByFilterTests {

        @Test
        @DisplayName("Should delegate to findByStatus and return matching tasks")
        void shouldGetTasksByStatusSuccessfully() {
            when(taskRepository.findByStatus(TaskStatus.TODO)).thenReturn(List.of(sampleTask));

            List<Task> results = taskService.getTasksByStatus(TaskStatus.TODO);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getStatus()).isEqualTo(TaskStatus.TODO);
            verify(taskRepository).findByStatus(TaskStatus.TODO);
        }

        @Test
        @DisplayName("Should reject null status for getTasksByStatus")
        void shouldRejectNullStatusForGetTasksByStatus() {
            assertThatThrownBy(() -> taskService.getTasksByStatus(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task status must not be null");

            verify(taskRepository, never()).findByStatus(any());
        }

        @Test
        @DisplayName("Should delegate to findByPriority and return matching tasks")
        void shouldGetTasksByPrioritySuccessfully() {
            when(taskRepository.findByPriority(TaskPriority.HIGH)).thenReturn(List.of(sampleTask));

            List<Task> results = taskService.getTasksByPriority(TaskPriority.HIGH);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getPriority()).isEqualTo(TaskPriority.HIGH);
            verify(taskRepository).findByPriority(TaskPriority.HIGH);
        }

        @Test
        @DisplayName("Should reject null priority for getTasksByPriority")
        void shouldRejectNullPriorityForGetTasksByPriority() {
            assertThatThrownBy(() -> taskService.getTasksByPriority(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task priority must not be null");

            verify(taskRepository, never()).findByPriority(any());
        }
    }

    @Nested
    @DisplayName("updateTask Tests")
    class UpdateTaskTests {

        @Test
        @DisplayName("Should update all mutable fields, preserve existing entity ID and createdAt")
        void shouldUpdateTaskSuccessfullyAndPreserveExistingIdAndCreatedAt() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            LocalDateTime originalCreatedAt = sampleTask.getCreatedAt();
            LocalDate newDueDate = LocalDate.of(2026, 12, 31);

            Task updatePayload = new Task(
                    "Updated Feature Title",
                    "Updated description content",
                    TaskStatus.IN_PROGRESS,
                    TaskPriority.CRITICAL,
                    25,
                    newDueDate
            );
            // Payload might have a different or null ID; updateTask must preserve original ID 100L
            updatePayload.setId(8888L);

            Task updated = taskService.updateTask(100L, updatePayload);

            assertThat(updated.getId()).isEqualTo(100L);
            assertThat(updated.getTitle()).isEqualTo("Updated Feature Title");
            assertThat(updated.getDescription()).isEqualTo("Updated description content");
            assertThat(updated.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
            assertThat(updated.getPriority()).isEqualTo(TaskPriority.CRITICAL);
            assertThat(updated.getEstimatedHours()).isEqualTo(25);
            assertThat(updated.getDueDate()).isEqualTo(newDueDate);
            assertThat(updated.getCreatedAt()).isEqualTo(originalCreatedAt);

            verify(taskRepository).save(sampleTask);
        }

        @Test
        @DisplayName("Should reject null taskId for updateTask")
        void shouldRejectNullTaskIdForUpdateTask() {
            Task updatePayload = new Task("Title", "Desc", TaskStatus.TODO, TaskPriority.LOW);

            assertThatThrownBy(() -> taskService.updateTask(null, updatePayload))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null updatedTask for updateTask")
        void shouldRejectNullUpdatedTaskForUpdateTask() {
            assertThatThrownBy(() -> taskService.updateTask(100L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Updated task must not be null");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when updating missing task")
        void shouldThrowResourceNotFoundExceptionWhenUpdatingMissingTask() {
            when(taskRepository.findById(404L)).thenReturn(Optional.empty());
            Task updatePayload = new Task("Title", "Desc", TaskStatus.TODO, TaskPriority.LOW);

            assertThatThrownBy(() -> taskService.updateTask(404L, updatePayload))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 404");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject invalid fields when updating task")
        void shouldRejectInvalidFieldsWhenUpdatingTask() {
            // Blank title
            Task blankTitle = new Task("", "Desc", TaskStatus.TODO, TaskPriority.LOW);
            assertThatThrownBy(() -> taskService.updateTask(100L, blankTitle))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Title is required");

            // Null status
            Task nullStatus = new Task("Title", "Desc", null, TaskPriority.LOW);
            assertThatThrownBy(() -> taskService.updateTask(100L, nullStatus))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Status is required");

            // Null priority
            Task nullPriority = new Task("Title", "Desc", TaskStatus.TODO, null);
            assertThatThrownBy(() -> taskService.updateTask(100L, nullPriority))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Priority is required");

            // Negative estimated hours
            Task negativeHours = new Task("Title", "Desc", TaskStatus.TODO, TaskPriority.LOW, -1, null);
            assertThatThrownBy(() -> taskService.updateTask(100L, negativeHours))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Estimated hours must be non-negative");

            verify(taskRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("updateTaskStatus Tests")
    class UpdateTaskStatusTests {

        @Test
        @DisplayName("Should update task status successfully and leave unrelated fields untouched")
        void shouldUpdateTaskStatusSuccessfullyAndPreserveOtherFields() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task updated = taskService.updateTaskStatus(100L, TaskStatus.COMPLETED);

            assertThat(updated.getStatus()).isEqualTo(TaskStatus.COMPLETED);
            assertThat(updated.getTitle()).isEqualTo("Develop Feature X");
            assertThat(updated.getDescription()).isEqualTo("Implement core business logic for Feature X.");
            assertThat(updated.getPriority()).isEqualTo(TaskPriority.HIGH);
            assertThat(updated.getEstimatedHours()).isEqualTo(10);
            assertThat(updated.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 1));
            verify(taskRepository).save(sampleTask);
        }

        @Test
        @DisplayName("Should support same-status update harmlessly and idempotently")
        void shouldSupportSameStatusIdempotentUpdate() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            // sampleTask already has TODO
            Task updated = taskService.updateTaskStatus(100L, TaskStatus.TODO);

            assertThat(updated.getStatus()).isEqualTo(TaskStatus.TODO);
            verify(taskRepository).save(sampleTask);
        }

        @Test
        @DisplayName("Should reject null taskId for updateTaskStatus")
        void shouldRejectNullTaskIdForUpdateTaskStatus() {
            assertThatThrownBy(() -> taskService.updateTaskStatus(null, TaskStatus.IN_PROGRESS))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null status for updateTaskStatus")
        void shouldRejectNullStatusForUpdateTaskStatus() {
            assertThatThrownBy(() -> taskService.updateTaskStatus(100L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("New task status must not be null");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when updating status for missing task")
        void shouldThrowResourceNotFoundExceptionWhenUpdatingStatusForMissingTask() {
            when(taskRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.updateTaskStatus(404L, TaskStatus.COMPLETED))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 404");

            verify(taskRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("deleteTask Tests")
    class DeleteTaskTests {

        @Test
        @DisplayName("Should successfully delete existing task and return the deleted instance")
        void shouldDeleteTaskSuccessfully() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));

            Task deleted = taskService.deleteTask(100L);

            assertThat(deleted).isNotNull();
            assertThat(deleted.getId()).isEqualTo(100L);
            verify(taskRepository).delete(sampleTask);
        }

        @Test
        @DisplayName("Should reject null taskId for deleteTask")
        void shouldRejectNullTaskIdForDeleteTask() {
            assertThatThrownBy(() -> taskService.deleteTask(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");

            verify(taskRepository, never()).delete(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when deleting missing task")
        void shouldThrowResourceNotFoundExceptionWhenDeletingMissingTask() {
            when(taskRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.deleteTask(404L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 404");

            verify(taskRepository, never()).delete(any());
        }

        @Test
        @DisplayName("Should reject deleting task with active assignments")
        void shouldRejectDeletingTaskWithActiveAssignments() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            User emp = new User("emp@example.com", "hash", Role.EMPLOYEE);
            emp.setId(50L);
            TaskAssignment ta = new TaskAssignment(sampleTask, emp);
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(List.of(ta));

            assertThatThrownBy(() -> taskService.deleteTask(100L))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot delete task with active assignments");

            verify(taskRepository, never()).delete(any());
        }

        @Test
        @DisplayName("Should delete project task when no active assignments exist")
        void shouldDeleteProjectTaskWhenNoActiveAssignments() {
            Project project = new Project("Test Project", "Desc", new User("m@e.com", "h", Role.MANAGER));
            project.setId(10L);
            sampleTask.setProject(project);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(List.of());

            Task deleted = taskService.deleteTask(100L);

            assertThat(deleted).isNotNull();
            verify(taskRepository).delete(sampleTask);
        }
    }

    @Nested
    @DisplayName("Employee Task Management Tests")
    class EmployeeTaskManagementTests {

        private User employee;
        private TaskAssignment assignment;

        @BeforeEach
        void setUpEmployeeTests() {
            employee = new User("emp@example.com", "hash", Role.EMPLOYEE);
            employee.setId(20L);

            assignment = new TaskAssignment(sampleTask, employee);
            assignment.setId(200L);
        }

        // ==================== getTasksForEmployee Tests ====================

        @Test
        @DisplayName("Should successfully retrieve assigned tasks for employee")
        void shouldRetrieveAssignedTasksSuccessfully() {
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(20L)).thenReturn(List.of(assignment));

            List<Task> tasks = taskService.getTasksForEmployee(20L);

            assertThat(tasks).hasSize(1);
            assertThat(tasks.get(0)).isEqualTo(sampleTask);
            assertThat(tasks.get(0).getTitle()).isEqualTo("Develop Feature X");
            verify(taskAssignmentRepository).findByEmployeeIdWithTaskAndProject(20L);
            verify(taskRepository, never()).save(any());
            verify(taskRepository, never()).delete(any());
        }

        @Test
        @DisplayName("Should return empty list when employee has no assignments")
        void shouldReturnEmptyListWhenNoAssignments() {
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(20L)).thenReturn(List.of());

            List<Task> tasks = taskService.getTasksForEmployee(20L);

            assertThat(tasks).isEmpty();
            verify(taskAssignmentRepository).findByEmployeeIdWithTaskAndProject(20L);
            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null employeeId for getTasksForEmployee")
        void shouldRejectNullEmployeeIdForGetTasks() {
            assertThatThrownBy(() -> taskService.getTasksForEmployee(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");

            verify(userRepository, never()).findById(any());
            verify(taskAssignmentRepository, never()).findByEmployeeIdWithTaskAndProject(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException for non-existent employee")
        void shouldThrowResourceNotFoundExceptionForMissingEmployeeInGetTasks() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.getTasksForEmployee(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with ID: 999");

            verify(taskAssignmentRepository, never()).findByEmployeeIdWithTaskAndProject(any());
        }

        @Test
        @DisplayName("Should reject non-EMPLOYEE role for getTasksForEmployee")
        void shouldRejectNonEmployeeRoleForGetTasks() {
            User hrUser = new User("hr@example.com", "hash", Role.HR);
            hrUser.setId(30L);
            when(userRepository.findById(30L)).thenReturn(Optional.of(hrUser));

            assertThatThrownBy(() -> taskService.getTasksForEmployee(30L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");

            verify(taskAssignmentRepository, never()).findByEmployeeIdWithTaskAndProject(any());
        }

        @Test
        @DisplayName("Should verify getTasksForEmployee performs no unintended writes")
        void shouldVerifyNoUnintendedWritesInGetTasks() {
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(20L)).thenReturn(List.of(assignment));

            taskService.getTasksForEmployee(20L);

            verify(taskRepository, never()).save(any());
            verify(taskRepository, never()).delete(any());
            verify(userRepository, never()).save(any());
            verify(taskAssignmentRepository, never()).save(any());
            verify(taskAssignmentRepository, never()).delete(any());
        }

        // ==================== updateTaskStatusByEmployee Tests ====================

        @Test
        @DisplayName("Should successfully update status of assigned task by employee")
        void shouldUpdateTaskStatusByEmployeeSuccessfully() {
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(100L, 20L)).thenReturn(true);
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task updated = taskService.updateTaskStatusByEmployee(100L, 20L, TaskStatus.IN_PROGRESS);

            assertThat(updated).isNotNull();
            assertThat(updated.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
            assertThat(updated.getTitle()).isEqualTo("Develop Feature X");
            assertThat(updated.getDescription()).isEqualTo("Implement core business logic for Feature X.");
            assertThat(updated.getPriority()).isEqualTo(TaskPriority.HIGH);
            assertThat(updated.getEstimatedHours()).isEqualTo(10);
            assertThat(updated.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 1));
            verify(taskRepository).save(sampleTask);
            verify(taskAssignmentRepository, never()).delete(any());
            verify(taskAssignmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw AccessDeniedException when employee is not assigned to task")
        void shouldThrowAccessDeniedWhenEmployeeNotAssignedToTask() {
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(100L, 20L)).thenReturn(false);

            assertThatThrownBy(() -> taskService.updateTaskStatusByEmployee(100L, 20L, TaskStatus.IN_PROGRESS))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("You are not assigned to this task");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null taskId for updateTaskStatusByEmployee")
        void shouldRejectNullTaskIdForStatusUpdate() {
            assertThatThrownBy(() -> taskService.updateTaskStatusByEmployee(null, 20L, TaskStatus.IN_PROGRESS))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task ID must not be null");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null employeeId for updateTaskStatusByEmployee")
        void shouldRejectNullEmployeeIdForStatusUpdate() {
            assertThatThrownBy(() -> taskService.updateTaskStatusByEmployee(100L, null, TaskStatus.IN_PROGRESS))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject null newStatus for updateTaskStatusByEmployee")
        void shouldRejectNullNewStatusForStatusUpdate() {
            assertThatThrownBy(() -> taskService.updateTaskStatusByEmployee(100L, 20L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("New task status must not be null");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when employee does not exist for updateTaskStatusByEmployee")
        void shouldThrowResourceNotFoundExceptionWhenEmployeeMissingInStatusUpdate() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.updateTaskStatusByEmployee(100L, 999L, TaskStatus.IN_PROGRESS))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with ID: 999");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject non-EMPLOYEE role for updateTaskStatusByEmployee")
        void shouldRejectNonEmployeeRoleForStatusUpdate() {
            User managerUser = new User("manager@example.com", "hash", Role.MANAGER);
            managerUser.setId(40L);
            when(userRepository.findById(40L)).thenReturn(Optional.of(managerUser));

            assertThatThrownBy(() -> taskService.updateTaskStatusByEmployee(100L, 40L, TaskStatus.IN_PROGRESS))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException when task does not exist for updateTaskStatusByEmployee")
        void shouldThrowResourceNotFoundExceptionWhenTaskMissingInStatusUpdate() {
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.updateTaskStatusByEmployee(404L, 20L, TaskStatus.IN_PROGRESS))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Task not found with ID: 404");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should allow same-status update idempotently")
        void shouldAllowSameStatusUpdateIdempotently() {
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(100L, 20L)).thenReturn(true);
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task updated = taskService.updateTaskStatusByEmployee(100L, 20L, TaskStatus.TODO);

            assertThat(updated).isNotNull();
            assertThat(updated.getStatus()).isEqualTo(TaskStatus.TODO);
            verify(taskRepository).save(sampleTask);
        }

        @Test
        @DisplayName("Should verify that updateTaskStatusByEmployee modifies only status and preserves other fields")
        void shouldVerifyOnlyStatusChangesAndOtherFieldsPreserved() {
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(100L, 20L)).thenReturn(true);
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task updated = taskService.updateTaskStatusByEmployee(100L, 20L, TaskStatus.COMPLETED);

            assertThat(updated.getStatus()).isEqualTo(TaskStatus.COMPLETED);
            assertThat(updated.getTitle()).isEqualTo("Develop Feature X");
            assertThat(updated.getDescription()).isEqualTo("Implement core business logic for Feature X.");
            assertThat(updated.getPriority()).isEqualTo(TaskPriority.HIGH);
            assertThat(updated.getEstimatedHours()).isEqualTo(10);
            assertThat(updated.getDueDate()).isEqualTo(LocalDate.of(2026, 12, 1));
            assertThat(updated.getId()).isEqualTo(100L);
            assertThat(updated.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 1, 1, 10, 0));

            verify(taskAssignmentRepository, never()).delete(any());
            verify(taskAssignmentRepository, never()).save(any());
            verify(userRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Stage 6.12 Assignment-Aware & Multi-Criteria Task Query Tests")
    class Stage612QueryTests {

        private User employee;
        private Task taskTodo;
        private Task taskInProgress;

        @BeforeEach
        void setUpQueryTests() {
            employee = new User("emp.q@example.com", "hash", Role.EMPLOYEE);
            employee.setId(20L);

            taskTodo = new Task("Task TODO", "Desc", TaskStatus.TODO, TaskPriority.HIGH);
            taskTodo.setId(101L);

            taskInProgress = new Task("Task In Progress", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH);
            taskInProgress.setId(102L);
        }

        @Test
        @DisplayName("getTasksByStatusAndPriority should return matching tasks")
        void shouldGetTasksByStatusAndPrioritySuccessfully() {
            when(taskRepository.findByStatusAndPriority(TaskStatus.TODO, TaskPriority.HIGH))
                    .thenReturn(List.of(taskTodo));

            List<Task> results = taskService.getTasksByStatusAndPriority(TaskStatus.TODO, TaskPriority.HIGH);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getId()).isEqualTo(101L);
            verify(taskRepository).findByStatusAndPriority(TaskStatus.TODO, TaskPriority.HIGH);
        }

        @Test
        @DisplayName("getTasksByStatusAndPriority should reject null status")
        void shouldRejectNullStatusForStatusAndPriority() {
            assertThatThrownBy(() -> taskService.getTasksByStatusAndPriority(null, TaskPriority.HIGH))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task status must not be null");

            verify(taskRepository, never()).findByStatusAndPriority(any(), any());
        }

        @Test
        @DisplayName("getTasksByStatusAndPriority should reject null priority")
        void shouldRejectNullPriorityForStatusAndPriority() {
            assertThatThrownBy(() -> taskService.getTasksByStatusAndPriority(TaskStatus.TODO, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task priority must not be null");

            verify(taskRepository, never()).findByStatusAndPriority(any(), any());
        }

        @Test
        @DisplayName("getUnassignedTasks should return unassigned tasks")
        void shouldGetUnassignedTasksSuccessfully() {
            when(taskRepository.findUnassignedTasks()).thenReturn(List.of(taskTodo));

            List<Task> results = taskService.getUnassignedTasks();

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getId()).isEqualTo(101L);
            verify(taskRepository).findUnassignedTasks();
        }

        @Test
        @DisplayName("getUnassignedTasks should return empty list when none exist")
        void shouldReturnEmptyListWhenNoUnassignedTasks() {
            when(taskRepository.findUnassignedTasks()).thenReturn(List.of());

            List<Task> results = taskService.getUnassignedTasks();

            assertThat(results).isEmpty();
            verify(taskRepository).findUnassignedTasks();
        }

        @Test
        @DisplayName("getTasksForEmployee with status should filter correctly")
        void shouldFilterAssignedTasksByStatus() {
            TaskAssignment a1 = new TaskAssignment(taskTodo, employee);
            TaskAssignment a2 = new TaskAssignment(taskInProgress, employee);

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(20L)).thenReturn(List.of(a1, a2));

            List<Task> results = taskService.getTasksForEmployee(20L, TaskStatus.IN_PROGRESS);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getId()).isEqualTo(102L);
            assertThat(results.get(0).getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        }

        @Test
        @DisplayName("getTasksForEmployee with null status should return all assigned tasks")
        void shouldReturnAllAssignedTasksWhenStatusIsNull() {
            TaskAssignment a1 = new TaskAssignment(taskTodo, employee);
            TaskAssignment a2 = new TaskAssignment(taskInProgress, employee);

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(20L)).thenReturn(List.of(a1, a2));

            List<Task> results = taskService.getTasksForEmployee(20L, null);

            assertThat(results).hasSize(2);
            assertThat(results).extracting(Task::getId).containsExactly(101L, 102L);
        }

        @Test
        @DisplayName("getTasksForEmployee with status should return empty list when employee has no assignments")
        void shouldReturnEmptyListWhenEmployeeHasNoAssignmentsForStatus() {
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(20L)).thenReturn(List.of());

            List<Task> results = taskService.getTasksForEmployee(20L, TaskStatus.TODO);

            assertThat(results).isEmpty();
        }

        @Test
        @DisplayName("getTasksForEmployee with status should reject null employeeId")
        void shouldRejectNullEmployeeIdForGetTasksWithStatus() {
            assertThatThrownBy(() -> taskService.getTasksForEmployee(null, TaskStatus.TODO))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");

            verify(userRepository, never()).findById(any());
        }

        @Test
        @DisplayName("getTasksForEmployee with status should throw ResourceNotFoundException for missing employee")
        void shouldThrowResourceNotFoundExceptionForMissingEmployeeWithStatus() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.getTasksForEmployee(999L, TaskStatus.TODO))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with ID: 999");
        }

        @Test
        @DisplayName("getTasksForEmployee with status should reject non-EMPLOYEE user")
        void shouldRejectNonEmployeeUserForGetTasksWithStatus() {
            User hr = new User("hr.test@example.com", "hash", Role.HR);
            hr.setId(30L);
            when(userRepository.findById(30L)).thenReturn(Optional.of(hr));

            assertThatThrownBy(() -> taskService.getTasksForEmployee(30L, TaskStatus.TODO))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");
        }

        @Test
        @DisplayName("getEmployeeTaskResponses should map project and standalone tasks with optional status filter")
        void shouldMapEmployeeTaskResponsesWithProjectAndStandaloneTasks() {
            User manager = new User("mgr.resp@example.com", "hash", Role.MANAGER);
            manager.setId(10L);
            Project project = new Project("Core Architecture", "Desc", manager, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(1));
            project.setId(77L);

            taskTodo.setProject(project);
            TaskAssignment a1 = new TaskAssignment(taskTodo, employee);
            TaskAssignment a2 = new TaskAssignment(taskInProgress, employee);

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(20L)).thenReturn(List.of(a1, a2));

            List<EmployeeTaskResponse> allResponses = taskService.getEmployeeTaskResponses(20L, null);
            assertThat(allResponses).hasSize(2);
            assertThat(allResponses.get(0).getProjectId()).isEqualTo(77L);
            assertThat(allResponses.get(0).getProjectName()).isEqualTo("Core Architecture");
            assertThat(allResponses.get(1).getProjectId()).isNull();
            assertThat(allResponses.get(1).getProjectName()).isNull();

            List<EmployeeTaskResponse> filteredResponses = taskService.getEmployeeTaskResponses(20L, TaskStatus.TODO);
            assertThat(filteredResponses).hasSize(1);
            assertThat(filteredResponses.get(0).getId()).isEqualTo(101L);
            assertThat(filteredResponses.get(0).getProjectName()).isEqualTo("Core Architecture");
        }
    }

    @Nested
    @DisplayName("Stage 6.13 Employee Workload & Capacity Visibility Tests")
    class Stage613WorkloadTests {

        private User employee;

        @BeforeEach
        void setUpWorkloadTests() {
            employee = new User("employee@example.com", "hash", Role.EMPLOYEE);
            employee.setId(20L);
        }

        @Test
        @DisplayName("Zero-assignment employee should return all zero metrics and not overloaded")
        void shouldReturnZeroMetricsForEmployeeWithZeroAssignments() {
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeId(20L)).thenReturn(List.of());

            EmployeeWorkloadResponse response = taskService.getEmployeeWorkload(20L, 40);

            assertThat(response).isNotNull();
            assertThat(response.getEmployeeId()).isEqualTo(20L);
            assertThat(response.getEmployeeEmail()).isEqualTo("employee@example.com");
            assertThat(response.getTotalAssignedTasks()).isZero();
            assertThat(response.getActiveTasksCount()).isZero();
            assertThat(response.getCompletedTasksCount()).isZero();
            assertThat(response.getCancelledTasksCount()).isZero();
            assertThat(response.getTotalEstimatedHours()).isZero();
            assertThat(response.getActiveEstimatedHours()).isZero();
            assertThat(response.getOverdueTasksCount()).isZero();
            assertThat(response.getCapacityThreshold()).isEqualTo(40);
            assertThat(response.isOverloaded()).isFalse();
        }

        @Test
        @DisplayName("Should accurately calculate status breakdown for assigned tasks")
        void shouldAccuratelyCalculateStatusBreakdown() {
            Task t1 = new Task("T1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 5, null);
            Task t2 = new Task("T2", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 10, null);
            Task t3 = new Task("T3", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.LOW, 8, null);
            Task t4 = new Task("T4", "Desc", TaskStatus.COMPLETED, TaskPriority.LOW, 12, null);
            Task t5 = new Task("T5", "Desc", TaskStatus.CANCELLED, TaskPriority.LOW, 4, null);

            List<TaskAssignment> assignments = List.of(
                    new TaskAssignment(t1, employee),
                    new TaskAssignment(t2, employee),
                    new TaskAssignment(t3, employee),
                    new TaskAssignment(t4, employee),
                    new TaskAssignment(t5, employee)
            );

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeId(20L)).thenReturn(assignments);

            EmployeeWorkloadResponse response = taskService.getEmployeeWorkload(20L, 40);

            assertThat(response.getTotalAssignedTasks()).isEqualTo(5);
            assertThat(response.getActiveTasksCount()).isEqualTo(3);
            assertThat(response.getCompletedTasksCount()).isEqualTo(1);
            assertThat(response.getCancelledTasksCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("Should separate total estimated hours and active estimated hours")
        void shouldSeparateTotalAndActiveHours() {
            Task t1 = new Task("T1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 10, null);
            Task t2 = new Task("T2", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 15, null);
            Task t3 = new Task("T3", "Desc", TaskStatus.COMPLETED, TaskPriority.LOW, 20, null);
            Task t4 = new Task("T4", "Desc", TaskStatus.CANCELLED, TaskPriority.LOW, 5, null);

            List<TaskAssignment> assignments = List.of(
                    new TaskAssignment(t1, employee),
                    new TaskAssignment(t2, employee),
                    new TaskAssignment(t3, employee),
                    new TaskAssignment(t4, employee)
            );

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeId(20L)).thenReturn(assignments);

            EmployeeWorkloadResponse response = taskService.getEmployeeWorkload(20L, 40);

            assertThat(response.getTotalEstimatedHours()).isEqualTo(50);
            assertThat(response.getActiveEstimatedHours()).isEqualTo(25);
            assertThat(response.isOverloaded()).isFalse();
        }

        @Test
        @DisplayName("Should treat null estimated hours as zero without throwing NPE")
        void shouldTreatNullEstimatedHoursAsZero() {
            Task t1 = new Task("T1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, null, null);
            Task t2 = new Task("T2", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 8, null);

            List<TaskAssignment> assignments = List.of(
                    new TaskAssignment(t1, employee),
                    new TaskAssignment(t2, employee)
            );

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeId(20L)).thenReturn(assignments);

            EmployeeWorkloadResponse response = taskService.getEmployeeWorkload(20L, 40);

            assertThat(response.getTotalEstimatedHours()).isEqualTo(8);
            assertThat(response.getActiveEstimatedHours()).isEqualTo(8);
        }

        @Test
        @DisplayName("Should accurately calculate overdue tasks for active tasks with past due dates")
        void shouldCalculateOverdueTasksCorrectly() {
            LocalDate today = LocalDate.now();
            Task tOverdue1 = new Task("T1", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 5, today.minusDays(2));
            Task tOverdue2 = new Task("T2", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 5, today.minusDays(1));
            Task tToday = new Task("T3", "Desc", TaskStatus.TODO, TaskPriority.LOW, 5, today);
            Task tFuture = new Task("T4", "Desc", TaskStatus.TODO, TaskPriority.LOW, 5, today.plusDays(3));
            Task tNoDueDate = new Task("T5", "Desc", TaskStatus.TODO, TaskPriority.LOW, 5, null);
            Task tCompletedPast = new Task("T6", "Desc", TaskStatus.COMPLETED, TaskPriority.HIGH, 5, today.minusDays(5));
            Task tCancelledPast = new Task("T7", "Desc", TaskStatus.CANCELLED, TaskPriority.HIGH, 5, today.minusDays(5));

            List<TaskAssignment> assignments = List.of(
                    new TaskAssignment(tOverdue1, employee),
                    new TaskAssignment(tOverdue2, employee),
                    new TaskAssignment(tToday, employee),
                    new TaskAssignment(tFuture, employee),
                    new TaskAssignment(tNoDueDate, employee),
                    new TaskAssignment(tCompletedPast, employee),
                    new TaskAssignment(tCancelledPast, employee)
            );

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeId(20L)).thenReturn(assignments);

            EmployeeWorkloadResponse response = taskService.getEmployeeWorkload(20L, 40);

            assertThat(response.getOverdueTasksCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("Should evaluate overloaded boundary correctly: active == threshold is NOT overloaded, active > threshold IS overloaded")
        void shouldEvaluateOverloadedBoundaryProperly() {
            Task tExact = new Task("Exact", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 40, null);
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeId(20L)).thenReturn(List.of(new TaskAssignment(tExact, employee)));

            EmployeeWorkloadResponse respExact = taskService.getEmployeeWorkload(20L, 40);
            assertThat(respExact.getActiveEstimatedHours()).isEqualTo(40);
            assertThat(respExact.isOverloaded()).isFalse();

            Task tOver = new Task("Over", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 41, null);
            when(taskAssignmentRepository.findByEmployeeId(20L)).thenReturn(List.of(new TaskAssignment(tOver, employee)));

            EmployeeWorkloadResponse respOver = taskService.getEmployeeWorkload(20L, 40);
            assertThat(respOver.getActiveEstimatedHours()).isEqualTo(41);
            assertThat(respOver.isOverloaded()).isTrue();

            Task tUnder = new Task("Under", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 39, null);
            when(taskAssignmentRepository.findByEmployeeId(20L)).thenReturn(List.of(new TaskAssignment(tUnder, employee)));

            EmployeeWorkloadResponse respUnder = taskService.getEmployeeWorkload(20L, 40);
            assertThat(respUnder.getActiveEstimatedHours()).isEqualTo(39);
            assertThat(respUnder.isOverloaded()).isFalse();
        }

        @Test
        @DisplayName("Should respect custom capacity threshold")
        void shouldRespectCustomCapacityThreshold() {
            Task t = new Task("Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 25, null);
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeId(20L)).thenReturn(List.of(new TaskAssignment(t, employee)));

            EmployeeWorkloadResponse resp1 = taskService.getEmployeeWorkload(20L, 20);
            assertThat(resp1.getCapacityThreshold()).isEqualTo(20);
            assertThat(resp1.isOverloaded()).isTrue();

            EmployeeWorkloadResponse resp2 = taskService.getEmployeeWorkload(20L, 30);
            assertThat(resp2.getCapacityThreshold()).isEqualTo(30);
            assertThat(resp2.isOverloaded()).isFalse();
        }

        @Test
        @DisplayName("Should reject negative capacity threshold")
        void shouldRejectNegativeCapacityThreshold() {
            assertThatThrownBy(() -> taskService.getEmployeeWorkload(20L, -1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Capacity threshold must be non-negative");

            assertThatThrownBy(() -> taskService.getAllEmployeeWorkloads(-5, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Capacity threshold must be non-negative");
        }

        @Test
        @DisplayName("Should reject null employeeId for getEmployeeWorkload")
        void shouldRejectNullEmployeeIdForWorkload() {
            assertThatThrownBy(() -> taskService.getEmployeeWorkload(null, 40))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");
        }

        @Test
        @DisplayName("Should throw ResourceNotFoundException for missing employee")
        void shouldThrowResourceNotFoundExceptionForMissingEmployee() {
            when(userRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.getEmployeeWorkload(404L, 40))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with ID: 404");
        }

        @Test
        @DisplayName("Should reject non-EMPLOYEE user for getEmployeeWorkload")
        void shouldRejectNonEmployeeForWorkload() {
            User managerUser = new User("mgr@example.com", "pass", Role.MANAGER);
            managerUser.setId(30L);
            when(userRepository.findById(30L)).thenReturn(Optional.of(managerUser));

            assertThatThrownBy(() -> taskService.getEmployeeWorkload(30L, 40))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");
        }

        @Test
        @DisplayName("getAllEmployeeWorkloads should return all employees and support overloaded filtering")
        void shouldGetAllEmployeeWorkloadsWithFiltering() {
            User emp1 = new User("emp1@example.com", "hash", Role.EMPLOYEE);
            emp1.setId(21L);
            User emp2 = new User("emp2@example.com", "hash", Role.EMPLOYEE);
            emp2.setId(22L);

            Task taskOver = new Task("Over", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 45, null);
            Task taskUnder = new Task("Under", "Desc", TaskStatus.TODO, TaskPriority.HIGH, 20, null);

            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of(emp1, emp2));
            when(taskAssignmentRepository.findByEmployeeId(21L)).thenReturn(List.of(new TaskAssignment(taskOver, emp1)));
            when(taskAssignmentRepository.findByEmployeeId(22L)).thenReturn(List.of(new TaskAssignment(taskUnder, emp2)));

            List<EmployeeWorkloadResponse> all = taskService.getAllEmployeeWorkloads(40, null);
            assertThat(all).hasSize(2);

            List<EmployeeWorkloadResponse> overloadedOnly = taskService.getAllEmployeeWorkloads(40, true);
            assertThat(overloadedOnly).hasSize(1);
            assertThat(overloadedOnly.get(0).getEmployeeId()).isEqualTo(21L);
            assertThat(overloadedOnly.get(0).isOverloaded()).isTrue();

            List<EmployeeWorkloadResponse> notOverloadedOnly = taskService.getAllEmployeeWorkloads(40, false);
            assertThat(notOverloadedOnly).hasSize(1);
            assertThat(notOverloadedOnly.get(0).getEmployeeId()).isEqualTo(22L);
            assertThat(notOverloadedOnly.get(0).isOverloaded()).isFalse();
        }

        @Test
        @DisplayName("getAllEmployeeWorkloads should return empty list when no employees exist")
        void shouldReturnEmptyListWhenNoEmployeesExist() {
            when(userRepository.findByRole(Role.EMPLOYEE)).thenReturn(List.of());

            List<EmployeeWorkloadResponse> result = taskService.getAllEmployeeWorkloads(40, null);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("Stage 6.14 Task Deadline Monitoring & Overdue Task Visibility Tests")
    class Stage614DeadlinesAndOverdueTests {

        private User employee;

        @BeforeEach
        void setUpDeadlineTests() {
            employee = new User("emp.deadline@example.com", "hash", Role.EMPLOYEE);
            employee.setId(20L);
        }

        @Test
        @DisplayName("getOverdueTasks should return all overdue tasks when priority is null")
        void shouldReturnAllOverdueTasksWhenPriorityIsNull() {
            Task t1 = new Task("T1", "D1", TaskStatus.TODO, TaskPriority.HIGH, 5, LocalDate.now().minusDays(2));
            Task t2 = new Task("T2", "D2", TaskStatus.IN_PROGRESS, TaskPriority.LOW, 4, LocalDate.now().minusDays(1));

            when(taskRepository.findOverdueTasks(any(LocalDate.class))).thenReturn(List.of(t1, t2));

            List<Task> overdue = taskService.getOverdueTasks(null);

            assertThat(overdue).hasSize(2);
            verify(taskRepository).findOverdueTasks(any(LocalDate.class));
        }

        @Test
        @DisplayName("getOverdueTasks should filter overdue tasks by priority when provided")
        void shouldFilterOverdueTasksByPriorityWhenProvided() {
            Task tHigh = new Task("T High", "D", TaskStatus.TODO, TaskPriority.HIGH, 5, LocalDate.now().minusDays(2));

            when(taskRepository.findOverdueTasksByPriority(any(LocalDate.class), any(TaskPriority.class)))
                    .thenReturn(List.of(tHigh));

            List<Task> overdue = taskService.getOverdueTasks(TaskPriority.HIGH);

            assertThat(overdue).hasSize(1);
            assertThat(overdue.get(0).getPriority()).isEqualTo(TaskPriority.HIGH);
            verify(taskRepository).findOverdueTasksByPriority(any(LocalDate.class), any(TaskPriority.class));
        }

        @Test
        @DisplayName("getOverdueTasks should return empty list when no overdue tasks exist")
        void shouldReturnEmptyListWhenNoOverdueTasksExist() {
            when(taskRepository.findOverdueTasks(any(LocalDate.class))).thenReturn(List.of());

            List<Task> overdue = taskService.getOverdueTasks(null);

            assertThat(overdue).isEmpty();
        }

        @Test
        @DisplayName("getOverdueTasksForEmployee should return only active overdue tasks for that employee")
        void shouldReturnOnlyActiveOverdueTasksForEmployee() {
            LocalDate today = LocalDate.now();
            Task tOverdue1 = new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 5, today.minusDays(2));
            tOverdue1.setId(101L);
            Task tOverdue2 = new Task("T2", "D", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 4, today.minusDays(1));
            tOverdue2.setId(102L);
            Task tFuture = new Task("T3", "D", TaskStatus.TODO, TaskPriority.LOW, 3, today.plusDays(3));
            tFuture.setId(103L);
            Task tCompletedPast = new Task("T4", "D", TaskStatus.COMPLETED, TaskPriority.HIGH, 5, today.minusDays(5));
            tCompletedPast.setId(104L);
            Task tCancelledPast = new Task("T5", "D", TaskStatus.CANCELLED, TaskPriority.HIGH, 5, today.minusDays(5));
            tCancelledPast.setId(105L);
            Task tNoDueDate = new Task("T6", "D", TaskStatus.TODO, TaskPriority.LOW, 5, null);
            tNoDueDate.setId(106L);

            List<TaskAssignment> assignments = List.of(
                    new TaskAssignment(tOverdue1, employee),
                    new TaskAssignment(tOverdue2, employee),
                    new TaskAssignment(tFuture, employee),
                    new TaskAssignment(tCompletedPast, employee),
                    new TaskAssignment(tCancelledPast, employee),
                    new TaskAssignment(tNoDueDate, employee)
            );

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(20L)).thenReturn(assignments);

            List<Task> result = taskService.getOverdueTasksForEmployee(20L);

            assertThat(result).hasSize(2);
            assertThat(result).extracting(Task::getId).containsExactlyInAnyOrder(101L, 102L);
        }

        @Test
        @DisplayName("getOverdueTasksForEmployee should return empty list when employee has no overdue tasks")
        void shouldReturnEmptyListWhenEmployeeHasNoOverdueTasks() {
            Task tFuture = new Task("T Future", "D", TaskStatus.TODO, TaskPriority.LOW, 3, LocalDate.now().plusDays(3));
            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(20L)).thenReturn(List.of(new TaskAssignment(tFuture, employee)));

            List<Task> result = taskService.getOverdueTasksForEmployee(20L);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("getOverdueTasksForEmployee should reject null employeeId")
        void shouldRejectNullEmployeeIdForOverdueTasks() {
            assertThatThrownBy(() -> taskService.getOverdueTasksForEmployee(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");
        }

        @Test
        @DisplayName("getOverdueTasksForEmployee should throw ResourceNotFoundException for missing employee")
        void shouldThrowResourceNotFoundExceptionForMissingEmployee() {
            when(userRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.getOverdueTasksForEmployee(404L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Employee not found with ID: 404");
        }

        @Test
        @DisplayName("getOverdueTasksForEmployee should reject non-EMPLOYEE user")
        void shouldRejectNonEmployeeUserForOverdueTasks() {
            User hr = new User("hr@example.com", "hash", Role.HR);
            hr.setId(30L);
            when(userRepository.findById(30L)).thenReturn(Optional.of(hr));

            assertThatThrownBy(() -> taskService.getOverdueTasksForEmployee(30L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("User must have EMPLOYEE role");
        }

        @Test
        @DisplayName("getDueSoonTasks should return tasks due within window")
        void shouldReturnTasksDueWithinWindow() {
            Task t1 = new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 5, LocalDate.now().plusDays(2));
            Task t2 = new Task("T2", "D", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 4, LocalDate.now().plusDays(5));

            when(taskRepository.findTasksDueBetween(any(LocalDate.class), any(LocalDate.class)))
                    .thenReturn(List.of(t1, t2));

            List<Task> dueSoon = taskService.getDueSoonTasks(7);

            assertThat(dueSoon).hasSize(2);
            verify(taskRepository).findTasksDueBetween(any(LocalDate.class), any(LocalDate.class));
        }

        @Test
        @DisplayName("getDueSoonTasks should reject negative days")
        void shouldRejectNegativeDaysForDueSoon() {
            assertThatThrownBy(() -> taskService.getDueSoonTasks(-1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Days must be non-negative");
        }

        @Test
        @DisplayName("getDueSoonTasksForEmployee should return only employee tasks due within window")
        void shouldReturnOnlyEmployeeTasksDueWithinWindow() {
            LocalDate today = LocalDate.now();
            Task tInWindow1 = new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 5, today.plusDays(2));
            tInWindow1.setId(201L);
            Task tInWindow2 = new Task("T2", "D", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 4, today);
            tInWindow2.setId(202L);
            Task tOutsideWindow = new Task("T3", "D", TaskStatus.TODO, TaskPriority.LOW, 3, today.plusDays(10));
            tOutsideWindow.setId(203L);
            Task tPast = new Task("T4", "D", TaskStatus.TODO, TaskPriority.HIGH, 5, today.minusDays(1));
            tPast.setId(204L);
            Task tCompleted = new Task("T5", "D", TaskStatus.COMPLETED, TaskPriority.HIGH, 5, today.plusDays(3));
            tCompleted.setId(205L);

            List<TaskAssignment> assignments = List.of(
                    new TaskAssignment(tInWindow1, employee),
                    new TaskAssignment(tInWindow2, employee),
                    new TaskAssignment(tOutsideWindow, employee),
                    new TaskAssignment(tPast, employee),
                    new TaskAssignment(tCompleted, employee)
            );

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(20L)).thenReturn(assignments);

            List<Task> result = taskService.getDueSoonTasksForEmployee(20L, 7);

            assertThat(result).hasSize(2);
            assertThat(result).extracting(Task::getId).containsExactlyInAnyOrder(201L, 202L);
        }

        @Test
        @DisplayName("getDueSoonTasksForEmployee should reject negative days")
        void shouldRejectNegativeDaysForEmployeeDueSoon() {
            assertThatThrownBy(() -> taskService.getDueSoonTasksForEmployee(20L, -5))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Days must be non-negative");
        }

        @Test
        @DisplayName("getDueSoonTasksForEmployee should reject null employeeId")
        void shouldRejectNullEmployeeIdForDueSoon() {
            assertThatThrownBy(() -> taskService.getDueSoonTasksForEmployee(null, 7))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Employee ID must not be null");
        }
    }

    @Nested
    @DisplayName("Stage 6.15: Task Portfolio Summary Tests")
    class Stage615TaskSummaryTests {

        @Test
        @DisplayName("getTaskSummary should return zero metrics when no tasks exist")
        void shouldReturnZeroMetricsWhenNoTasksExist() {
            when(taskRepository.findAll()).thenReturn(List.of());
            when(taskAssignmentRepository.findAll()).thenReturn(List.of());

            TaskSummaryResponse summary = taskService.getTaskSummary(7);

            assertThat(summary.getTotalTasks()).isEqualTo(0);
            assertThat(summary.getTodoTasks()).isEqualTo(0);
            assertThat(summary.getInProgressTasks()).isEqualTo(0);
            assertThat(summary.getCompletedTasks()).isEqualTo(0);
            assertThat(summary.getCancelledTasks()).isEqualTo(0);
            assertThat(summary.getLowPriorityTasks()).isEqualTo(0);
            assertThat(summary.getMediumPriorityTasks()).isEqualTo(0);
            assertThat(summary.getHighPriorityTasks()).isEqualTo(0);
            assertThat(summary.getCriticalPriorityTasks()).isEqualTo(0);
            assertThat(summary.getAssignedTasks()).isEqualTo(0);
            assertThat(summary.getUnassignedTasks()).isEqualTo(0);
            assertThat(summary.getOverdueTasks()).isEqualTo(0);
            assertThat(summary.getDueSoonTasks()).isEqualTo(0);
            assertThat(summary.getTasksWithoutDueDate()).isEqualTo(0);
            assertThat(summary.getTotalEstimatedHours()).isEqualTo(0);
            assertThat(summary.getActiveEstimatedHours()).isEqualTo(0);
            assertThat(summary.getCompletedEstimatedHours()).isEqualTo(0);
            assertThat(summary.getCompletionRate()).isEqualTo(0.0);
        }

        @Test
        @DisplayName("getTaskSummary should reject negative dueSoonDays")
        void shouldRejectNegativeDueSoonDays() {
            assertThatThrownBy(() -> taskService.getTaskSummary(-1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Due soon days must be non-negative");
        }

        @Test
        @DisplayName("getTaskSummary should accurately count statuses and priorities")
        void shouldAccuratelyCountStatusesAndPriorities() {
            Task t1 = new Task("T1", "D", TaskStatus.TODO, TaskPriority.LOW, 2, null);
            t1.setId(1L);
            Task t2 = new Task("T2", "D", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 4, null);
            t2.setId(2L);
            Task t3 = new Task("T3", "D", TaskStatus.COMPLETED, TaskPriority.HIGH, 6, null);
            t3.setId(3L);
            Task t4 = new Task("T4", "D", TaskStatus.CANCELLED, TaskPriority.CRITICAL, 8, null);
            t4.setId(4L);

            when(taskRepository.findAll()).thenReturn(List.of(t1, t2, t3, t4));
            when(taskAssignmentRepository.findAll()).thenReturn(List.of());

            TaskSummaryResponse summary = taskService.getTaskSummary(7);

            assertThat(summary.getTotalTasks()).isEqualTo(4);
            assertThat(summary.getTodoTasks()).isEqualTo(1);
            assertThat(summary.getInProgressTasks()).isEqualTo(1);
            assertThat(summary.getCompletedTasks()).isEqualTo(1);
            assertThat(summary.getCancelledTasks()).isEqualTo(1);
            assertThat(summary.getLowPriorityTasks()).isEqualTo(1);
            assertThat(summary.getMediumPriorityTasks()).isEqualTo(1);
            assertThat(summary.getHighPriorityTasks()).isEqualTo(1);
            assertThat(summary.getCriticalPriorityTasks()).isEqualTo(1);
        }

        @Test
        @DisplayName("getTaskSummary should accurately compute assigned and unassigned tasks")
        void shouldAccuratelyComputeAssignedAndUnassignedTasks() {
            Task t1 = new Task("T1", "D", TaskStatus.TODO, TaskPriority.LOW, 2, null);
            t1.setId(101L);
            Task t2 = new Task("T2", "D", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 4, null);
            t2.setId(102L);
            Task t3 = new Task("T3", "D", TaskStatus.TODO, TaskPriority.HIGH, 6, null);
            t3.setId(103L);

            User emp = new User("emp@test.com", "pass", Role.EMPLOYEE);
            emp.setId(50L);
            TaskAssignment a1 = new TaskAssignment(t1, emp);
            TaskAssignment a2 = new TaskAssignment(t2, emp);

            when(taskRepository.findAll()).thenReturn(List.of(t1, t2, t3));
            when(taskAssignmentRepository.findAll()).thenReturn(List.of(a1, a2));

            TaskSummaryResponse summary = taskService.getTaskSummary(7);

            assertThat(summary.getAssignedTasks()).isEqualTo(2);
            assertThat(summary.getUnassignedTasks()).isEqualTo(1);
        }

        @Test
        @DisplayName("getTaskSummary should accurately compute estimated hours")
        void shouldAccuratelyComputeEstimatedHours() {
            Task t1 = new Task("T1", "D", TaskStatus.TODO, TaskPriority.LOW, 10, null);
            Task t2 = new Task("T2", "D", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 5, null);
            Task t3 = new Task("T3", "D", TaskStatus.COMPLETED, TaskPriority.HIGH, 8, null);
            Task t4 = new Task("T4", "D", TaskStatus.CANCELLED, TaskPriority.CRITICAL, 4, null);
            Task t5 = new Task("T5", "D", TaskStatus.TODO, TaskPriority.LOW, null, null);

            when(taskRepository.findAll()).thenReturn(List.of(t1, t2, t3, t4, t5));
            when(taskAssignmentRepository.findAll()).thenReturn(List.of());

            TaskSummaryResponse summary = taskService.getTaskSummary(7);

            assertThat(summary.getTotalEstimatedHours()).isEqualTo(27);
            assertThat(summary.getActiveEstimatedHours()).isEqualTo(15);
            assertThat(summary.getCompletedEstimatedHours()).isEqualTo(8);
        }

        @Test
        @DisplayName("getTaskSummary should accurately compute overdue tasks")
        void shouldAccuratelyComputeOverdueTasks() {
            LocalDate today = LocalDate.now();
            Task t1 = new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 5, today.minusDays(2));
            Task t2 = new Task("T2", "D", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 4, today.minusDays(5));
            Task t3 = new Task("T3", "D", TaskStatus.COMPLETED, TaskPriority.HIGH, 5, today.minusDays(3));
            Task t4 = new Task("T4", "D", TaskStatus.CANCELLED, TaskPriority.HIGH, 5, today.minusDays(1));
            Task t5 = new Task("T5", "D", TaskStatus.TODO, TaskPriority.LOW, 3, today);
            Task t6 = new Task("T6", "D", TaskStatus.TODO, TaskPriority.LOW, 3, null);

            when(taskRepository.findAll()).thenReturn(List.of(t1, t2, t3, t4, t5, t6));
            when(taskAssignmentRepository.findAll()).thenReturn(List.of());

            TaskSummaryResponse summary = taskService.getTaskSummary(7);

            assertThat(summary.getOverdueTasks()).isEqualTo(2);
        }

        @Test
        @DisplayName("getTaskSummary should accurately compute due-soon tasks within window")
        void shouldAccuratelyComputeDueSoonTasksWithinWindow() {
            LocalDate today = LocalDate.now();
            Task t1 = new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 5, today.plusDays(2));
            Task t2 = new Task("T2", "D", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 4, today);
            Task t3 = new Task("T3", "D", TaskStatus.TODO, TaskPriority.LOW, 3, today.plusDays(7));
            Task t4 = new Task("T4", "D", TaskStatus.TODO, TaskPriority.LOW, 3, today.plusDays(8));
            Task t5 = new Task("T5", "D", TaskStatus.COMPLETED, TaskPriority.HIGH, 5, today.plusDays(3));
            Task t6 = new Task("T6", "D", TaskStatus.CANCELLED, TaskPriority.LOW, 2, today.plusDays(1));
            Task t7 = new Task("T7", "D", TaskStatus.TODO, TaskPriority.HIGH, 4, today.minusDays(1));

            when(taskRepository.findAll()).thenReturn(List.of(t1, t2, t3, t4, t5, t6, t7));
            when(taskAssignmentRepository.findAll()).thenReturn(List.of());

            TaskSummaryResponse summary = taskService.getTaskSummary(7);

            assertThat(summary.getDueSoonTasks()).isEqualTo(3);
        }

        @Test
        @DisplayName("getTaskSummary should accurately count tasks without due date")
        void shouldAccuratelyCountTasksWithoutDueDate() {
            LocalDate today = LocalDate.now();
            Task t1 = new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 5, null);
            Task t2 = new Task("T2", "D", TaskStatus.IN_PROGRESS, TaskPriority.MEDIUM, 4, null);
            Task t3 = new Task("T3", "D", TaskStatus.TODO, TaskPriority.LOW, 3, today);

            when(taskRepository.findAll()).thenReturn(List.of(t1, t2, t3));
            when(taskAssignmentRepository.findAll()).thenReturn(List.of());

            TaskSummaryResponse summary = taskService.getTaskSummary(7);

            assertThat(summary.getTasksWithoutDueDate()).isEqualTo(2);
        }

        @Test
        @DisplayName("getTaskSummary should accurately calculate completion rate")
        void shouldAccuratelyCalculateCompletionRate() {
            Task t1 = new Task("T1", "D", TaskStatus.COMPLETED, TaskPriority.HIGH, 5, null);
            Task t2 = new Task("T2", "D", TaskStatus.TODO, TaskPriority.MEDIUM, 4, null);
            Task t3 = new Task("T3", "D", TaskStatus.IN_PROGRESS, TaskPriority.LOW, 3, null);

            when(taskRepository.findAll()).thenReturn(List.of(t1, t2, t3));
            when(taskAssignmentRepository.findAll()).thenReturn(List.of());

            TaskSummaryResponse summary = taskService.getTaskSummary(7);

            assertThat(summary.getCompletionRate()).isEqualTo(33.33);
        }

        @Test
        @DisplayName("getTaskSummary should return 100.0 completion rate when all tasks are completed")
        void shouldReturn100CompletionRateWhenAllCompleted() {
            Task t1 = new Task("T1", "D", TaskStatus.COMPLETED, TaskPriority.HIGH, 5, null);
            Task t2 = new Task("T2", "D", TaskStatus.COMPLETED, TaskPriority.MEDIUM, 4, null);

            when(taskRepository.findAll()).thenReturn(List.of(t1, t2));
            when(taskAssignmentRepository.findAll()).thenReturn(List.of());

            TaskSummaryResponse summary = taskService.getTaskSummary(7);

            assertThat(summary.getCompletionRate()).isEqualTo(100.0);
        }

        @Test
        @DisplayName("getTaskSummary should handle null taskAssignmentRepository gracefully")
        void shouldHandleNullTaskAssignmentRepositoryGracefully() {
            TaskService singleRepoService = new TaskService(taskRepository);
            Task t1 = new Task("T1", "D", TaskStatus.TODO, TaskPriority.HIGH, 5, null);
            t1.setId(50L);

            when(taskRepository.findAll()).thenReturn(List.of(t1));

            TaskSummaryResponse summary = singleRepoService.getTaskSummary(7);

            assertThat(summary.getTotalTasks()).isEqualTo(1);
            assertThat(summary.getUnassignedTasks()).isEqualTo(1);
            assertThat(summary.getAssignedTasks()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("Stage 7.2 Project ↔ Task Service Integration Tests")
    class Stage72ProjectTaskServiceTests {

        private User manager;
        private Project sampleProject;

        @BeforeEach
        void setUpProject() {
            manager = new User("pm@example.com", "hash", Role.MANAGER);
            manager.setId(10L);

            sampleProject = new Project("Mobile App Redesign", "Overhaul mobile client", manager, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(3));
            sampleProject.setId(50L);
        }

        @Test
        @DisplayName("1. createTask with null projectId creates standalone task without querying projectRepository")
        void shouldCreateStandaloneTaskWithNullProjectId() {
            Task inputTask = new Task("Standalone Task", "No project", TaskStatus.TODO, TaskPriority.LOW);
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
                Task t = inv.getArgument(0);
                t.setId(1L);
                return t;
            });

            Task created = taskService.createTask(inputTask, null);

            assertThat(created).isNotNull();
            assertThat(created.getId()).isEqualTo(1L);
            assertThat(created.getProject()).isNull();
            verify(projectRepository, never()).findById(any());
            verify(taskRepository).save(inputTask);
        }

        @Test
        @DisplayName("2. createTask with valid projectId verifies project and attaches managed entity")
        void shouldCreateTaskWithValidProjectId() {
            Task inputTask = new Task("Project Task", "Linked to project", TaskStatus.TODO, TaskPriority.HIGH, 16, LocalDate.now().plusDays(10));
            when(projectRepository.findById(50L)).thenReturn(Optional.of(sampleProject));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
                Task t = inv.getArgument(0);
                t.setId(2L);
                return t;
            });

            Task created = taskService.createTask(inputTask, 50L);

            assertThat(created).isNotNull();
            assertThat(created.getId()).isEqualTo(2L);
            assertThat(created.getProject()).isNotNull();
            assertThat(created.getProject().getId()).isEqualTo(50L);
            assertThat(created.getProject().getName()).isEqualTo("Mobile App Redesign");
            verify(projectRepository).findById(50L);
            verify(taskRepository).save(inputTask);
        }

        @Test
        @DisplayName("3. createTask with non-existent projectId throws ResourceNotFoundException")
        void shouldRejectCreateTaskWithNonExistentProjectId() {
            Task inputTask = new Task("Invalid Project Task", "Desc", TaskStatus.TODO, TaskPriority.HIGH);
            when(projectRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.createTask(inputTask, 999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project not found with ID: 999");

            verify(projectRepository).findById(999L);
            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("4. createTask with Task entity holding Project stub resolves managed entity")
        void shouldCreateTaskWithEntityHoldingProjectStub() {
            Project stub = new Project("Stub", "Desc", manager);
            stub.setId(50L);

            Task inputTask = new Task("Stub Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 8, null, stub);
            when(projectRepository.findById(50L)).thenReturn(Optional.of(sampleProject));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task created = taskService.createTask(inputTask);

            assertThat(created.getProject()).isSameAs(sampleProject);
            verify(projectRepository).findById(50L);
            verify(taskRepository).save(inputTask);
        }

        @Test
        @DisplayName("5. createTask with Task entity holding non-existent Project stub throws ResourceNotFoundException")
        void shouldRejectCreateTaskWithEntityHoldingMissingProjectStub() {
            Project stub = new Project("Stub", "Desc", manager);
            stub.setId(999L);

            Task inputTask = new Task("Stub Task", "Desc", TaskStatus.TODO, TaskPriority.MEDIUM, 8, null, stub);
            when(projectRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> taskService.createTask(inputTask))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project not found with ID: 999");

            verify(projectRepository).findById(999L);
            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("6. updateTask with valid projectId associates managed project")
        void shouldUpdateTaskWithValidProjectId() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(projectRepository.findById(50L)).thenReturn(Optional.of(sampleProject));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task updatePayload = new Task("Updated Title", "Updated Desc", TaskStatus.IN_PROGRESS, TaskPriority.CRITICAL, 20, null);

            Task updated = taskService.updateTask(100L, updatePayload, 50L);

            assertThat(updated.getProject()).isNotNull();
            assertThat(updated.getProject().getId()).isEqualTo(50L);
            assertThat(updated.getTitle()).isEqualTo("Updated Title");
            verify(projectRepository).findById(50L);
            verify(taskRepository).save(sampleTask);
        }

        @Test
        @DisplayName("7. updateTask with null projectId clears project association on existing task")
        void shouldClearProjectAssociationOnUpdateWhenProjectIdIsNull() {
            sampleTask.setProject(sampleProject);
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task updatePayload = new Task("Updated Title", "Updated Desc", TaskStatus.IN_PROGRESS, TaskPriority.LOW, 5, null);

            Task updated = taskService.updateTask(100L, updatePayload, null);

            assertThat(updated.getProject()).isNull();
            verify(projectRepository, never()).findById(any());
            verify(taskRepository).save(sampleTask);
        }

        @Test
        @DisplayName("8. updateTask with non-existent projectId throws ResourceNotFoundException")
        void shouldRejectUpdateTaskWithNonExistentProjectId() {
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(projectRepository.findById(999L)).thenReturn(Optional.empty());

            Task updatePayload = new Task("Updated Title", "Updated Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 10, null);

            assertThatThrownBy(() -> taskService.updateTask(100L, updatePayload, 999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project not found with ID: 999");

            verify(projectRepository).findById(999L);
            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("9. getTasksByProjectId returns matching tasks when project exists")
        void shouldGetTasksByProjectIdSuccessfully() {
            when(projectRepository.existsById(50L)).thenReturn(true);
            when(taskRepository.findByProjectIdWithProject(50L)).thenReturn(List.of(sampleTask));

            List<Task> tasks = taskService.getTasksByProjectId(50L);

            assertThat(tasks).hasSize(1);
            assertThat(tasks.get(0).getId()).isEqualTo(100L);
            verify(projectRepository).existsById(50L);
            verify(taskRepository).findByProjectIdWithProject(50L);
        }

        @Test
        @DisplayName("10. getTasksByProjectId throws ResourceNotFoundException when project does not exist")
        void shouldThrowResourceNotFoundWhenGettingTasksForNonExistentProjectId() {
            when(projectRepository.existsById(999L)).thenReturn(false);

            assertThatThrownBy(() -> taskService.getTasksByProjectId(999L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project not found with ID: 999");

            verify(projectRepository).existsById(999L);
            verify(taskRepository, never()).findByProjectIdWithProject(any());
        }

        @Test
        @DisplayName("11. getTasksByProjectId rejects null projectId with IllegalArgumentException")
        void shouldRejectNullProjectIdForGetTasksByProjectId() {
            assertThatThrownBy(() -> taskService.getTasksByProjectId(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Project ID must not be null");

            verify(projectRepository, never()).existsById(any());
        }

        @Test
        @DisplayName("12. getTasksByProjectIdAndStatus returns matching tasks when project exists and status matches")
        void shouldGetTasksByProjectIdAndStatusSuccessfully() {
            when(projectRepository.existsById(50L)).thenReturn(true);
            when(taskRepository.findByProjectIdAndStatus(50L, TaskStatus.TODO)).thenReturn(List.of(sampleTask));

            List<Task> tasks = taskService.getTasksByProjectIdAndStatus(50L, TaskStatus.TODO);

            assertThat(tasks).hasSize(1);
            assertThat(tasks.get(0).getStatus()).isEqualTo(TaskStatus.TODO);
            verify(projectRepository).existsById(50L);
            verify(taskRepository).findByProjectIdAndStatus(50L, TaskStatus.TODO);
        }

        @Test
        @DisplayName("13. getTasksByProjectIdAndStatus throws ResourceNotFoundException when project does not exist")
        void shouldThrowResourceNotFoundWhenGettingTasksByProjectIdAndStatusForMissingProject() {
            when(projectRepository.existsById(999L)).thenReturn(false);

            assertThatThrownBy(() -> taskService.getTasksByProjectIdAndStatus(999L, TaskStatus.TODO))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Project not found with ID: 999");

            verify(projectRepository).existsById(999L);
            verify(taskRepository, never()).findByProjectIdAndStatus(any(), any());
        }

        @Test
        @DisplayName("14. getTasksByProjectIdAndStatus rejects null projectId or status with IllegalArgumentException")
        void shouldRejectNullProjectIdOrStatusForGetTasksByProjectIdAndStatus() {
            assertThatThrownBy(() -> taskService.getTasksByProjectIdAndStatus(null, TaskStatus.TODO))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Project ID must not be null");

            assertThatThrownBy(() -> taskService.getTasksByProjectIdAndStatus(50L, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Task status must not be null");
        }

        @Test
        @DisplayName("15. Task assignment remains independent of project association")
        void shouldVerifyTaskAssignmentUnaffectedByProject() {
            User employee = new User("emp@example.com", "hash", Role.EMPLOYEE);
            employee.setId(20L);

            sampleTask.setProject(sampleProject);
            TaskAssignment assignment = new TaskAssignment(sampleTask, employee);

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(20L)).thenReturn(List.of(assignment));

            List<Task> tasks = taskService.getTasksForEmployee(20L);

            assertThat(tasks).hasSize(1);
            assertThat(tasks.get(0).getProject()).isNotNull();
            assertThat(tasks.get(0).getProject().getId()).isEqualTo(50L);
        }

        @Test
        @DisplayName("16. updateTask moving task to project succeeds when all assignees are members of target project")
        void shouldAllowMovingTaskToProjectWhenAllAssigneesAreMembers() {
            User employee = new User("emp@example.com", "hash", Role.EMPLOYEE);
            employee.setId(20L);
            TaskAssignment assignment = new TaskAssignment(sampleTask, employee);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(projectRepository.findById(50L)).thenReturn(Optional.of(sampleProject));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(List.of(assignment));
            when(projectMembershipRepository.existsByProjectIdAndEmployeeId(50L, 20L)).thenReturn(true);
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task updatePayload = new Task("Updated Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 10, null);
            Task result = taskService.updateTask(100L, updatePayload, 50L);

            assertThat(result).isNotNull();
            assertThat(result.getProject()).isEqualTo(sampleProject);
            verify(projectMembershipRepository).existsByProjectIdAndEmployeeId(50L, 20L);
        }

        @Test
        @DisplayName("17. updateTask moving task to project is rejected when an assignee is NOT a member of target project")
        void shouldRejectMovingTaskToProjectWhenAssigneeIsNotMember() {
            User employee = new User("emp@example.com", "hash", Role.EMPLOYEE);
            employee.setId(20L);
            TaskAssignment assignment = new TaskAssignment(sampleTask, employee);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskAssignmentRepository.findByTaskId(100L)).thenReturn(List.of(assignment));
            when(projectMembershipRepository.existsByProjectIdAndEmployeeId(50L, 20L)).thenReturn(false);

            Task updatePayload = new Task("Updated Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 10, null);

            assertThatThrownBy(() -> taskService.updateTask(100L, updatePayload, 50L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Cannot assign task to project: assigned employee with ID 20 is not a member of target project 50");

            verify(projectRepository, never()).findById(any());
            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("18. updateTask with null projectId (clearing project) succeeds and preserves assignments")
        void shouldAllowClearingProjectEvenWhenTaskHasAssignees() {
            User employee = new User("emp@example.com", "hash", Role.EMPLOYEE);
            employee.setId(20L);
            sampleTask.setProject(sampleProject);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task updatePayload = new Task("Updated Task", "Desc", TaskStatus.IN_PROGRESS, TaskPriority.LOW, 5, null);
            Task result = taskService.updateTask(100L, updatePayload, null);

            assertThat(result).isNotNull();
            assertThat(result.getProject()).isNull();
            verify(projectMembershipRepository, never()).existsByProjectIdAndEmployeeId(any(), any());
        }
    }

    @Nested
    @DisplayName("Task Execution and Progress Tracking Tests")
    class TaskExecutionTests {

        private Project sampleProject;

        @BeforeEach
        void setUpProject() {
            User manager = new User("pm@example.com", "hash", Role.MANAGER);
            manager.setId(10L);
            sampleProject = new Project("Mobile App Redesign", "Overhaul mobile client", manager, ProjectStatus.ACTIVE, LocalDate.now(), LocalDate.now().plusMonths(3));
            sampleProject.setId(50L);
        }

        @Test
        @DisplayName("Valid progress update updates progress and status")
        void shouldUpdateExecutionSuccessfully() {
            sampleTask.setStatus(TaskStatus.TODO);
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task result = taskService.updateTaskExecution(100L, TaskStatus.IN_PROGRESS, 45);

            assertThat(result.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
            assertThat(result.getProgressPercentage()).isEqualTo(45);
            assertThat(result.getStartedAt()).isNotNull();
            assertThat(result.getCompletedAt()).isNull();
        }

        @Test
        @DisplayName("Progress below 0 throws IllegalArgumentException")
        void shouldRejectNegativeProgress() {
            assertThatThrownBy(() -> taskService.updateTaskExecution(100L, TaskStatus.IN_PROGRESS, -1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Progress percentage must be between 0 and 100");
        }

        @Test
        @DisplayName("Progress above 100 throws IllegalArgumentException")
        void shouldRejectProgressOver100() {
            assertThatThrownBy(() -> taskService.updateTaskExecution(100L, TaskStatus.IN_PROGRESS, 101))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Progress percentage must be between 0 and 100");
        }

        @Test
        @DisplayName("Transition to IN_PROGRESS sets startedAt")
        void shouldSetStartedAtOnTransitionToInProgress() {
            sampleTask.setStatus(TaskStatus.TODO);
            sampleTask.setStartedAt(null);
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task result = taskService.updateTaskExecution(100L, TaskStatus.IN_PROGRESS, 10);

            assertThat(result.getStartedAt()).isNotNull();
        }

        @Test
        @DisplayName("Subsequent IN_PROGRESS updates preserve original startedAt")
        void shouldPreserveStartedAtOnSubsequentUpdates() {
            LocalDateTime originalStart = LocalDateTime.now().minusDays(2);
            sampleTask.setStatus(TaskStatus.IN_PROGRESS);
            sampleTask.setStartedAt(originalStart);
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task result = taskService.updateTaskExecution(100L, TaskStatus.IN_PROGRESS, 60);

            assertThat(result.getStartedAt()).isEqualTo(originalStart);
        }

        @Test
        @DisplayName("Transition to COMPLETED sets completedAt and forces progress to 100")
        void shouldSetCompletedAtAndForceProgress100OnCompletion() {
            sampleTask.setStatus(TaskStatus.IN_PROGRESS);
            sampleTask.setProgressPercentage(50);
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task result = taskService.updateTaskExecution(100L, TaskStatus.COMPLETED, 80);

            assertThat(result.getStatus()).isEqualTo(TaskStatus.COMPLETED);
            assertThat(result.getProgressPercentage()).isEqualTo(100);
            assertThat(result.getCompletedAt()).isNotNull();
            assertThat(result.getStartedAt()).isNotNull();
        }

        @Test
        @DisplayName("Reopening from COMPLETED to IN_PROGRESS clears completedAt and preserves startedAt")
        void shouldClearCompletedAtOnReopen() {
            LocalDateTime originalStart = LocalDateTime.now().minusDays(3);
            sampleTask.setStatus(TaskStatus.COMPLETED);
            sampleTask.setStartedAt(originalStart);
            sampleTask.setCompletedAt(LocalDateTime.now().minusDays(1));
            sampleTask.setProgressPercentage(100);

            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task result = taskService.updateTaskExecution(100L, TaskStatus.IN_PROGRESS, 80);

            assertThat(result.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
            assertThat(result.getProgressPercentage()).isEqualTo(80);
            assertThat(result.getCompletedAt()).isNull();
            assertThat(result.getStartedAt()).isEqualTo(originalStart);
        }

        @Test
        @DisplayName("Employee updating unassigned task throws AccessDeniedException")
        void shouldRejectEmployeeUpdatingUnassignedTask() {
            User employee = new User("emp@example.com", "hash", Role.EMPLOYEE);
            employee.setId(20L);

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(100L, 20L)).thenReturn(false);

            assertThatThrownBy(() -> taskService.updateTaskExecution(100L, 20L, TaskStatus.IN_PROGRESS, 30))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("You are not assigned to this task");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Employee updating assigned task succeeds")
        void shouldAllowEmployeeUpdatingAssignedTask() {
            User employee = new User("emp@example.com", "hash", Role.EMPLOYEE);
            employee.setId(20L);

            when(userRepository.findById(20L)).thenReturn(Optional.of(employee));
            when(taskAssignmentRepository.existsByTaskIdAndEmployeeId(100L, 20L)).thenReturn(true);
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task result = taskService.updateTaskExecution(100L, 20L, TaskStatus.IN_PROGRESS, 50);

            assertThat(result.getProgressPercentage()).isEqualTo(50);
            verify(taskRepository).save(sampleTask);
        }

        @Test
        @DisplayName("Candidate updating task execution throws AccessDeniedException")
        void shouldRejectCandidateUpdatingTaskExecution() {
            User candidate = new User("cand@example.com", "hash", Role.CANDIDATE);
            candidate.setId(30L);

            when(userRepository.findById(30L)).thenReturn(Optional.of(candidate));

            assertThatThrownBy(() -> taskService.updateTaskExecution(100L, 30L, TaskStatus.IN_PROGRESS, 50))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Candidates are not allowed to update task execution");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Manager/HR/Admin updating execution succeeds without checking assignment")
        void shouldAllowManagerToUpdateExecutionWithoutAssignment() {
            User manager = new User("mgr@example.com", "hash", Role.MANAGER);
            manager.setId(5L);

            when(userRepository.findById(5L)).thenReturn(Optional.of(manager));
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task result = taskService.updateTaskExecution(100L, 5L, TaskStatus.IN_PROGRESS, 75);

            assertThat(result.getProgressPercentage()).isEqualTo(75);
            verify(taskAssignmentRepository, never()).existsByTaskIdAndEmployeeId(any(), any());
        }

        @Test
        @DisplayName("Preserves project association when updating execution")
        void shouldPreserveProjectAssociationOnExecutionUpdate() {
            sampleTask.setProject(sampleProject);
            when(taskRepository.findById(100L)).thenReturn(Optional.of(sampleTask));
            when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

            Task result = taskService.updateTaskExecution(100L, TaskStatus.IN_PROGRESS, 50);

            assertThat(result.getProject()).isEqualTo(sampleProject);
        }
    }
}
