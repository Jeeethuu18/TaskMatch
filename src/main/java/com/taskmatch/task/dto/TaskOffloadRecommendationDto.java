package com.taskmatch.task.dto;

import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TaskOffloadRecommendationDto {

    private Long taskId;
    private String taskTitle;
    private TaskStatus taskStatus;
    private TaskPriority taskPriority;
    private LocalDate taskDueDate;
    private int estimatedHours;
    private int sourceHoursAfterOffload;
    private boolean offloadRelievesOverload;
    private int viableCandidateCount;
    private List<RecommendedRecipientDto> topRecipients = new ArrayList<>();

    public TaskOffloadRecommendationDto() {
    }

    public TaskOffloadRecommendationDto(Long taskId,
                                        String taskTitle,
                                        TaskStatus taskStatus,
                                        TaskPriority taskPriority,
                                        LocalDate taskDueDate,
                                        int estimatedHours,
                                        int sourceHoursAfterOffload,
                                        boolean offloadRelievesOverload,
                                        int viableCandidateCount,
                                        List<RecommendedRecipientDto> topRecipients) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.taskStatus = taskStatus;
        this.taskPriority = taskPriority;
        this.taskDueDate = taskDueDate;
        this.estimatedHours = estimatedHours;
        this.sourceHoursAfterOffload = sourceHoursAfterOffload;
        this.offloadRelievesOverload = offloadRelievesOverload;
        this.viableCandidateCount = viableCandidateCount;
        this.topRecipients = topRecipients != null ? topRecipients : new ArrayList<>();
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

    public int getSourceHoursAfterOffload() {
        return sourceHoursAfterOffload;
    }

    public void setSourceHoursAfterOffload(int sourceHoursAfterOffload) {
        this.sourceHoursAfterOffload = sourceHoursAfterOffload;
    }

    public boolean isOffloadRelievesOverload() {
        return offloadRelievesOverload;
    }

    public void setOffloadRelievesOverload(boolean offloadRelievesOverload) {
        this.offloadRelievesOverload = offloadRelievesOverload;
    }

    public int getViableCandidateCount() {
        return viableCandidateCount;
    }

    public void setViableCandidateCount(int viableCandidateCount) {
        this.viableCandidateCount = viableCandidateCount;
    }

    public List<RecommendedRecipientDto> getTopRecipients() {
        return topRecipients;
    }

    public void setTopRecipients(List<RecommendedRecipientDto> topRecipients) {
        this.topRecipients = topRecipients;
    }
}
