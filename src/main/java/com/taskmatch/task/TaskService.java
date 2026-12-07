package com.taskmatch.task;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.dto.EmployeeTaskResponse;
import com.taskmatch.task.dto.EmployeeWorkloadResponse;
import com.taskmatch.task.dto.TaskSummaryResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskService.class);

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final TaskSkillRepository taskSkillRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMembershipRepository projectMembershipRepository;

    public TaskService(TaskRepository taskRepository) {
        this(taskRepository, null, null, null, null, null);
    }

    public TaskService(TaskRepository taskRepository,
                       UserRepository userRepository,
                       TaskAssignmentRepository taskAssignmentRepository) {
        this(taskRepository, userRepository, taskAssignmentRepository, null, null, null);
    }

    public TaskService(TaskRepository taskRepository,
                       UserRepository userRepository,
                       TaskAssignmentRepository taskAssignmentRepository,
                       TaskSkillRepository taskSkillRepository) {
        this(taskRepository, userRepository, taskAssignmentRepository, taskSkillRepository, null, null);
    }

    public TaskService(TaskRepository taskRepository,
                       UserRepository userRepository,
                       TaskAssignmentRepository taskAssignmentRepository,
                       TaskSkillRepository taskSkillRepository,
                       ProjectRepository projectRepository) {
        this(taskRepository, userRepository, taskAssignmentRepository, taskSkillRepository, projectRepository, null);
    }

    @Autowired
    public TaskService(TaskRepository taskRepository,
                       UserRepository userRepository,
                       TaskAssignmentRepository taskAssignmentRepository,
                       @Autowired(required = false) TaskSkillRepository taskSkillRepository,
                       @Autowired(required = false) ProjectRepository projectRepository,
                       @Autowired(required = false) ProjectMembershipRepository projectMembershipRepository) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.taskAssignmentRepository = taskAssignmentRepository;
        this.taskSkillRepository = taskSkillRepository;
        this.projectRepository = projectRepository;
        this.projectMembershipRepository = projectMembershipRepository;
    }

    @Transactional
    public Task createTask(Task task) {
        if (task == null) {
            throw new IllegalArgumentException("Task must not be null");
        }
        validateTaskFields(task);

        if (task.getProject() != null && task.getProject().getId() != null) {
            Long projectId = task.getProject().getId();
            if (projectRepository != null) {
                Project project = projectRepository.findById(projectId)
                        .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));
                task.setProject(project);
            }
        } else {
            task.setProject(null);
        }

        initializeExecutionOnCreate(task);
        task.setId(null);
        Task saved = taskRepository.save(task);
        log.info("Created task: taskId={}, title={}, status={}", saved.getId(), saved.getTitle(), saved.getStatus());
        return saved;
    }

    @Transactional
    public Task createTask(Task task, Long projectId) {
        if (task == null) {
            throw new IllegalArgumentException("Task must not be null");
        }
        validateTaskFields(task);

        if (projectId != null) {
            if (projectRepository != null) {
                Project project = projectRepository.findById(projectId)
                        .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));
                task.setProject(project);
            }
        } else {
            task.setProject(null);
        }

        initializeExecutionOnCreate(task);
        task.setId(null);
        Task saved = taskRepository.save(task);
        log.info("Created task: taskId={}, title={}, status={}, projectId={}", saved.getId(), saved.getTitle(), saved.getStatus(), projectId);
        return saved;
    }

    private void initializeExecutionOnCreate(Task task) {
        if (task.getProgressPercentage() == null) {
            task.setProgressPercentage(0);
        }
        if (task.getStatus() == TaskStatus.IN_PROGRESS && task.getStartedAt() == null) {
            task.setStartedAt(LocalDateTime.now());
        } else if (task.getStatus() == TaskStatus.COMPLETED) {
            if (task.getStartedAt() == null) {
                task.setStartedAt(LocalDateTime.now());
            }
            if (task.getCompletedAt() == null) {
                task.setCompletedAt(LocalDateTime.now());
            }
            task.setProgressPercentage(100);
        }
    }

    @Transactional(readOnly = true)
    public Task getTask(Long taskId) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));
    }

    @Transactional(readOnly = true)
    public List<Task> getAllTasks() {
        return taskRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Task> getTasksByStatus(TaskStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Task status must not be null");
        }
        return taskRepository.findByStatus(status);
    }

    @Transactional(readOnly = true)
    public List<Task> getTasksByPriority(TaskPriority priority) {
        if (priority == null) {
            throw new IllegalArgumentException("Task priority must not be null");
        }
        return taskRepository.findByPriority(priority);
    }

    @Transactional(readOnly = true)
    public List<Task> getTasksByStatusAndPriority(TaskStatus status, TaskPriority priority) {
        if (status == null) {
            throw new IllegalArgumentException("Task status must not be null");
        }
        if (priority == null) {
            throw new IllegalArgumentException("Task priority must not be null");
        }
        return taskRepository.findByStatusAndPriority(status, priority);
    }

    @Transactional(readOnly = true)
    public List<Task> getUnassignedTasks() {
        return taskRepository.findUnassignedTasks();
    }

    @Transactional
    public Task updateTask(Long taskId, Task updatedTask) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (updatedTask == null) {
            throw new IllegalArgumentException("Updated task must not be null");
        }
        validateTaskFields(updatedTask);

        Task existingTask = getTask(taskId);

        existingTask.setTitle(updatedTask.getTitle());
        existingTask.setDescription(updatedTask.getDescription());
        existingTask.setStatus(updatedTask.getStatus());
        existingTask.setPriority(updatedTask.getPriority());
        existingTask.setEstimatedHours(updatedTask.getEstimatedHours());
        existingTask.setDueDate(updatedTask.getDueDate());

        if (updatedTask.getProject() != null && updatedTask.getProject().getId() != null) {
            Long projectId = updatedTask.getProject().getId();
            validateTaskAssignmentsForTargetProject(taskId, projectId);
            if (projectRepository != null) {
                Project project = projectRepository.findById(projectId)
                        .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));
                existingTask.setProject(project);
            }
        } else {
            existingTask.setProject(null);
        }

        return taskRepository.save(existingTask);
    }

    @Transactional
    public Task updateTask(Long taskId, Task updatedTask, Long projectId) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (updatedTask == null) {
            throw new IllegalArgumentException("Updated task must not be null");
        }
        validateTaskFields(updatedTask);

        Task existingTask = getTask(taskId);

        existingTask.setTitle(updatedTask.getTitle());
        existingTask.setDescription(updatedTask.getDescription());
        existingTask.setStatus(updatedTask.getStatus());
        existingTask.setPriority(updatedTask.getPriority());
        existingTask.setEstimatedHours(updatedTask.getEstimatedHours());
        existingTask.setDueDate(updatedTask.getDueDate());

        if (projectId != null) {
            validateTaskAssignmentsForTargetProject(taskId, projectId);
            if (projectRepository != null) {
                Project project = projectRepository.findById(projectId)
                        .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + projectId));
                existingTask.setProject(project);
            }
        } else {
            existingTask.setProject(null);
        }

        return taskRepository.save(existingTask);
    }

    private void validateTaskAssignmentsForTargetProject(Long taskId, Long targetProjectId) {
        if (targetProjectId != null && taskAssignmentRepository != null && projectMembershipRepository != null) {
            List<TaskAssignment> assignments = taskAssignmentRepository.findByTaskId(taskId);
            for (TaskAssignment assignment : assignments) {
                if (assignment.getEmployee() != null && assignment.getEmployee().getId() != null) {
                    Long employeeId = assignment.getEmployee().getId();
                    if (!projectMembershipRepository.existsByProjectIdAndEmployeeId(targetProjectId, employeeId)) {
                        throw new IllegalArgumentException(
                                "Cannot assign task to project: assigned employee with ID " + employeeId +
                                " is not a member of target project " + targetProjectId
                        );
                    }
                }
            }
        }
    }

    @Transactional
    public Task updateTaskStatus(Long taskId, TaskStatus newStatus) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (newStatus == null) {
            throw new IllegalArgumentException("New task status must not be null");
        }

        Task existingTask = getTask(taskId);
        applyStatusAndProgress(existingTask, newStatus, null);

        Task saved = taskRepository.save(existingTask);
        log.info("Updated task status: taskId={}, newStatus={}", taskId, newStatus);
        return saved;
    }

    @Transactional
    public Task deleteTask(Long taskId) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }

        Task existingTask = getTask(taskId);
        if (taskAssignmentRepository != null && !taskAssignmentRepository.findByTaskId(taskId).isEmpty()) {
            throw new IllegalStateException("Cannot delete task with active assignments");
        }
        if (taskSkillRepository != null) {
            List<TaskSkill> taskSkills = taskSkillRepository.findByTaskId(taskId);
            taskSkillRepository.deleteAll(taskSkills);
        }
        taskRepository.delete(existingTask);
        log.info("Deleted task: taskId={}", taskId);
        return existingTask;
    }

    @Transactional(readOnly = true)
    public List<Task> getTasksForEmployee(Long employeeId) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }

        List<TaskAssignment> assignments = taskAssignmentRepository.findByEmployeeIdWithTaskAndProject(employeeId);
        return assignments.stream()
                .map(TaskAssignment::getTask)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Task> getTasksForEmployee(Long employeeId, TaskStatus status) {
        List<Task> tasks = getTasksForEmployee(employeeId);
        if (status == null) {
            return tasks;
        }
        return tasks.stream()
                .filter(t -> t.getStatus() == status)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EmployeeTaskResponse> getEmployeeTaskResponses(Long employeeId, TaskStatus status) {
        return getTasksForEmployee(employeeId, status).stream()
                .map(EmployeeTaskResponse::from)
                .toList();
    }

    @Transactional
    public Task updateTaskStatusByEmployee(Long taskId, Long employeeId, TaskStatus newStatus) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        if (newStatus == null) {
            throw new IllegalArgumentException("New task status must not be null");
        }

        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        if (!taskAssignmentRepository.existsByTaskIdAndEmployeeId(taskId, employeeId)) {
            throw new AccessDeniedException("You are not assigned to this task");
        }

        applyStatusAndProgress(task, newStatus, null);
        return taskRepository.save(task);
    }

    @Transactional
    public Task updateTaskExecution(Long taskId, Long userId, TaskStatus status, Integer progressPercentage) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("Status is required");
        }
        if (progressPercentage != null && (progressPercentage < 0 || progressPercentage > 100)) {
            throw new IllegalArgumentException("Progress percentage must be between 0 and 100");
        }

        if (userId != null && userRepository != null) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));

            if (user.getRole() == Role.EMPLOYEE) {
                if (taskAssignmentRepository != null && !taskAssignmentRepository.existsByTaskIdAndEmployeeId(taskId, userId)) {
                    throw new AccessDeniedException("You are not assigned to this task");
                }
            } else if (user.getRole() == Role.MANAGER) {
                Task targetTask = taskRepository.findById(taskId)
                        .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));
                if (targetTask.getProject() != null
                        && (targetTask.getProject().getManager() == null
                            || !targetTask.getProject().getManager().getId().equals(userId))) {
                    throw new AccessDeniedException("You are not authorized to update execution of tasks in another manager's project");
                }
            } else if (user.getRole() == Role.CANDIDATE) {
                throw new AccessDeniedException("Candidates are not allowed to update task execution");
            } else if (user.getRole() != Role.ADMIN) {
                throw new AccessDeniedException("Access denied: insufficient permissions to update task execution");
            }
        }

        return updateTaskExecution(taskId, status, progressPercentage);
    }

    @Transactional
    public Task updateTaskExecution(Long taskId, TaskStatus status, Integer progressPercentage) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("Status is required");
        }
        if (progressPercentage != null && (progressPercentage < 0 || progressPercentage > 100)) {
            throw new IllegalArgumentException("Progress percentage must be between 0 and 100");
        }

        Task task = getTask(taskId);
        applyStatusAndProgress(task, status, progressPercentage);

        return taskRepository.save(task);
    }

    private void applyStatusAndProgress(Task task, TaskStatus status, Integer progressPercentage) {
        if (progressPercentage != null && (progressPercentage < 0 || progressPercentage > 100)) {
            throw new IllegalArgumentException("Progress percentage must be between 0 and 100");
        }

        task.setStatus(status);

        if (status == TaskStatus.IN_PROGRESS) {
            if (task.getStartedAt() == null) {
                task.setStartedAt(LocalDateTime.now());
            }
            task.setCompletedAt(null);
            if (progressPercentage != null) {
                task.setProgressPercentage(progressPercentage);
            } else if (task.getProgressPercentage() == null) {
                task.setProgressPercentage(0);
            }
        } else if (status == TaskStatus.COMPLETED) {
            if (task.getStartedAt() == null) {
                task.setStartedAt(LocalDateTime.now());
            }
            task.setCompletedAt(LocalDateTime.now());
            task.setProgressPercentage(100);
        } else if (status == TaskStatus.TODO) {
            task.setCompletedAt(null);
            if (progressPercentage != null) {
                task.setProgressPercentage(progressPercentage);
            } else if (task.getProgressPercentage() == null) {
                task.setProgressPercentage(0);
            }
        } else if (status == TaskStatus.CANCELLED) {
            task.setCompletedAt(null);
            if (progressPercentage != null) {
                task.setProgressPercentage(progressPercentage);
            }
        }
    }

    @Transactional(readOnly = true)
    public EmployeeWorkloadResponse getEmployeeWorkload(Long employeeId, int capacityThreshold) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }

        List<TaskAssignment> assignments = taskAssignmentRepository.findByEmployeeId(employeeId);
        List<Task> tasks = assignments.stream()
                .map(TaskAssignment::getTask)
                .toList();

        return computeWorkloadResponse(employee, tasks, capacityThreshold);
    }

    @Transactional(readOnly = true)
    public List<EmployeeWorkloadResponse> getAllEmployeeWorkloads(int capacityThreshold, Boolean overloaded) {
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        List<User> employees = userRepository.findByRole(Role.EMPLOYEE);
        return employees.stream()
                .map(emp -> {
                    List<TaskAssignment> assignments = taskAssignmentRepository.findByEmployeeId(emp.getId());
                    List<Task> tasks = assignments.stream()
                            .map(TaskAssignment::getTask)
                            .toList();
                    return computeWorkloadResponse(emp, tasks, capacityThreshold);
                })
                .filter(w -> overloaded == null || w.isOverloaded() == overloaded)
                .toList();
    }

    private EmployeeWorkloadResponse computeWorkloadResponse(User employee, List<Task> tasks, int capacityThreshold) {
        int totalAssignedTasks = tasks.size();
        int activeTasksCount = 0;
        int completedTasksCount = 0;
        int cancelledTasksCount = 0;
        int totalEstimatedHours = 0;
        int activeEstimatedHours = 0;
        int overdueTasksCount = 0;
        LocalDate today = LocalDate.now();

        for (Task task : tasks) {
            TaskStatus status = task.getStatus();
            int hours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;
            totalEstimatedHours += hours;

            if (status == TaskStatus.TODO || status == TaskStatus.IN_PROGRESS) {
                activeTasksCount++;
                activeEstimatedHours += hours;
                if (task.getDueDate() != null && task.getDueDate().isBefore(today)) {
                    overdueTasksCount++;
                }
            } else if (status == TaskStatus.COMPLETED) {
                completedTasksCount++;
            } else if (status == TaskStatus.CANCELLED) {
                cancelledTasksCount++;
            }
        }

        boolean isOverloaded = activeEstimatedHours > capacityThreshold;

        return new EmployeeWorkloadResponse(
                employee.getId(),
                employee.getEmail(),
                totalAssignedTasks,
                activeTasksCount,
                completedTasksCount,
                cancelledTasksCount,
                totalEstimatedHours,
                activeEstimatedHours,
                overdueTasksCount,
                capacityThreshold,
                isOverloaded
        );
    }

    @Transactional(readOnly = true)
    public List<Task> getOverdueTasks(TaskPriority priority) {
        LocalDate today = LocalDate.now();
        if (priority != null) {
            return taskRepository.findOverdueTasksByPriority(today, priority);
        }
        return taskRepository.findOverdueTasks(today);
    }

    @Transactional(readOnly = true)
    public List<Task> getOverdueTasksForEmployee(Long employeeId) {
        List<Task> tasks = getTasksForEmployee(employeeId);
        LocalDate today = LocalDate.now();
        return tasks.stream()
                .filter(t -> (t.getStatus() == TaskStatus.TODO || t.getStatus() == TaskStatus.IN_PROGRESS)
                        && t.getDueDate() != null
                        && t.getDueDate().isBefore(today))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Task> getDueSoonTasks(int days) {
        if (days < 0) {
            throw new IllegalArgumentException("Days must be non-negative");
        }
        LocalDate today = LocalDate.now();
        LocalDate endDate = today.plusDays(days);
        return taskRepository.findTasksDueBetween(today, endDate);
    }

    @Transactional(readOnly = true)
    public List<Task> getDueSoonTasksForEmployee(Long employeeId, int days) {
        if (days < 0) {
            throw new IllegalArgumentException("Days must be non-negative");
        }
        List<Task> tasks = getTasksForEmployee(employeeId);
        LocalDate today = LocalDate.now();
        LocalDate endDate = today.plusDays(days);
        return tasks.stream()
                .filter(t -> (t.getStatus() == TaskStatus.TODO || t.getStatus() == TaskStatus.IN_PROGRESS)
                        && t.getDueDate() != null
                        && !t.getDueDate().isBefore(today)
                        && !t.getDueDate().isAfter(endDate))
                .toList();
    }

    @Transactional(readOnly = true)
    public TaskSummaryResponse getTaskSummary(int dueSoonDays) {
        if (dueSoonDays < 0) {
            throw new IllegalArgumentException("Due soon days must be non-negative");
        }

        List<Task> allTasks = taskRepository.findAll();
        List<TaskAssignment> allAssignments = taskAssignmentRepository != null
                ? taskAssignmentRepository.findAll()
                : List.of();
        Set<Long> assignedTaskIds = allAssignments.stream()
                .map(a -> a.getTask() != null ? a.getTask().getId() : null)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        long totalTasks = allTasks.size();
        long todoTasks = 0;
        long inProgressTasks = 0;
        long completedTasks = 0;
        long cancelledTasks = 0;

        long lowPriorityTasks = 0;
        long mediumPriorityTasks = 0;
        long highPriorityTasks = 0;
        long criticalPriorityTasks = 0;

        long assignedTasks = 0;
        long unassignedTasks = 0;

        long overdueTasks = 0;
        long dueSoonTasks = 0;
        long tasksWithoutDueDate = 0;

        int totalEstimatedHours = 0;
        int activeEstimatedHours = 0;
        int completedEstimatedHours = 0;

        LocalDate today = LocalDate.now();
        LocalDate dueSoonEnd = today.plusDays(dueSoonDays);

        for (Task task : allTasks) {
            // Status counts & Effort hours
            TaskStatus status = task.getStatus();
            int hours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;
            totalEstimatedHours += hours;

            if (status == TaskStatus.TODO) {
                todoTasks++;
                activeEstimatedHours += hours;
            } else if (status == TaskStatus.IN_PROGRESS) {
                inProgressTasks++;
                activeEstimatedHours += hours;
            } else if (status == TaskStatus.COMPLETED) {
                completedTasks++;
                completedEstimatedHours += hours;
            } else if (status == TaskStatus.CANCELLED) {
                cancelledTasks++;
            }

            // Priority counts
            TaskPriority priority = task.getPriority();
            if (priority == TaskPriority.LOW) {
                lowPriorityTasks++;
            } else if (priority == TaskPriority.MEDIUM) {
                mediumPriorityTasks++;
            } else if (priority == TaskPriority.HIGH) {
                highPriorityTasks++;
            } else if (priority == TaskPriority.CRITICAL) {
                criticalPriorityTasks++;
            }

            // Assignment counts
            if (task.getId() != null && assignedTaskIds.contains(task.getId())) {
                assignedTasks++;
            } else {
                unassignedTasks++;
            }

            // Deadlines
            LocalDate dueDate = task.getDueDate();
            if (dueDate == null) {
                tasksWithoutDueDate++;
            } else {
                boolean isActive = (status == TaskStatus.TODO || status == TaskStatus.IN_PROGRESS);
                if (isActive) {
                    if (dueDate.isBefore(today)) {
                        overdueTasks++;
                    }
                    if (!dueDate.isBefore(today) && !dueDate.isAfter(dueSoonEnd)) {
                        dueSoonTasks++;
                    }
                }
            }
        }

        double completionRate = totalTasks > 0
                ? Math.round((completedTasks * 100.0 / totalTasks) * 100.0) / 100.0
                : 0.0;

        return new TaskSummaryResponse(
                totalTasks,
                todoTasks,
                inProgressTasks,
                completedTasks,
                cancelledTasks,
                lowPriorityTasks,
                mediumPriorityTasks,
                highPriorityTasks,
                criticalPriorityTasks,
                assignedTasks,
                unassignedTasks,
                overdueTasks,
                dueSoonTasks,
                tasksWithoutDueDate,
                totalEstimatedHours,
                activeEstimatedHours,
                completedEstimatedHours,
                completionRate
        );
    }

    @Transactional(readOnly = true)
    public List<Task> getTasksByProjectId(Long projectId) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project ID must not be null");
        }
        if (projectRepository != null && !projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with ID: " + projectId);
        }
        return taskRepository.findByProjectIdWithProject(projectId);
    }

    @Transactional(readOnly = true)
    public List<Task> getTasksByProjectIdAndStatus(Long projectId, TaskStatus status) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project ID must not be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("Task status must not be null");
        }
        if (projectRepository != null && !projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found with ID: " + projectId);
        }
        return taskRepository.findByProjectIdAndStatus(projectId, status);
    }

    private void validateTaskFields(Task task) {
        if (task.getTitle() == null || task.getTitle().isBlank()) {
            throw new IllegalArgumentException("Title is required");
        }
        if (task.getTitle().length() > 150) {
            throw new IllegalArgumentException("Title must not exceed 150 characters");
        }
        if (task.getStatus() == null) {
            throw new IllegalArgumentException("Status is required");
        }
        if (task.getPriority() == null) {
            throw new IllegalArgumentException("Priority is required");
        }
        if (task.getEstimatedHours() != null && task.getEstimatedHours() < 0) {
            throw new IllegalArgumentException("Estimated hours must be non-negative");
        }
    }
}
