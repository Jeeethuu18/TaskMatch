package com.taskmatch.task.dto;

import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class UnstaffableTaskResponse {

    private Long taskId;
    private String taskTitle;
    private TaskStatus taskStatus;
    private TaskPriority taskPriority;
    private LocalDate taskDueDate;
    private int estimatedHours;
    private boolean assigned;
    private List<BlockingSkillDto> blockingSkills = new ArrayList<>();

    public UnstaffableTaskResponse() {
    }

    public UnstaffableTaskResponse(Long taskId,
                                  String taskTitle,
                                  TaskStatus taskStatus,
                                  TaskPriority taskPriority,
                                  LocalDate taskDueDate,
                                  int estimatedHours,
                                  boolean assigned,
                                  List<BlockingSkillDto> blockingSkills) {
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.taskStatus = taskStatus;
        this.taskPriority = taskPriority;
        this.taskDueDate = taskDueDate;
        this.estimatedHours = estimatedHours;
        this.assigned = assigned;
        this.blockingSkills = blockingSkills != null ? blockingSkills : new ArrayList<>();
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

    public List<BlockingSkillDto> getBlockingSkills() {
        return blockingSkills;
    }

    public void setBlockingSkills(List<BlockingSkillDto> blockingSkills) {
        this.blockingSkills = blockingSkills;
    }
}
