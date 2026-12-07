package com.taskmatch.task.dto;

import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;

import java.time.LocalDate;

public class SkillDemandingTaskDto {

    private Long taskId;
    private String taskTitle;
    private TaskStatus taskStatus;
    private TaskPriority taskPriority;
    private LocalDate taskDueDate;
    private int estimatedHours;
    private int requiredProficiency;
    private boolean currentlyAssigned;

    public SkillDemandingTaskDto() {
    }

    public SkillDemandingTaskDto(Long taskId,
                                 String taskTitle,
                                 TaskStatus taskStatus,
                                 TaskPriority taskPriority,
                                 LocalDate taskDueDate,
                                 int estimatedHours,
                                 int requiredProficiency,
                                 boolean currentlyAssigned) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.taskStatus = taskStatus;
        this.taskPriority = taskPriority;
        this.taskDueDate = taskDueDate;
        this.estimatedHours = estimatedHours;
        this.requiredProficiency = requiredProficiency;
        this.currentlyAssigned = currentlyAssigned;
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

    public int getRequiredProficiency() {
        return requiredProficiency;
    }

    public void setRequiredProficiency(int requiredProficiency) {
        this.requiredProficiency = requiredProficiency;
    }

    public boolean isCurrentlyAssigned() {
        return currentlyAssigned;
    }

    public void setCurrentlyAssigned(boolean currentlyAssigned) {
        this.currentlyAssigned = currentlyAssigned;
    }
}
