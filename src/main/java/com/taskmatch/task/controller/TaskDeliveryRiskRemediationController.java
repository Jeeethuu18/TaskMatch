package com.taskmatch.task.controller;

import com.taskmatch.task.dto.DeliveryRiskLevel;
import com.taskmatch.task.dto.RiskRemediationStrategy;
import com.taskmatch.task.dto.TaskRemediationSimulationResponse;
import com.taskmatch.task.dto.TaskRiskRemediationPlanResponse;
import com.taskmatch.task.service.TaskDeliveryRiskRemediationService;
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
public class TaskDeliveryRiskRemediationController {

    private final TaskDeliveryRiskRemediationService remediationService;
    private final OwnershipSecurityHelper securityHelper;

    @Autowired
    public TaskDeliveryRiskRemediationController(
            TaskDeliveryRiskRemediationService remediationService,
            OwnershipSecurityHelper securityHelper
    ) {
        this.remediationService = Objects.requireNonNull(remediationService, "remediationService must not be null");
        this.securityHelper = Objects.requireNonNull(securityHelper, "securityHelper must not be null");
    }

    @GetMapping("/delivery-risk/remediation")
    public ResponseEntity<List<TaskRiskRemediationPlanResponse>> getRemediationPlans(
            @RequestParam(required = false) DeliveryRiskLevel riskLevel,
            @RequestParam(required = false) RiskRemediationStrategy remediationStrategy,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(defaultValue = "3") int imminentDueDays,
            @RequestParam(defaultValue = "3") int maxOptionsPerTask
    ) {
        List<TaskRiskRemediationPlanResponse> plans = remediationService.getRemediationPlans(
                riskLevel,
                remediationStrategy,
                capacityThreshold,
                imminentDueDays,
                maxOptionsPerTask
        );
        return ResponseEntity.ok(plans);
    }

    @GetMapping("/{taskId:[0-9]+}/delivery-risk/remediation")
    public ResponseEntity<TaskRiskRemediationPlanResponse> getTaskRemediationPlan(
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(defaultValue = "3") int imminentDueDays,
            @RequestParam(defaultValue = "3") int maxOptionsPerTask,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        TaskRiskRemediationPlanResponse plan = remediationService.getTaskRemediationPlan(
                taskId,
                capacityThreshold,
                imminentDueDays,
                maxOptionsPerTask
        );
        return ResponseEntity.ok(plan);
    }

    @GetMapping("/{taskId:[0-9]+}/delivery-risk/simulate")
    public ResponseEntity<TaskRemediationSimulationResponse> simulateStaffingRemediation(
            @PathVariable Long taskId,
            @RequestParam Long targetEmployeeId,
            @RequestParam(required = false) Long sourceEmployeeId,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(defaultValue = "3") int imminentDueDays,
            Authentication authentication
    ) {
        securityHelper.requireTaskManageAccess(taskId, authentication);
        TaskRemediationSimulationResponse response = remediationService.simulateStaffingRemediation(
                taskId,
                targetEmployeeId,
                sourceEmployeeId,
                capacityThreshold,
                imminentDueDays
        );
        return ResponseEntity.ok(response);
    }
}
