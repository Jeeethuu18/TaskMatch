package com.taskmatch.task.dto;

import java.util.ArrayList;
import java.util.List;

public class WorkloadRebalanceRecommendationResponse {

    private Long employeeId;
    private String email;
    private int capacityThreshold;
    private int currentActiveTasks;
    private int currentActiveHours;
    private boolean overloaded;
    private int overloadHours;
    private List<TaskOffloadRecommendationDto> offloadRecommendations = new ArrayList<>();

    public WorkloadRebalanceRecommendationResponse() {
    }

    public WorkloadRebalanceRecommendationResponse(Long employeeId,
                                                   String email,
                                                   int capacityThreshold,
                                                   int currentActiveTasks,
                                                   int currentActiveHours,
                                                   boolean overloaded,
                                                   int overloadHours,
                                                   List<TaskOffloadRecommendationDto> offloadRecommendations) {
        this.employeeId = employeeId;
        this.email = email;
        this.capacityThreshold = capacityThreshold;
        this.currentActiveTasks = currentActiveTasks;
        this.currentActiveHours = currentActiveHours;
        this.overloaded = overloaded;
        this.overloadHours = overloadHours;
        this.offloadRecommendations = offloadRecommendations != null ? offloadRecommendations : new ArrayList<>();
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public int getCapacityThreshold() {
        return capacityThreshold;
    }

    public void setCapacityThreshold(int capacityThreshold) {
        this.capacityThreshold = capacityThreshold;
    }

    public int getCurrentActiveTasks() {
        return currentActiveTasks;
    }

    public void setCurrentActiveTasks(int currentActiveTasks) {
        this.currentActiveTasks = currentActiveTasks;
    }

    public int getCurrentActiveHours() {
        return currentActiveHours;
    }

    public void setCurrentActiveHours(int currentActiveHours) {
        this.currentActiveHours = currentActiveHours;
    }

    public boolean isOverloaded() {
        return overloaded;
    }

    public void setOverloaded(boolean overloaded) {
        this.overloaded = overloaded;
    }

    public int getOverloadHours() {
        return overloadHours;
    }

    public void setOverloadHours(int overloadHours) {
        this.overloadHours = overloadHours;
    }

    public List<TaskOffloadRecommendationDto> getOffloadRecommendations() {
        return offloadRecommendations;
    }

    public void setOffloadRecommendations(List<TaskOffloadRecommendationDto> offloadRecommendations) {
        this.offloadRecommendations = offloadRecommendations;
    }
}
