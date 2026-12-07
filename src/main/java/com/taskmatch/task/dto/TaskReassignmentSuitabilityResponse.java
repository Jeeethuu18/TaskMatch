package com.taskmatch.task.dto;

import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TaskReassignmentSuitabilityResponse {

    private Long taskId;
    private String taskTitle;
    private TaskStatus taskStatus;
    private TaskPriority taskPriority;
    private LocalDate taskDueDate;
    private int estimatedHours;
    private List<CurrentAssigneeReliefDto> currentAssignees = new ArrayList<>();
    private List<ReassignmentCandidateDto> candidates = new ArrayList<>();

    public TaskReassignmentSuitabilityResponse() {
    }

    public TaskReassignmentSuitabilityResponse(Long taskId,
                                               String taskTitle,
                                               TaskStatus taskStatus,
                                               TaskPriority taskPriority,
                                               LocalDate taskDueDate,
                                               int estimatedHours,
                                               List<CurrentAssigneeReliefDto> currentAssignees,
                                               List<ReassignmentCandidateDto> candidates) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.taskStatus = taskStatus;
        this.taskPriority = taskPriority;
        this.taskDueDate = taskDueDate;
        this.estimatedHours = estimatedHours;
        this.currentAssignees = currentAssignees != null ? currentAssignees : new ArrayList<>();
        this.candidates = candidates != null ? candidates : new ArrayList<>();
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

    public List<CurrentAssigneeReliefDto> getCurrentAssignees() {
        return currentAssignees;
    }

    public void setCurrentAssignees(List<CurrentAssigneeReliefDto> currentAssignees) {
        this.currentAssignees = currentAssignees;
    }

    public List<ReassignmentCandidateDto> getCandidates() {
        return candidates;
    }

    public void setCandidates(List<ReassignmentCandidateDto> candidates) {
        this.candidates = candidates;
    }
}
