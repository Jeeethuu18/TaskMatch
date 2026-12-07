package com.taskmatch.task.controller;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.dto.DeliveryRiskLevel;
import com.taskmatch.task.dto.PortfolioDeliveryHealthSummaryResponse;
import com.taskmatch.task.dto.TaskDeliveryRiskResponse;
import com.taskmatch.task.service.TaskDeliveryRiskService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tasks")
public class TaskDeliveryRiskController {

    private final TaskDeliveryRiskService taskDeliveryRiskService;
    private final UserRepository userRepository;

    public TaskDeliveryRiskController(TaskDeliveryRiskService taskDeliveryRiskService, UserRepository userRepository) {
        this.taskDeliveryRiskService = taskDeliveryRiskService;
        this.userRepository = userRepository;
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

    private Long getManagerScopeId(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        if (user.getRole() == Role.MANAGER) {
            return user.getId();
        }
        if (user.getRole() == Role.ADMIN) {
            return null; // System-wide scope for administrator
        }
        throw new AccessDeniedException("Access denied: only MANAGER or ADMIN can access delivery risk");
    }

    @GetMapping("/delivery-risk")
    public ResponseEntity<List<TaskDeliveryRiskResponse>> getDeliveryRisk(
            Authentication authentication,
            @RequestParam(required = false) DeliveryRiskLevel riskLevel,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) Boolean assigned,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(defaultValue = "3") int imminentDueDays
    ) {
        Long managerId = getManagerScopeId(authentication);
        List<TaskDeliveryRiskResponse> responses = taskDeliveryRiskService.getDeliveryRisk(
                managerId,
                riskLevel,
                priority,
                assigned,
                capacityThreshold,
                imminentDueDays
        );
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/delivery-risk/summary")
    public ResponseEntity<PortfolioDeliveryHealthSummaryResponse> getDeliveryRiskSummary(
            Authentication authentication,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(defaultValue = "3") int imminentDueDays
    ) {
        Long managerId = getManagerScopeId(authentication);
        PortfolioDeliveryHealthSummaryResponse summary = taskDeliveryRiskService.getDeliveryRiskSummary(
                managerId,
                capacityThreshold,
                imminentDueDays
        );
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/{taskId:[0-9]+}/delivery-risk")
    public ResponseEntity<TaskDeliveryRiskResponse> getTaskDeliveryRisk(
            Authentication authentication,
            @PathVariable Long taskId,
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(defaultValue = "3") int imminentDueDays
    ) {
        Long managerId = getManagerScopeId(authentication);
        TaskDeliveryRiskResponse response = taskDeliveryRiskService.getTaskDeliveryRisk(
                managerId,
                taskId,
                capacityThreshold,
                imminentDueDays
        );
        return ResponseEntity.ok(response);
    }
}
