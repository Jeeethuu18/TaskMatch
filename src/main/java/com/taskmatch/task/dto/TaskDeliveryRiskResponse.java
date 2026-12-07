package com.taskmatch.task.dto;

import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TaskDeliveryRiskResponse {

    private Long taskId;
    private String taskTitle;
    private TaskStatus taskStatus;
    private TaskPriority taskPriority;
    private LocalDate taskDueDate;
    private int estimatedHours;
    private boolean assigned;
    private List<TaskAssigneeStatusDto> assignees = new ArrayList<>();
    private int suitableCandidateCount;
    private DeliveryRiskLevel riskLevel;
    private List<TaskDeliveryRiskFactor> riskFactors = new ArrayList<>();

    public TaskDeliveryRiskResponse() {
    }

    public TaskDeliveryRiskResponse(Long taskId,
                                    String taskTitle,
                                    TaskStatus taskStatus,
                                    TaskPriority taskPriority,
                                    LocalDate taskDueDate,
                                    int estimatedHours,
                                    boolean assigned,
                                    List<TaskAssigneeStatusDto> assignees,
                                    int suitableCandidateCount,
                                    DeliveryRiskLevel riskLevel,
                                    List<TaskDeliveryRiskFactor> riskFactors) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.taskStatus = taskStatus;
        this.taskPriority = taskPriority;
        this.taskDueDate = taskDueDate;
        this.estimatedHours = estimatedHours;
        this.assigned = assigned;
        this.assignees = assignees != null ? assignees : new ArrayList<>();
        this.suitableCandidateCount = suitableCandidateCount;
        this.riskLevel = riskLevel;
        this.riskFactors = riskFactors != null ? riskFactors : new ArrayList<>();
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

    public TaskStatus getTaskStatus() {
        return taskStatus;
    }

    public void setTaskStatus(TaskStatus taskStatus) {
        this.taskStatus = taskStatus;
    }

    public TaskPriority getTaskPriority() {
        return taskPriority;
    }

    public void setTaskPriority(TaskPriority taskPriority) {
        this.taskPriority = taskPriority;
    }

    public LocalDate getTaskDueDate() {
        return taskDueDate;
    }

    public void setTaskDueDate(LocalDate taskDueDate) {
        this.taskDueDate = taskDueDate;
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

    public List<TaskAssigneeStatusDto> getAssignees() {
        return assignees;
    }

    public void setAssignees(List<TaskAssigneeStatusDto> assignees) {
        this.assignees = assignees != null ? assignees : new ArrayList<>();
    }

    public int getSuitableCandidateCount() {
        return suitableCandidateCount;
    }

    public void setSuitableCandidateCount(int suitableCandidateCount) {
        this.suitableCandidateCount = suitableCandidateCount;
    }

    public DeliveryRiskLevel getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(DeliveryRiskLevel riskLevel) {
        this.riskLevel = riskLevel;
    }

    public List<TaskDeliveryRiskFactor> getRiskFactors() {
        return riskFactors;
    }

    public void setRiskFactors(List<TaskDeliveryRiskFactor> riskFactors) {
        this.riskFactors = riskFactors != null ? riskFactors : new ArrayList<>();
    }
}
