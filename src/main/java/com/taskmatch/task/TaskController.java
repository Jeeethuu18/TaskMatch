package com.taskmatch.task;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.config.OwnershipSecurityHelper;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.dto.EmployeeTaskResponse;
import com.taskmatch.task.dto.EmployeeTaskStatusUpdateRequest;
import com.taskmatch.task.dto.EmployeeWorkloadResponse;
import com.taskmatch.task.dto.TaskExecutionUpdateRequest;
import com.taskmatch.task.dto.TaskSummaryResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.Set;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;
    private final UserRepository userRepository;
    private final OwnershipSecurityHelper securityHelper;

    public TaskController(TaskService taskService) {
        this(taskService, null, null);
    }

    public TaskController(TaskService taskService, UserRepository userRepository) {
        this(taskService, userRepository, null);
    }

    @Autowired
    public TaskController(TaskService taskService, UserRepository userRepository, OwnershipSecurityHelper securityHelper) {
        this.taskService = Objects.requireNonNull(taskService, "taskService must not be null");
        this.userRepository = userRepository;
        this.securityHelper = Objects.requireNonNull(securityHelper, "securityHelper must not be null");
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (securityHelper != null) {
            return securityHelper.requireAuthenticatedUser(authentication);
        }
        if (authentication == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof User user) {
            return user;
        }
        String email;
        if (principal instanceof org.springframework.security.core.userdetails.UserDetails userDetails) {
            email = userDetails.getUsername();
        } else if (principal instanceof String emailStr) {
            email = emailStr;
        } else {
            email = authentication.getName();
        }
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    private List<TaskResponse> toScopedTaskResponses(List<Task> tasks, Authentication authentication) {
        User caller = getAuthenticatedUser(authentication);
        if (caller.getRole() == Role.ADMIN) {
            return tasks.stream().map(TaskResponse::from).toList();
        }
        if (caller.getRole() == Role.MANAGER) {
            List<Long> taskIds = tasks.stream().map(Task::getId).toList();
            Set<Long> accessibleIds = securityHelper.resolveAccessibleTaskIdsForManager(taskIds, caller.getId());
            return tasks.stream()
                    .filter(task -> accessibleIds.contains(task.getId()))
                    .map(TaskResponse::from)
                    .toList();
        }
        throw new AccessDeniedException("Access denied: insufficient permissions to list tasks");
    }

    @GetMapping("/my")
    public ResponseEntity<List<EmployeeTaskResponse>> getMyTasks(
            Authentication authentication,
            @RequestParam(required = false) TaskStatus status
    ) {
        User user = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(taskService.getEmployeeTaskResponses(user.getId(), status));
    }

    @PutMapping("/my/{taskId}/status")
    public ResponseEntity<EmployeeTaskResponse> updateMyTaskStatus(
            Authentication authentication,
            @PathVariable Long taskId,
            @Valid @RequestBody EmployeeTaskStatusUpdateRequest request
    ) {
        User user = getAuthenticatedUser(authentication);
        Task updatedTask = taskService.updateTaskStatusByEmployee(taskId, user.getId(), request.getStatus());
        return ResponseEntity.ok(EmployeeTaskResponse.from(updatedTask));
    }

    @GetMapping("/my/workload")
    public ResponseEntity<EmployeeWorkloadResponse> getMyWorkload(
            Authentication authentication,
            @RequestParam(defaultValue = "40") int capacityThreshold
    ) {
        User user = getAuthenticatedUser(authentication);
        EmployeeWorkloadResponse response = taskService.getEmployeeWorkload(user.getId(), capacityThreshold);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/my/overdue")
    public ResponseEntity<List<EmployeeTaskResponse>> getMyOverdueTasks(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        List<Task> tasks = taskService.getOverdueTasksForEmployee(user.getId());
        List<EmployeeTaskResponse> response = tasks.stream()
                .map(EmployeeTaskResponse::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/my/due-soon")
    public ResponseEntity<List<EmployeeTaskResponse>> getMyDueSoonTasks(
            Authentication authentication,
            @RequestParam(defaultValue = "7") int days
    ) {
        User user = getAuthenticatedUser(authentication);
        List<Task> tasks = taskService.getDueSoonTasksForEmployee(user.getId(), days);
        List<EmployeeTaskResponse> response = tasks.stream()
                .map(EmployeeTaskResponse::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/employee/{employeeId}/workload")
    public ResponseEntity<EmployeeWorkloadResponse> getEmployeeWorkload(
            @PathVariable Long employeeId,
            @RequestParam(defaultValue = "40") int capacityThreshold
    ) {
        EmployeeWorkloadResponse response = taskService.getEmployeeWorkload(employeeId, capacityThreshold);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/employee/{employeeId}/overdue")
    public ResponseEntity<List<TaskResponse>> getEmployeeOverdueTasks(
            @PathVariable Long employeeId
    ) {
        List<TaskResponse> responses = taskService.getOverdueTasksForEmployee(employeeId).stream()
                .map(TaskResponse::from)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/workload")
    public ResponseEntity<List<EmployeeWorkloadResponse>> getAllEmployeeWorkloads(
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(required = false) Boolean overloaded
    ) {
        List<EmployeeWorkloadResponse> responses = taskService.getAllEmployeeWorkloads(capacityThreshold, overloaded);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/overdue")
    public ResponseEntity<List<TaskResponse>> getOverdueTasks(
            @RequestParam(required = false) TaskPriority priority
    ) {
        List<TaskResponse> responses = taskService.getOverdueTasks(priority).stream()
                .map(TaskResponse::from)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/due-soon")
    public ResponseEntity<List<TaskResponse>> getDueSoonTasks(
            @RequestParam(defaultValue = "7") int days
    ) {
        List<TaskResponse> responses = taskService.getDueSoonTasks(days).stream()
                .map(TaskResponse::from)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/summary")
    public ResponseEntity<TaskSummaryResponse> getTaskSummary(
            @RequestParam(defaultValue = "7") int dueSoonDays
    ) {
        TaskSummaryResponse response = taskService.getTaskSummary(dueSoonDays);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<TaskResponse>> getAllTasks(Authentication authentication) {
        return ResponseEntity.ok(toScopedTaskResponses(taskService.getAllTasks(), authentication));
    }

    @GetMapping("/filter")
    public ResponseEntity<List<TaskResponse>> filterTasks(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            Authentication authentication
    ) {
        List<Task> tasks;
        if (status != null && priority != null) {
            tasks = taskService.getTasksByStatusAndPriority(status, priority);
        } else if (status != null) {
            tasks = taskService.getTasksByStatus(status);
        } else if (priority != null) {
            tasks = taskService.getTasksByPriority(priority);
        } else {
            tasks = taskService.getAllTasks();
        }
        return ResponseEntity.ok(toScopedTaskResponses(tasks, authentication));
    }

    @GetMapping("/unassigned")
    public ResponseEntity<List<TaskResponse>> getUnassignedTasks(Authentication authentication) {
        return ResponseEntity.ok(toScopedTaskResponses(taskService.getUnassignedTasks(), authentication));
    }

    @GetMapping("/{taskId}")
    public ResponseEntity<TaskResponse> getTaskById(
            @PathVariable Long taskId,
            Authentication authentication
    ) {
        securityHelper.requireTaskReadAccess(taskId, authentication);
        Task task = taskService.getTask(taskId);
        return ResponseEntity.ok(TaskResponse.from(task));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<TaskResponse>> getTasksByStatus(
            @PathVariable TaskStatus status,
            Authentication authentication
    ) {
        return ResponseEntity.ok(toScopedTaskResponses(taskService.getTasksByStatus(status), authentication));
    }

    @GetMapping("/priority/{priority}")
    public ResponseEntity<List<TaskResponse>> getTasksByPriority(
            @PathVariable TaskPriority priority,
            Authentication authentication
    ) {
        return ResponseEntity.ok(toScopedTaskResponses(taskService.getTasksByPriority(priority), authentication));
    }

    @PostMapping
    public ResponseEntity<TaskResponse> createTask(
            @Valid @RequestBody TaskCreateRequest request,
            Authentication authentication
    ) {
        if (request.getProjectId() != null) {
            securityHelper.requireProjectManageAccess(request.getProjectId(), authentication);
        } else {
            securityHelper.requireAuthenticatedUser(authentication);
        }
        Task task = new Task(
                request.getTitle(),
                request.getDescription(),
                request.getStatus(),
                request.getPriority(),
                request.getEstimatedHours(),
                request.getDueDate()
        );
        Task created = taskService.createTask(task, request.getProjectId());
        return ResponseEntity.status(HttpStatus.CREATED).body(TaskResponse.from(created));
    }

    @PutMapping("/{taskId}")
    public ResponseEntity<TaskResponse> updateTask(
            @PathVariable Long taskId,
            @Valid @RequestBody TaskUpdateRequest request,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        if (request.getProjectId() != null) {
            securityHelper.requireProjectManageAccess(request.getProjectId(), authentication);
        }
        Task updatePayload = new Task(
                request.getTitle(),
                request.getDescription(),
                request.getStatus(),
                request.getPriority(),
                request.getEstimatedHours(),
                request.getDueDate()
        );
        Task updated = taskService.updateTask(taskId, updatePayload, request.getProjectId());
        return ResponseEntity.ok(TaskResponse.from(updated));
    }

    @PutMapping("/{taskId}/status")
    public ResponseEntity<TaskResponse> updateTaskStatus(
            @PathVariable Long taskId,
            @Valid @RequestBody TaskStatusUpdateRequest request,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        Task updated = taskService.updateTaskStatus(taskId, request.getStatus());
        return ResponseEntity.ok(TaskResponse.from(updated));
    }

    @PutMapping("/{taskId}/execution")
    public ResponseEntity<TaskResponse> updateTaskExecution(
            Authentication authentication,
            @PathVariable Long taskId,
            @Valid @RequestBody TaskExecutionUpdateRequest request
    ) {
        User user = getAuthenticatedUser(authentication);
        Task updated = taskService.updateTaskExecution(taskId, user.getId(), request.getStatus(), request.getProgressPercentage());
        return ResponseEntity.ok(TaskResponse.from(updated));
    }

    @DeleteMapping("/{taskId}")
    public ResponseEntity<Void> deleteTask(
            @PathVariable Long taskId,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        taskService.deleteTask(taskId);
        return ResponseEntity.noContent().build();
    }
}
