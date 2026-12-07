package com.taskmatch.task.controller;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.dto.BurnoutRiskLevel;
import com.taskmatch.task.dto.CapacityHorizonPeriod;
import com.taskmatch.task.dto.EmployeeCapacityHorizonResponse;
import com.taskmatch.task.dto.WorkforceCapacityForecastSummaryResponse;
import com.taskmatch.task.service.WorkforceCapacityForecastService;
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
public class WorkforceCapacityForecastController {

    private final WorkforceCapacityForecastService forecastService;
    private final UserRepository userRepository;

    public WorkforceCapacityForecastController(WorkforceCapacityForecastService forecastService,
                                               UserRepository userRepository) {
        this.forecastService = forecastService;
        this.userRepository = userRepository;
    }

    @GetMapping("/capacity/forecast")
    public ResponseEntity<List<EmployeeCapacityHorizonResponse>> getWorkforceForecast(
            @RequestParam(defaultValue = "40") int capacityThreshold,
            @RequestParam(required = false) BurnoutRiskLevel burnoutRisk,
            @RequestParam(required = false) CapacityHorizonPeriod horizon
    ) {
        List<EmployeeCapacityHorizonResponse> response = forecastService.getWorkforceForecast(
                capacityThreshold,
                burnoutRisk,
                horizon
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/capacity/forecast/summary")
    public ResponseEntity<WorkforceCapacityForecastSummaryResponse> getForecastSummary(
            @RequestParam(defaultValue = "40") int capacityThreshold
    ) {
        WorkforceCapacityForecastSummaryResponse response = forecastService.getForecastSummary(capacityThreshold);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/employee/{employeeId:[0-9]+}/capacity/forecast")
    public ResponseEntity<EmployeeCapacityHorizonResponse> getEmployeeForecast(
            @PathVariable Long employeeId,
            @RequestParam(defaultValue = "40") int capacityThreshold
    ) {
        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(employeeId, capacityThreshold);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/my/capacity/forecast")
    public ResponseEntity<EmployeeCapacityHorizonResponse> getMyCapacityForecast(
            Authentication authentication,
            @RequestParam(defaultValue = "40") int capacityThreshold
    ) {
        User user = getAuthenticatedUser(authentication);
        EmployeeCapacityHorizonResponse response = forecastService.getEmployeeForecast(user.getId(), capacityThreshold);
        return ResponseEntity.ok(response);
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
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }
}
