package com.taskmatch.task;

import com.taskmatch.task.dto.TaskAssignmentCreateRequest;
import com.taskmatch.task.dto.TaskAssignmentResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.taskmatch.config.OwnershipSecurityHelper;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.Set;

@RestController
@RequestMapping("/api/task-assignments")
public class TaskAssignmentController {

    private final TaskAssignmentService taskAssignmentService;
    private final OwnershipSecurityHelper securityHelper;

    @Autowired
    public TaskAssignmentController(
            TaskAssignmentService taskAssignmentService,
            OwnershipSecurityHelper securityHelper
    ) {
        this.taskAssignmentService = Objects.requireNonNull(taskAssignmentService, "taskAssignmentService must not be null");
        this.securityHelper = Objects.requireNonNull(securityHelper, "securityHelper must not be null");
    }

    @PostMapping
    public ResponseEntity<TaskAssignmentResponse> assignEmployeeToTask(
            @Valid @RequestBody TaskAssignmentCreateRequest request,
            Authentication authentication
    ) {
        if (request.getTaskId() != null) {
            securityHelper.requireTaskManageAccess(request.getTaskId(), authentication);
        }
        TaskAssignment assignment = taskAssignmentService.assignEmployeeToTask(request.getTaskId(), request.getEmployeeId());
        return ResponseEntity.status(HttpStatus.CREATED).body(TaskAssignmentResponse.from(assignment));
    }

    @GetMapping("/{assignmentId}")
    public ResponseEntity<TaskAssignmentResponse> getAssignment(
            @PathVariable Long assignmentId,
            Authentication authentication
    ) {
        securityHelper.requireTaskAssignmentReadAccess(assignmentId, authentication);
        TaskAssignment assignment = taskAssignmentService.getAssignment(assignmentId);
        return ResponseEntity.ok(TaskAssignmentResponse.from(assignment));
    }

    @GetMapping("/task/{taskId}")
    public ResponseEntity<List<TaskAssignmentResponse>> getAssignmentsByTask(
            @PathVariable Long taskId,
            Authentication authentication
    ) {
        securityHelper.requireTaskReadAccess(taskId, authentication);
        List<TaskAssignmentResponse> responses = taskAssignmentService.getAssignmentsByTask(taskId).stream()
                .map(TaskAssignmentResponse::from)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<List<TaskAssignmentResponse>> getAssignmentsByEmployee(
            @PathVariable Long employeeId,
            Authentication authentication
    ) {
        User caller = securityHelper.requireEmployeeAssignmentsReadAccess(employeeId, authentication);
        List<TaskAssignment> assignments = taskAssignmentService.getAssignmentsByEmployee(employeeId);
        if (caller.getRole() == Role.MANAGER) {
            List<Long> taskIds = assignments.stream().map(a -> a.getTask().getId()).toList();
            Set<Long> accessibleTaskIds = securityHelper.resolveAccessibleTaskIdsForManager(taskIds, caller.getId());
            assignments = assignments.stream()
                    .filter(a -> accessibleTaskIds.contains(a.getTask().getId()))
                    .toList();
        }
        List<TaskAssignmentResponse> responses = assignments.stream()
                .map(TaskAssignmentResponse::from)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping
    public ResponseEntity<List<TaskAssignmentResponse>> getAllAssignments(Authentication authentication) {
        User caller = securityHelper.requireAuthenticatedUser(authentication);
        List<TaskAssignment> assignments = taskAssignmentService.getAllAssignments();
        if (caller.getRole() == Role.MANAGER) {
            List<Long> taskIds = assignments.stream().map(a -> a.getTask().getId()).toList();
            Set<Long> accessibleTaskIds = securityHelper.resolveAccessibleTaskIdsForManager(taskIds, caller.getId());
            assignments = assignments.stream()
                    .filter(a -> accessibleTaskIds.contains(a.getTask().getId()))
                    .toList();
        }
        List<TaskAssignmentResponse> responses = assignments.stream()
                .map(TaskAssignmentResponse::from)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/task/{taskId}/employee/{employeeId}")
    public ResponseEntity<TaskAssignmentResponse> getAssignmentByTaskAndEmployee(
            @PathVariable Long taskId,
            @PathVariable Long employeeId,
            Authentication authentication
    ) {
        securityHelper.requireTaskReadAccess(taskId, authentication);
        TaskAssignment assignment = taskAssignmentService.getAssignmentByTaskAndEmployee(taskId, employeeId);
        return ResponseEntity.ok(TaskAssignmentResponse.from(assignment));
    }

    @DeleteMapping("/task/{taskId}/employee/{employeeId}")
    public ResponseEntity<Void> unassignEmployeeFromTask(
            @PathVariable Long taskId,
            @PathVariable Long employeeId,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        taskAssignmentService.unassignEmployeeFromTask(taskId, employeeId);
        return ResponseEntity.noContent().build();
    }
}
