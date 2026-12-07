package com.taskmatch.task.controller;

import com.taskmatch.task.dto.TaskReassignmentSuitabilityResponse;
import com.taskmatch.task.dto.WorkloadRebalanceRecommendationResponse;
import com.taskmatch.task.service.TaskRebalanceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
public class TaskRebalanceController {

    private final TaskRebalanceService taskRebalanceService;
    private final OwnershipSecurityHelper securityHelper;

    @Autowired
    public TaskRebalanceController(
            TaskRebalanceService taskRebalanceService,
            OwnershipSecurityHelper securityHelper
    ) {
        this.taskRebalanceService = Objects.requireNonNull(taskRebalanceService, "taskRebalanceService must not be null");
        this.securityHelper = Objects.requireNonNull(securityHelper, "securityHelper must not be null");
    }

    @GetMapping("/{taskId:[0-9]+}/reassignment-candidates")
    public ResponseEntity<TaskReassignmentSuitabilityResponse> getReassignmentCandidates(
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(defaultValue = "false") Boolean availableOnly,
            @RequestParam(defaultValue = "false") Boolean fullyQualifiedOnly,
            @RequestParam(required = false) Double minMatchPercentage,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        TaskReassignmentSuitabilityResponse response = taskRebalanceService.assessTaskReassignment(
                taskId,
                capacityThreshold,
                availableOnly,
                fullyQualifiedOnly,
                minMatchPercentage
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/employee/{employeeId:[0-9]+}/rebalance-recommendations")
    public ResponseEntity<WorkloadRebalanceRecommendationResponse> getEmployeeRebalanceRecommendations(
            @PathVariable Long employeeId,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(defaultValue = "3") int maxCandidatesPerTask
    ) {
        WorkloadRebalanceRecommendationResponse response = taskRebalanceService.getEmployeeRebalanceRecommendations(
                employeeId,
                capacityThreshold,
                maxCandidatesPerTask
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/rebalance/overloaded")
    public ResponseEntity<List<WorkloadRebalanceRecommendationResponse>> getTeamOverloadRebalanceSummary(
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(defaultValue = "3") int maxCandidatesPerTask
    ) {
        List<WorkloadRebalanceRecommendationResponse> response = taskRebalanceService.getTeamOverloadRebalanceSummary(
                capacityThreshold,
                maxCandidatesPerTask
        );
        return ResponseEntity.ok(response);
    }
}
