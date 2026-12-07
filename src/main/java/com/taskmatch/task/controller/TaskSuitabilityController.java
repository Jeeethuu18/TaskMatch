package com.taskmatch.task.controller;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.EmployeeTaskSuitabilityResponse;
import com.taskmatch.task.dto.TaskAssignmentSuitabilityResponse;
import com.taskmatch.task.service.TaskAssignmentSuitabilityService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import com.taskmatch.config.OwnershipSecurityHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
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
public class TaskSuitabilityController {

    private final TaskAssignmentSuitabilityService taskAssignmentSuitabilityService;
    private final OwnershipSecurityHelper securityHelper;

    @Autowired
    public TaskSuitabilityController(TaskAssignmentSuitabilityService taskAssignmentSuitabilityService,
                                     OwnershipSecurityHelper securityHelper) {
        this.taskAssignmentSuitabilityService = Objects.requireNonNull(taskAssignmentSuitabilityService, "taskAssignmentSuitabilityService must not be null");
        this.securityHelper = Objects.requireNonNull(securityHelper, "securityHelper must not be null");
    }

    private User getAuthenticatedUser(Authentication authentication) {
        return securityHelper.requireAuthenticatedUser(authentication);
    }

    @GetMapping("/my/suitability")
    public ResponseEntity<List<EmployeeTaskSuitabilityResponse>> getMyTaskSuitability(
            Authentication authentication,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(defaultValue = "false") Boolean unassignedOnly,
            @RequestParam(defaultValue = "false") Boolean fitsCapacityOnly,
            @RequestParam(defaultValue = "false") Boolean fullyQualifiedOnly,
            @RequestParam(required = false) Double minMatchPercentage
    ) {
        User currentUser = getAuthenticatedUser(authentication);
        List<EmployeeTaskSuitabilityResponse> responses = taskAssignmentSuitabilityService.assessEmployeeTaskSuitability(
                currentUser.getId(),
                capacityThreshold,
                status,
                priority,
                unassignedOnly,
                fitsCapacityOnly,
                fullyQualifiedOnly,
                minMatchPercentage
        );
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/employee/{employeeId:[0-9]+}/suitability")
    public ResponseEntity<List<EmployeeTaskSuitabilityResponse>> getEmployeeTaskSuitability(
            @PathVariable Long employeeId,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(defaultValue = "false") Boolean unassignedOnly,
            @RequestParam(defaultValue = "false") Boolean fitsCapacityOnly,
            @RequestParam(defaultValue = "false") Boolean fullyQualifiedOnly,
            @RequestParam(required = false) Double minMatchPercentage
    ) {
        List<EmployeeTaskSuitabilityResponse> responses = taskAssignmentSuitabilityService.assessEmployeeTaskSuitability(
                employeeId,
                capacityThreshold,
                status,
                priority,
                unassignedOnly,
                fitsCapacityOnly,
                fullyQualifiedOnly,
                minMatchPercentage
        );
        return ResponseEntity.ok(responses);
    }

    @GetMapping({"/{taskId:[0-9]+}/suitability/my", "/{taskId}/suitability/my"})
    public ResponseEntity<TaskAssignmentSuitabilityResponse> getMySuitability(
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            Authentication authentication
    ) {
        User currentUser = getAuthenticatedUser(authentication);
        TaskAssignmentSuitabilityResponse response = taskAssignmentSuitabilityService.assessSuitability(
                taskId,
                currentUser.getId(),
                capacityThreshold
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{taskId:[0-9]+}/suitability/{employeeId:[0-9]+}")
    public ResponseEntity<TaskAssignmentSuitabilityResponse> getEmployeeSuitability(
            @PathVariable Long taskId,
            @PathVariable Long employeeId,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        TaskAssignmentSuitabilityResponse response = taskAssignmentSuitabilityService.assessSuitability(
                taskId,
                employeeId,
                capacityThreshold
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping({"/{taskId:[0-9]+}/suitability", "/{taskId:[0-9]+}/suitability/candidates"})
    public ResponseEntity<List<TaskAssignmentSuitabilityResponse>> getCandidateSuitability(
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(defaultValue = "false") Boolean availableOnly,
            @RequestParam(defaultValue = "false") Boolean fullyQualifiedOnly,
            @RequestParam(required = false) Double minMatchPercentage,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        List<TaskAssignmentSuitabilityResponse> responses = taskAssignmentSuitabilityService.assessCandidateSuitability(
                taskId,
                capacityThreshold,
                availableOnly,
                fullyQualifiedOnly,
                minMatchPercentage
        );
        return ResponseEntity.ok(responses);
    }
}
