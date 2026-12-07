package com.taskmatch.task.dto;

import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TaskRiskRemediationPlanResponse {

    private Long taskId;
    private String taskTitle;
    private TaskPriority priority;
    private TaskStatus status;
    private LocalDate dueDate;
    private int estimatedHours;
    private boolean assigned;
    private DeliveryRiskLevel currentRiskLevel;
    private List<TaskDeliveryRiskFactor> currentRiskFactors = new ArrayList<>();
    private RiskRemediationStrategy primaryStrategy;
    private RemediationFeasibility feasibility;
    private DeliveryRiskLevel projectedPostRemediationRisk;
    private List<RiskRemediationOptionDto> remediationOptions = new ArrayList<>();

    public TaskRiskRemediationPlanResponse() {
    }

    public TaskRiskRemediationPlanResponse(Long taskId,
                                           String taskTitle,
                                           TaskPriority priority,
                                           TaskStatus status,
                                           LocalDate dueDate,
                                           int estimatedHours,
                                           boolean assigned,
                                           DeliveryRiskLevel currentRiskLevel,
                                           List<TaskDeliveryRiskFactor> currentRiskFactors,
                                           RiskRemediationStrategy primaryStrategy,
                                           RemediationFeasibility feasibility,
                                           DeliveryRiskLevel projectedPostRemediationRisk,
                                           List<RiskRemediationOptionDto> remediationOptions) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.priority = priority;
        this.status = status;
        this.dueDate = dueDate;
        this.estimatedHours = estimatedHours;
        this.assigned = assigned;
        this.currentRiskLevel = currentRiskLevel;
        this.currentRiskFactors = currentRiskFactors != null ? currentRiskFactors : new ArrayList<>();
        this.primaryStrategy = primaryStrategy;
        this.feasibility = feasibility;
        this.projectedPostRemediationRisk = projectedPostRemediationRisk;
        this.remediationOptions = remediationOptions != null ? remediationOptions : new ArrayList<>();
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public void setTaskTitle(String taskTitle) {
        this.taskTitle = taskTitle;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public int getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(int estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public boolean isAssigned() {
        return assigned;
    }

    public void setAssigned(boolean assigned) {
        this.assigned = assigned;
    }

    public DeliveryRiskLevel getCurrentRiskLevel() {
        return currentRiskLevel;
    }

    public void setCurrentRiskLevel(DeliveryRiskLevel currentRiskLevel) {
        this.currentRiskLevel = currentRiskLevel;
    }

    public List<TaskDeliveryRiskFactor> getCurrentRiskFactors() {
        return currentRiskFactors;
    }

    public void setCurrentRiskFactors(List<TaskDeliveryRiskFactor> currentRiskFactors) {
        this.currentRiskFactors = currentRiskFactors != null ? currentRiskFactors : new ArrayList<>();
    }

    public RiskRemediationStrategy getPrimaryStrategy() {
        return primaryStrategy;
    }

    public void setPrimaryStrategy(RiskRemediationStrategy primaryStrategy) {
        this.primaryStrategy = primaryStrategy;
    }

    public RemediationFeasibility getFeasibility() {
        return feasibility;
    }

    public void setFeasibility(RemediationFeasibility feasibility) {
        this.feasibility = feasibility;
    }

    public DeliveryRiskLevel getProjectedPostRemediationRisk() {
        return projectedPostRemediationRisk;
    }

    public void setProjectedPostRemediationRisk(DeliveryRiskLevel projectedPostRemediationRisk) {
        this.projectedPostRemediationRisk = projectedPostRemediationRisk;
    }

    public List<RiskRemediationOptionDto> getRemediationOptions() {
        return remediationOptions;
    }

    public void setRemediationOptions(List<RiskRemediationOptionDto> remediationOptions) {
        this.remediationOptions = remediationOptions != null ? remediationOptions : new ArrayList<>();
    }
}
