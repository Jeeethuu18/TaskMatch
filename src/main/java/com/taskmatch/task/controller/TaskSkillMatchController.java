package com.taskmatch.task.controller;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.EmployeeTaskMatchResponse;
import com.taskmatch.task.dto.TaskSkillMatchResponse;
import com.taskmatch.task.service.TaskSkillMatchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/tasks")
public class TaskSkillMatchController {

    private final TaskSkillMatchService taskSkillMatchService;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;

    @Autowired
    public TaskSkillMatchController(TaskSkillMatchService taskSkillMatchService,
                                    UserRepository userRepository,
                                    TaskRepository taskRepository) {
        this.taskSkillMatchService = Objects.requireNonNull(taskSkillMatchService, "TaskSkillMatchService must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "UserRepository must not be null");
        this.taskRepository = Objects.requireNonNull(taskRepository, "TaskRepository must not be null");
    }

    private User getAuthenticatedUser(Authentication authentication) {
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
        if (email == null) {
            throw new AccessDeniedException("Authentication principal name is null");
        }
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found: " + email));
    }

    /**
     * Reusable object-level authorization helper for task ownership.
     * Enforces that MANAGER callers can only access tasks in projects they manage,
     * denies standalone tasks for MANAGER, and grants global visibility to ADMIN.
     */
    private Task enforceTaskOwnership(Long taskId, Authentication authentication) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (authentication == null) {
            throw new AccessDeniedException("Authentication is required");
        }
        User user = getAuthenticatedUser(authentication);
        if (user == null) {
            throw new AccessDeniedException("Authenticated user could not be determined");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        if (user.getRole() == Role.ADMIN) {
            return task;
        }

        if (user.getRole() == Role.MANAGER) {
            if (task.getProject() != null && task.getProject().getManager() != null
                    && task.getProject().getManager().getId().equals(user.getId())) {
                return task;
            }
            throw new AccessDeniedException("You are not authorized to access task-skill matches for this task");
        }

        throw new AccessDeniedException("Access denied: only MANAGER or ADMIN can access task-skill matches for tasks");
    }

    @GetMapping("/{taskId}/match/my")
    public ResponseEntity<TaskSkillMatchResponse> getMyTaskMatch(
            @PathVariable Long taskId,
            Authentication authentication
    ) {
        User currentUser = getAuthenticatedUser(authentication);
        if (currentUser.getRole() != Role.EMPLOYEE) {
            throw new AccessDeniedException("Access denied: only EMPLOYEE can access personal task match");
        }
        if (!taskRepository.existsById(taskId)) {
            throw new ResourceNotFoundException("Task not found with ID: " + taskId);
        }
        TaskSkillMatchResponse response = taskSkillMatchService.assessMatch(taskId, currentUser.getId());
        return ResponseEntity.ok(response);
    }

    @GetMapping({"/{taskId}/match/{employeeId:[0-9]+}", "/{taskId}/match/employee/{employeeId}"})
    public ResponseEntity<TaskSkillMatchResponse> getEmployeeTaskMatch(
            @PathVariable Long taskId,
            @PathVariable Long employeeId,
            Authentication authentication
    ) {
        enforceTaskOwnership(taskId, authentication);
        TaskSkillMatchResponse response = taskSkillMatchService.assessMatch(taskId, employeeId);
        return ResponseEntity.ok(response);
    }

    @GetMapping({"/{taskId}/matches", "/{taskId}/match/candidates"})
    public ResponseEntity<List<TaskSkillMatchResponse>> getMatchingEmployees(
            @PathVariable Long taskId,
            @RequestParam(required = false) Double minMatchPercentage,
            @RequestParam(required = false, defaultValue = "false") Boolean fullyQualifiedOnly,
            Authentication authentication
    ) {
        enforceTaskOwnership(taskId, authentication);
        List<TaskSkillMatchResponse> responses = taskSkillMatchService.findMatchingEmployees(
                taskId,
                minMatchPercentage,
                fullyQualifiedOnly
        );
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/my/matches")
    public ResponseEntity<List<EmployeeTaskMatchResponse>> getMyMatchingTasks(
            Authentication authentication,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false, defaultValue = "false") Boolean unassignedOnly,
            @RequestParam(required = false) Double minMatchPercentage,
            @RequestParam(required = false, defaultValue = "false") Boolean fullyQualifiedOnly
    ) {
        User currentUser = getAuthenticatedUser(authentication);
        if (currentUser.getRole() != Role.EMPLOYEE) {
            throw new AccessDeniedException("Access denied: only EMPLOYEE can access personal matching tasks");
        }
        List<EmployeeTaskMatchResponse> responses = taskSkillMatchService.findMatchingTasksForEmployee(
                currentUser.getId(),
                status,
                priority,
                unassignedOnly,
                minMatchPercentage,
                fullyQualifiedOnly
        );
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/employee/{employeeId}/matches")
    public ResponseEntity<List<EmployeeTaskMatchResponse>> getEmployeeMatchingTasks(
            @PathVariable Long employeeId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false, defaultValue = "false") Boolean unassignedOnly,
            @RequestParam(required = false) Double minMatchPercentage,
            @RequestParam(required = false, defaultValue = "false") Boolean fullyQualifiedOnly,
            Authentication authentication
    ) {
        User user = getAuthenticatedUser(authentication);
        Long scopedManagerId;
        if (user.getRole() == Role.ADMIN) {
            scopedManagerId = null; // Admin has global visibility
        } else if (user.getRole() == Role.MANAGER) {
            scopedManagerId = user.getId(); // Scope to projects managed by this manager
        } else {
            throw new AccessDeniedException("Access denied: only MANAGER or ADMIN can access employee matching tasks");
        }

        List<EmployeeTaskMatchResponse> responses = taskSkillMatchService.findMatchingTasksForEmployee(
                employeeId,
                scopedManagerId,
                status,
                priority,
                unassignedOnly,
                minMatchPercentage,
                fullyQualifiedOnly
        );
        return ResponseEntity.ok(responses);
    }
}
