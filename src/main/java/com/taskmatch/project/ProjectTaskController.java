package com.taskmatch.project;

import com.taskmatch.config.OwnershipSecurityHelper;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskCreateRequest;
import com.taskmatch.task.TaskResponse;
import com.taskmatch.task.TaskService;
import com.taskmatch.task.TaskStatus;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/projects/{projectId}/tasks")
public class ProjectTaskController {

    private final TaskService taskService;
    private final OwnershipSecurityHelper securityHelper;

    @Autowired
    public ProjectTaskController(TaskService taskService, OwnershipSecurityHelper securityHelper) {
        this.taskService = Objects.requireNonNull(taskService, "taskService must not be null");
        this.securityHelper = Objects.requireNonNull(securityHelper, "securityHelper must not be null");
    }

    @PostMapping
    public ResponseEntity<TaskResponse> createTaskForProject(
            @PathVariable Long projectId,
            @Valid @RequestBody TaskCreateRequest request,
            Authentication authentication
    ) {
        securityHelper.requireProjectManageAccess(projectId, authentication);
        Task task = new Task(
                request.getTitle(),
                request.getDescription(),
                request.getStatus(),
                request.getPriority(),
                request.getEstimatedHours(),
                request.getDueDate()
        );
        Task created = taskService.createTask(task, projectId);
        return ResponseEntity.status(HttpStatus.CREATED).body(TaskResponse.from(created));
    }

    @GetMapping
    public ResponseEntity<List<TaskResponse>> getProjectTasks(
            @PathVariable Long projectId,
            @RequestParam(required = false) TaskStatus status,
            Authentication authentication
    ) {
        securityHelper.requireProjectReadAccess(projectId, authentication);
        List<Task> tasks;
        if (status != null) {
            tasks = taskService.getTasksByProjectIdAndStatus(projectId, status);
        } else {
            tasks = taskService.getTasksByProjectId(projectId);
        }
        List<TaskResponse> responses = tasks.stream()
                .map(TaskResponse::from)
                .toList();
        return ResponseEntity.ok(responses);
    }
}
